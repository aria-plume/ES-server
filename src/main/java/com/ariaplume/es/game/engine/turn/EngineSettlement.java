package com.ariaplume.es.game.engine.turn;

import com.ariaplume.es.game.engine.*;
import com.ariaplume.es.game.engine.resource.ResourceKind;
import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.game.mapper.GameSessionMapper;
import com.ariaplume.es.room.lifecycle.RoomGameLifecycleService;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.*;
import static com.ariaplume.es.game.engine.EngineStore.*;

@Service
@Primary
public class EngineSettlement  {
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy private com.ariaplume.es.game.engine.skill.SkillDispatcher characters;
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy private com.ariaplume.es.game.engine.theft.EngineTheft theft;
    @org.springframework.beans.factory.annotation.Autowired private com.ariaplume.es.game.publicoperation.GamePublicOperations publicOperations;
    private final EngineStore store;private final EngineFacts facts;private final GameSessionMapper sessions;
    private final RoomGameLifecycleService rooms;
    private final org.springframework.beans.factory.ObjectProvider<com.ariaplume.es.quest.event.QuestRewardItemEventService> events;
    public EngineSettlement(EngineStore store,EngineFacts facts,GameSessionMapper sessions,RoomGameLifecycleService rooms,
                             org.springframework.beans.factory.ObjectProvider<com.ariaplume.es.quest.event.QuestRewardItemEventService> events){
        this.store=store;this.facts=facts;this.sessions=sessions;this.rooms=rooms;this.events=events;
    }

    public boolean scanAtEnd(long gameId) {
        var state=store.state(gameId);
        if(!"END".equals(s(state,"phase")))throw new IllegalStateException("普通胜利只能在结束阶段比较");
        var ranking=ranking(gameId);if(ranking.isEmpty() || n(ranking.get(0),"comparisonScore")<20)return false;
        long highest=n(ranking.get(0),"comparisonScore");
        finish(gameId,"PRESTIGE",ranking.stream().filter(p->n(p,"comparisonScore")==highest).map(p->n(p,"userId")).toList(),ranking);
        return true;
    }
    @Transactional public String finishGameImmediately(Long gameId,GamePlayer player,Long version,String reason) {
        sessions.selectByIdForUpdate(gameId);store.state(gameId);
        if(!"RUNNING".equals(s(store.one("SELECT * FROM game_session WHERE id=?",gameId),"status")))return null;
        finish(gameId,"SPECIAL",List.of(player.getUserId()),ranking(gameId));return reason;
    }
    public List<Map<String,Object>> ranking(long gameId) {
        var rows=new ArrayList<Map<String,Object>>();
        for(var p:store.rows("SELECT * FROM game_player WHERE game_id=? ORDER BY turn_order,id",gameId)) {
            var character=store.admitted(gameId,ResourceKind.CHARACTER,n(p,"initial_character_id"));
            long raw=n(p,"prestige");long score=characters.comparisonScore(gameId,n(p,"id"),raw);
            var row=new LinkedHashMap<String,Object>();row.put("playerId",n(p,"id"));row.put("userId",n(p,"user_id"));
            row.put("rawPrestige",raw);row.put("comparisonScore",score);row.put("turnOrder",n(p,"turn_order"));rows.add(row);
        }
        rows.sort(Comparator.<Map<String,Object>>comparingLong(r->n(r,"comparisonScore")).reversed().thenComparingLong(r->n(r,"turnOrder")));
        long prior=Long.MIN_VALUE;int rank=0;
        for(int i=0;i<rows.size();i++){long score=n(rows.get(i),"comparisonScore");if(i==0||score!=prior)rank=i+1;rows.get(i).put("rank",rank);prior=score;}
        return rows;
    }
    @Transactional
    public void abort(long gameId,long actorUserId) {
        var session=sessions.selectByIdForUpdate(gameId);store.state(gameId);
        if(session==null || !"RUNNING".equals(session.getStatus()))return;
        try(var scope=com.ariaplume.es.history.service.GameOperationEventScope.open(gameId,"ABORT:"+gameId,"FINISH_GAME","PLAYER",actorUserId)) {
            if(sessions.finishGame(gameId,null)!=1)throw new IllegalStateException("终止对局状态写入失败");
            store.changed("UPDATE game_session SET state_version=state_version+1 WHERE id=?",gameId);
            store.changed("INSERT INTO game_final_result(game_id,result_kind,winner_user_ids,ranking_json,settlement_key) VALUES(?,'ABORTED','[]',?,?)",gameId,json(ranking(gameId)),"FINISH:"+gameId);
            facts.event(gameId,n(store.state(gameId),"current_player_id"),"GAME_ABORTED","GAME",gameId,"GAME",gameId,"ABORTED","GAME_STATUS",null,Map.of("reason","OWNER_FINISHED"));
            theft.ended(gameId);
            // 仍走唯一结构化事件入口；已结束对局不会继续推进任务或奖励。
            events.getObject().flush(scope);
            rooms.resetRoomAfterGame(gameId);
            var operator=store.optional("SELECT id FROM game_player WHERE game_id=? AND user_id=?",gameId,actorUserId);
            publicOperations.ended(gameId,operator==null?null:n(operator,"id"),"PLAYER");
        }
    }
    private void finish(long gameId,String kind,List<Long> winners,List<Map<String,Object>> ranking) {
        if(sessions.finishGame(gameId,winners.get(0))!=1)throw new IllegalStateException("胜利状态条件写入失败");
        for(var row:ranking)row.put("winner",winners.contains(n(row,"userId")));
        store.changed("INSERT INTO game_final_result(game_id,result_kind,winner_user_ids,ranking_json,settlement_key) VALUES(?,?,?,?,?)",
                gameId,kind,json(winners),json(ranking),"FINISH:"+gameId);
        for(var row:ranking)if(n(row,"rawPrestige")!=n(row,"comparisonScore"))publicOperations.character(gameId,n(row,"playerId"),"FINAL_COMPARISON",Map.of("rawPrestige",n(row,"rawPrestige"),"comparisonScore",n(row,"comparisonScore"),"amount",n(row,"comparisonScore")-n(row,"rawPrestige")));
        long actor=n(store.state(gameId),"current_player_id");
        facts.event(gameId,actor,"GAME_FINISHED","GAME",gameId,"GAME",gameId,"SUCCESS","GAME_STATUS",null,Map.of("resultKind",kind,"winnerUserIds",winners));
        theft.ended(gameId);
        rooms.resetRoomAfterGame(gameId);
        publicOperations.ended(gameId,null,"SYSTEM");
    }
}
