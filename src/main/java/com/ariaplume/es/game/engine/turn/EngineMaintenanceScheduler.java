package com.ariaplume.es.game.engine.turn;

import com.ariaplume.es.game.engine.EngineStore;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.jdbc.BadSqlGrammarException;
import static com.ariaplume.es.game.engine.EngineStore.n;

@Component
public class EngineMaintenanceScheduler {
    private final EngineStore store;private final EngineMaintenance maintenance;
    private long cursor;
    private final org.slf4j.Logger log=org.slf4j.LoggerFactory.getLogger(getClass());
    private final java.util.Map<Long,Long> lastLog=new java.util.LinkedHashMap<>();
    public EngineMaintenanceScheduler(EngineStore store,EngineMaintenance maintenance){this.store=store;this.maintenance=maintenance;}
    @Scheduled(fixedDelayString="${es.engine.scan-delay-ms:1000}",initialDelayString="${es.engine.initial-delay-ms:3000}")
    public synchronized void scan() {
        try {
            var page=store.rows("SELECT e.game_id FROM game_engine_state e JOIN game_session s ON s.id=e.game_id WHERE e.init_complete=1 AND s.status='RUNNING' AND e.game_id>? ORDER BY e.game_id LIMIT 50",cursor);
            for(var row:page) {
                long game=n(row,"game_id");cursor=game;
                try{maintenance.advance(game);}catch(Exception failure) {
                    long now=System.currentTimeMillis();
                    if(now-lastLog.getOrDefault(game,0L)>60000){
                        if(lastLog.size()>1000)lastLog.clear();lastLog.put(game,now);
                        var safe=new RuntimeException(failure.getClass().getName()+"（连接与异常消息已隐藏）");safe.setStackTrace(failure.getStackTrace());
                        log.error("新引擎维护失败 gameId={}，保留状态供下轮重试",game,safe);
                    }
                }
            }
            if(page.size()<50)cursor=0;
        }catch(BadSqlGrammarException notMigrated){/* 迁移前不触碰旧局，业务入口会返回明确的迁移前提错误。 */}
    }
}
