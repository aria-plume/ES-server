package com.ariaplume.es.game.engine;

import com.ariaplume.es.game.engine.reward.EngineRewards;
import com.ariaplume.es.history.entity.GameEventLog;
import com.ariaplume.es.history.service.GameOperationEventScope;
import org.springframework.stereotype.Service;
import java.util.*;
import static com.ariaplume.es.game.engine.EngineStore.*;

// 同一操作的附加效果仍走原 FIFO；持久化执行键阻止资源事件递归重复触发。
@Service
public class EngineEffectReactions {
    private final EngineStore store;private final EngineRewards rewards;
    public EngineEffectReactions(EngineStore store,EngineRewards rewards){this.store=store;this.rewards=rewards;}
    public void consume(GameEventLog event) {
        if(event.getPlayerId()==null)return;
        long game=event.getGameId(),player=event.getPlayerId(),turn=n(store.clock(game,player),"personal_turn_no");
        for(var effect:store.rows("SELECT * FROM game_runtime_effect WHERE game_id=? AND player_id=? AND phase='EVENT' AND status='ACTIVE' AND starts_personal_turn<=? AND (expires_personal_turn IS NULL OR expires_personal_turn>=?) ORDER BY priority,id",game,player,turn,turn)) {
            if(!"RUNNING".equals(s(store.one("SELECT status FROM game_session WHERE id=?",game),"status")))return;
            var payload=object(effect.get("payload_json"));if(!event.getEventType().equals(s(payload,"onEvent")))continue;
            String key="REACTION:"+n(effect,"id")+":"+GameOperationEventScope.current().operationId();
            if(store.jdbc().update("INSERT IGNORE INTO game_phase_execution(game_id,player_id,personal_turn_no,phase,effect_code,priority,status) VALUES(?,?,?,'EVENT',?,?,'PROCESSING')",game,player,turn,key,n(effect,"priority"))!=1)continue;
            rewards.applyPayload(game,player,payload,s(effect,"source_code"),n(effect,"id"));
            store.changed("UPDATE game_phase_execution SET status='DONE',result_json=? WHERE game_id=? AND player_id=? AND personal_turn_no=? AND phase='EVENT' AND effect_code=? AND status='PROCESSING'",json(Map.of("eventId",event.getId())),game,player,turn,key);
        }
    }
}
