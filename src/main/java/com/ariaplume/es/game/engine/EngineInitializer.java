package com.ariaplume.es.game.engine;

import com.ariaplume.es.character.entity.CharacterConfig;
import com.ariaplume.es.character.mapper.CharacterConfigMapper;
import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.game.engine.resource.*;
import com.ariaplume.es.game.engine.turn.EnginePhases;
import com.ariaplume.es.game.entity.*;
import com.ariaplume.es.game.mapper.*;
import com.ariaplume.es.history.service.GameOperationEventScope;
import com.ariaplume.es.quest.event.QuestRewardItemEventService;
import com.ariaplume.es.room.entity.RoomMember;
import com.ariaplume.es.room.mapper.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
import java.time.LocalDateTime;
import java.security.SecureRandom;
import java.util.*;
import static com.ariaplume.es.game.engine.EngineStore.*;

@Service
public class EngineInitializer {
    @org.springframework.beans.factory.annotation.Autowired private EngineAdmission admission;
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy private com.ariaplume.es.game.engine.review.ReviewRuntime review;
    private final EngineStore store;private final GameResourceCopies copies;private final EngineDecks decks;private final EnginePhases phases;
    private final EngineFacts facts;private final GameSessionMapper sessions;private final GamePlayerMapper players;
    private final RoomMapper rooms;private final RoomMemberMapper members;private final CharacterConfigMapper characters;
    private final QuestRewardItemEventService events;private final long mapId;private final String batch;
    private final org.springframework.transaction.support.TransactionTemplate initializationTransaction;
    private final com.ariaplume.es.game.engine.connection.EngineConnections connections;
    public EngineInitializer(EngineStore store,GameResourceCopies copies,EngineDecks decks,EnginePhases phases,EngineFacts facts,
                             GameSessionMapper sessions,GamePlayerMapper players,RoomMapper rooms,RoomMemberMapper members,
                             CharacterConfigMapper characters,QuestRewardItemEventService events,@Value("${es.engine.map-id:1}") long mapId,
                             @Value("${es.engine.batch:CORE_9_PUBLIC_SHOP}") String batch,
                             org.springframework.transaction.PlatformTransactionManager transactions,com.ariaplume.es.game.engine.connection.EngineConnections connections){
        this.store=store;this.copies=copies;this.decks=decks;this.phases=phases;this.facts=facts;this.sessions=sessions;this.players=players;
        this.rooms=rooms;this.members=members;this.characters=characters;this.events=events;this.mapId=mapId;this.batch=batch;this.connections=connections;
        initializationTransaction=new org.springframework.transaction.support.TransactionTemplate(transactions);
        initializationTransaction.setIsolationLevel(org.springframework.transaction.TransactionDefinition.ISOLATION_REPEATABLE_READ);
        initializationTransaction.setPropagationBehavior(org.springframework.transaction.TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }
    public Long expiredRoom(long roomId) {
        // 锁冲突后必须开启全新事务，不能在已回滚或旧快照事务中补建半局。
        for(int attempt=0;attempt<3;attempt++)try {
            return initializationTransaction.execute(status->initializeLocked(roomId));
        }catch(org.springframework.dao.PessimisticLockingFailureException conflict) {
            if(attempt==2)throw conflict;
            try{Thread.sleep(20L*(attempt+1));}catch(InterruptedException interrupted){Thread.currentThread().interrupt();throw conflict;}
        }
        throw new IllegalStateException("开局事务重试未产生结果");
    }
    private Long initializeLocked(long roomId) {
        var room=rooms.selectByIdForUpdate(roomId);
        if(room==null || !"CHARACTER_SELECTING".equals(room.getStatus()) || room.getCurrentGameId()!=null
                || room.getCharacterSelectionDeadline()==null || room.getCharacterSelectionDeadline().isAfter(LocalDateTime.now()))return null;
        var active=new ArrayList<>(members.selectActiveRoomMembersByRoomId(roomId));
        if(active.size()<2){if(rooms.resetCharacterSelectingToWaiting(roomId)!=1)throw new BusinessException(ErrorCode.ROOM_STATE_CONFLICT);members.resetActiveMembersForNextGame(roomId);return null;}
        try {
            store.rows("SELECT business_type,business_source_id,preparation_json,personal_turn_no,authorization_round,free_reroll_used,paid_reroll_used FROM pending_game_check WHERE 1=0");
            store.rows("SELECT sweetie_chain_check_id,sweetie_chain_personal_turn FROM game_player_runtime WHERE 1=0");
            store.rows("SELECT stay_state_json FROM game_quest_runtime WHERE 1=0");
            store.rows("SELECT flow_id,attacker_result_json,defender_result_json FROM game_theft WHERE 1=0");
        }catch(org.springframework.jdbc.BadSqlGrammarException missing){throw new BusinessException(ErrorCode.GAME_ENGINE_SCHEMA_REQUIRED,"待判定或014停留结构未就绪，请先核对未执行的增量迁移");}
        copies.requireObjectiveSchema();
        requirePublicMapSchema();
        decks.lifecycle().requireSchema();
        decks.requirePublicShopSchema();
        var choices=characters.selectEnabledInitial().stream().filter(c->EngineAdmission.CHARACTERS.contains(c.getCode())).toList();
        var used=new HashSet<Long>();
        for(var m:active)if(m.getSelectedCharacterId()!=null) {
            if(choices.stream().noneMatch(c->c.getId().equals(m.getSelectedCharacterId())))throw new BusinessException(ErrorCode.GAME_RESOURCE_NOT_ADMITTED,"已选角色不在本批清单");
            if(!used.add(m.getSelectedCharacterId()))throw new BusinessException(ErrorCode.ROOM_CHARACTER_DUPLICATED);
        }
        var available=new ArrayList<>(choices.stream().filter(c->!used.contains(c.getId())).toList());Collections.shuffle(available,new SecureRandom());
        for(var m:active)if(m.getSelectedCharacterId()==null){if(available.isEmpty())throw new BusinessException(ErrorCode.ROOM_INITIAL_CHARACTERS_NOT_ENOUGH);long id=available.remove(0).getId();if(members.updateSelectedCharacter(roomId,m.getUserId(),id)!=1)throw new BusinessException(ErrorCode.ROOM_STATE_CONFLICT);m.setSelectedCharacterId(id);}
        Collections.shuffle(active,new SecureRandom());
        var session=new GameSession();session.setMapConfigId(mapId);session.setStatus("RUNNING");session.setCurrentRound(1);
        session.setCurrentTurnUserId(active.get(0).getUserId());session.setCurrentTurnSeq(1L);session.setStateVersion(1L);
        if(sessions.insert(session)!=1 || session.getId()==null)throw new IllegalStateException("对局未成功插入");
        long gameId=session.getId();String hash=copies.copy(gameId,mapId,batch);
        store.changed("INSERT INTO game_engine_state(game_id,engine_version,batch_id,admission_json,phase,template_hash,init_complete) VALUES(?,?,?,?,'INITIALIZING',?,0)",gameId,EngineAdmission.ENGINE,batch,json(admission.runtimeManifest(batch)),hash);
        var start=store.configs(gameId,ResourceKind.CELL,true).stream().filter(c->tag(c,"START")).findFirst().orElseThrow(()->new BusinessException(ErrorCode.MAP_CONFIG_MISSING));
        var created=new ArrayList<GamePlayer>();
        for(int i=0;i<active.size();i++) {
            var member=active.get(i);store.admitted(gameId,ResourceKind.CHARACTER,member.getSelectedCharacterId());
            var player=new GamePlayer();player.setGameId(gameId);player.setUserId(member.getUserId());player.setInitialCharacterId(member.getSelectedCharacterId());
            player.setTurnOrder(i+1);player.setCurrentCellId(n(start,"id"));player.setCoins(3);player.setPrestige(0);player.setCurrentSpeedPoints(0);player.setCurrentSocialPoints(0);player.setIsConnected(1);
            if(players.insert(player)!=1 || player.getId()==null)throw new IllegalStateException("对局玩家未成功插入");
            store.changed("INSERT INTO game_player_runtime(player_id,game_id) VALUES(?,?)",player.getId(),gameId);created.add(player);
        }
        store.changed("UPDATE game_engine_state SET init_complete=1,current_player_id=? WHERE game_id=? AND init_complete=0",created.get(0).getId(),gameId);
        try(var scope=GameOperationEventScope.open(gameId,"INIT:"+gameId,"INITIALIZE","SYSTEM",null)) {
            decks.initialize(gameId);
            review.initialize(gameId);
            for(var p:created)facts.event(gameId,p.getId(),"ARRIVE_CELL","CELL",n(start,"id"),"CELL",n(start,"id"),"SUCCESS","POSITION",null,Map.of("source","SPAWN"));
            events.flush(scope);phases.begin(gameId,created.get(0).getId(),false,null);events.flush(scope);
        }
        // 全部初始化完成后再开始首次接入宽限，避免慢复制挤占客户端的接入时间。
        for(var player:created)connections.initialize(gameId,player.getId());
        if(rooms.updateCharacterSelectingToInGame(roomId,gameId)!=1)throw new BusinessException(ErrorCode.ROOM_STATE_CONFLICT);
        return gameId;
    }

    private void requirePublicMapSchema(){
        store.jdbc().execute((org.springframework.jdbc.core.ConnectionCallback<Void>) connection->{
            var keys=new HashSet<String>();
            try(var rows=connection.getMetaData().getImportedKeys(connection.getCatalog(),null,"game_cell_runtime")){
                while(rows.next())keys.add(rows.getString("FKCOLUMN_NAME").toLowerCase(Locale.ROOT)+":"+rows.getString("PKTABLE_NAME").toLowerCase(Locale.ROOT)+":"+rows.getString("PKCOLUMN_NAME").toLowerCase(Locale.ROOT));
            }
            if(!keys.equals(Set.of("game_id:game_session:id","cell_id:map_cell:id")))
                throw new BusinessException(ErrorCode.GAME_ENGINE_SCHEMA_REQUIRED,"公共地图运行表关联未就绪，请先审核event_v2_public_map迁移；禁止补造地图副本");
            return null;
        });
    }
}
