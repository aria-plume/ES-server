package com.ariaplume.es.game.engine.action;

import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.game.engine.*;
import com.ariaplume.es.game.engine.resource.ResourceKind;
import org.springframework.stereotype.Service;
import java.util.*;
import static com.ariaplume.es.game.engine.EngineStore.*;

// 范围只走合法普通道路，不读取剩余行动、不执行移动或森林投骰。
@Service
public class EngineApplePie {
    @org.springframework.beans.factory.annotation.Autowired private EngineOpponentTargets opponentTargets;
    private final EngineStore store;private final EngineFacts facts;
    private final com.ariaplume.es.map.service.MapCellBlockService blocks;
    private final com.ariaplume.es.game.mapper.GameSessionMapper sessions;
    private final com.ariaplume.es.game.mapper.GamePlayerMapper players;
    public EngineApplePie(EngineStore store,EngineFacts facts,com.ariaplume.es.map.service.MapCellBlockService blocks,
                          com.ariaplume.es.game.mapper.GameSessionMapper sessions,com.ariaplume.es.game.mapper.GamePlayerMapper players){this.store=store;this.facts=facts;this.blocks=blocks;this.sessions=sessions;this.players=players;}
    public Set<Long> cells(long game,long player){
        long origin=n(store.player(game,player),"current_cell_id");var reached=new LinkedHashSet<Long>();reached.add(origin);var frontier=Set.of(origin);
        var session=sessions.selectById(game);var owner=players.selectById(player);
        var known=new HashSet<Long>();store.configs(game,ResourceKind.CELL,true).forEach(cell->known.add(n(cell,"id")));
        for(int step=0;step<2;step++) {
            var next=new LinkedHashSet<Long>();
            for(long from:frontier)for(var edge:store.configs(game,ResourceKind.EDGE,true)) {
                if(!Set.of("NORMAL","EVERFREE").contains(s(edge,"edge_type")) || n(edge,"passable")!=1 || "GAP_JUMP".equals(s(edge,"required_ability")))continue;
                long first=n(edge,"from_cell_id"),second=n(edge,"to_cell_id"),target=first==from?second:second==from?first:-1;
                if(target<=0 || !known.contains(target) || blocks.isCellBlockedForPlayer(session,owner,target))continue;
                if(edge.get("required_item_id")!=null && store.rows("SELECT id FROM player_item WHERE game_id=? AND player_id=? AND item_id=? AND location IN('HAND','EQUIPPED')",game,player,n(edge,"required_item_id")).isEmpty())continue;
                if(reached.add(target))next.add(target);
            }
            frontier=next;
        }
        return reached;
    }
    public List<Map<String,Object>> targets(long game,long player){
        var cells=cells(game,player);
        return store.rows("SELECT id,user_id,current_cell_id FROM game_player WHERE game_id=? AND id<>? ORDER BY id",game,player).stream().filter(target->cells.contains(n(target,"current_cell_id"))).map(target->opponentTargets.decorate(game,player,n(target,"id"),Map.<String,Object>of("targetPlayerId",n(target,"id"),"userId",n(target,"user_id"),"cellId",n(target,"current_cell_id")))).toList();
    }
    public void use(long game,long player,Map<String,Object> owned,Map<String,Object> payload){
        String mode=s(payload,"useMode");long instance=n(owned,"id");
        if(!Set.of("SELF","THROW").contains(Objects.toString(mode,"")))throw new BusinessException(ErrorCode.PARAM_INVALID,"苹果派必须选择SELF或THROW");
        if(!payload.keySet().equals(mode.equals("SELF")?Set.of("playerItemId","useMode"):Set.of("playerItemId","useMode","targetPlayerId")))throw new BusinessException(ErrorCode.PARAM_INVALID,"苹果派参数与所选模式不一致");
        com.ariaplume.es.game.engine.pending.PendingParameters.positive(payload,"playerItemId");
        long turn=n(store.clock(game,player),"personal_turn_no");
        var source=Map.<String,Object>of("itemId",1019,"playerItemId",instance,"gameItemCardId",n(owned,"item_card_id"),"sourcePlayerId",player,"operationId",com.ariaplume.es.history.service.GameOperationEventScope.current().operationId());
        if(mode.equals("SELF")) {
            var data=new LinkedHashMap<String,Object>(Map.of("strength",2,"speed",2,"social",2));data.put("source",source);
            long effect=store.insert("INSERT INTO game_runtime_effect(game_id,player_id,source_code,source_key,phase,priority,payload_json,starts_personal_turn,expires_personal_turn,status) VALUES(?,?,'ITEM_ATTRIBUTE',?,'PASSIVE',0,?,?,?,'ACTIVE')",game,player,"ITEM:"+instance,json(data),turn,turn);
            facts.event(game,player,"EFFECT_APPLIED","EFFECT",effect,"ITEM",1019L,"SUCCESS","ATTRIBUTE_EFFECT",null,Map.of("attributes",Map.of("strength",2,"speed",2,"social",2),"itemSource",source,"startsPersonalTurn",turn,"expiresPersonalTurn",turn));
        } else {
            if(!(payload.get("targetPlayerId") instanceof Integer || payload.get("targetPlayerId") instanceof Long) || n(payload,"targetPlayerId")<=0)throw new BusinessException(ErrorCode.PARAM_INVALID);
            long target=n(payload,"targetPlayerId");
            opponentTargets.require(game,player,target);
            if(targets(game,player).stream().noneMatch(candidate->n(candidate,"targetPlayerId")==target))throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE,"目标不在两格合法普通道路范围内");
            var data=new LinkedHashMap<>(source);data.put("affectedPlayerId",target);data.put("pendingSkipTurns",1);data.put("effectiveAt","NEXT_PERSONAL_START");data.put("clearAt","CONSUMED_AT_NEXT_PERSONAL_START");
            var existing=store.optional("SELECT * FROM game_runtime_effect WHERE game_id=? AND player_id=? AND source_code='APPLE_PIE_SKIP_NEXT' AND status='ACTIVE'",game,target);
            if(existing==null)store.insert("INSERT INTO game_runtime_effect(game_id,player_id,source_code,source_key,phase,priority,payload_json,starts_personal_turn,status) VALUES(?,?,'APPLE_PIE_SKIP_NEXT',?,'STATE',0,?,?,'ACTIVE')",game,target,"APPLE_PIE:"+instance,json(data),n(store.clock(game,target),"personal_turn_no"));
            facts.event(game,player,"APPLE_PIE_HIT","PLAYER",target,"ITEM",1019L,"SUCCESS","PENDING_SKIP",null,Map.of("targetPlayerId",target,"pendingSkipTurns",1,"alreadyPending",existing!=null,"itemSource",source));
        }
    }
    public boolean consumeSkip(long game,long player){
        var effect=store.optional("SELECT * FROM game_runtime_effect WHERE game_id=? AND player_id=? AND source_code='APPLE_PIE_SKIP_NEXT' AND status='ACTIVE'",game,player);
        if(effect==null)return false;
        var data=new LinkedHashMap<>(object(effect.get("payload_json")));data.put("pendingSkipTurns",0);data.put("appliedPersonalTurn",n(store.clock(game,player),"personal_turn_no"));data.put("clearAt","OWN_END");
        store.changed("UPDATE game_runtime_effect SET status='CONSUMED',payload_json=? WHERE game_id=? AND id=? AND status='ACTIVE'",json(data),game,n(effect,"id"));
        facts.event(game,player,"APPLE_PIE_SKIP_CONSUMED","EFFECT",n(effect,"id"),"ITEM",1019L,"SUCCESS","SKIP_CURRENT_TURN",null,data);return true;
    }
    public List<Map<String,Object>> states(long game){
        var result=new ArrayList<Map<String,Object>>();
        for(var row:store.rows("SELECT * FROM game_runtime_effect WHERE game_id=? AND source_code='APPLE_PIE_SKIP_NEXT' AND status IN('ACTIVE','CONSUMED') ORDER BY id",game)) {
            var value=new LinkedHashMap<>(object(row.get("payload_json")));long player=n(row,"player_id");boolean pending="ACTIVE".equals(s(row,"status"));
            if(!pending && (n(value,"appliedPersonalTurn")!=n(store.clock(game,player),"personal_turn_no") || store.rows("SELECT id FROM game_runtime_effect WHERE game_id=? AND player_id=? AND source_code='SKIP_CURRENT' AND status='ACTIVE' AND starts_personal_turn=?",game,player,n(value,"appliedPersonalTurn")).isEmpty()))continue;
            value.put("effectId",n(row,"id"));value.put("affectedPlayerId",player);value.put("status",pending?"PENDING_NEXT_TURN":"SKIPPING_THIS_TURN");result.add(value);
        }
        return result;
    }
}
