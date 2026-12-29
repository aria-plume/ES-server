package com.ariaplume.es.game.engine.pending;

import com.ariaplume.es.game.engine.EngineStore;
import org.springframework.stereotype.Repository;
import java.util.*;
import static com.ariaplume.es.game.engine.EngineStore.*;

// 生产待办表的唯一写入口，沿用原事务和对局锁，不创建独立提交。
@Repository
public class PendingRepository {
    private final EngineStore store;
    public PendingRepository(EngineStore store){this.store=store;}
    private void locked(long game){if(!org.springframework.transaction.support.TransactionSynchronizationManager.isActualTransactionActive())throw new IllegalStateException("待办写入必须处于原对局事务");store.one("SELECT id FROM game_session WHERE id=? FOR UPDATE",game);}
    public long create(long game,long player,String kind,String source,Long sourceId,List<Map<String,Object>> candidates,String operation){
        locked(game);long seq=n(store.one("SELECT COALESCE(MAX(queue_seq),0)+1 AS next_seq FROM game_pending_reward WHERE game_id=?",game),"next_seq");
        return store.insert("INSERT INTO game_pending_reward(game_id,player_id,queue_seq,kind,source_type,source_id,status,candidates_json,source_operation_id) VALUES(?,?,?,?,?,?,'PENDING',?,?)",game,player,seq,kind,source,sourceId,json(candidates),operation);
    }
    public void drawSummary(long game,long id,Object summary){locked(game);store.changed("UPDATE game_pending_reward SET draw_summary_json=? WHERE id=? AND game_id=?",json(summary),id,game);}
    public void finish(long game,long id,String status,boolean updateReason,String reason){
        if(!Set.of("CLAIMED","ABANDONED","SKIPPED").contains(status))throw new IllegalArgumentException("非法待办终态");locked(game);
        if(updateReason)store.changed("UPDATE game_pending_reward SET status=?,unavailable_reason=? WHERE id=? AND game_id=? AND status='PENDING'",status,reason,id,game);
        else store.changed("UPDATE game_pending_reward SET status=? WHERE id=? AND game_id=? AND status='PENDING'",status,id,game);
    }
    public void refresh(long game,long id,List<Map<String,Object>> candidates,boolean updateReason,String reason){locked(game);if(updateReason)store.changed("UPDATE game_pending_reward SET candidates_json=?,unavailable_reason=? WHERE id=? AND game_id=? AND status='PENDING'",json(candidates),reason,id,game);else store.changed("UPDATE game_pending_reward SET candidates_json=? WHERE id=? AND game_id=? AND status='PENDING'",json(candidates),id,game);}
}
