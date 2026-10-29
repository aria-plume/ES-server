package com.ariaplume.es.game.engine.check;

import com.ariaplume.es.game.engine.EngineStore;
import com.ariaplume.es.rule.check.mapper.PendingGameCheckMapper;
import com.ariaplume.es.rule.check.entity.PendingGameCheck;
import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import org.springframework.stereotype.Service;
import java.util.*;
import static com.ariaplume.es.game.engine.EngineStore.*;

@Service
public class EnginePendingVersions {
    private final EngineStore store;private final PendingGameCheckMapper pending;
    private final EngineCheckContext context;
    public EnginePendingVersions(EngineStore store,PendingGameCheckMapper pending,EngineCheckContext context){this.store=store;this.pending=pending;this.context=context;}
    // 调用方必须先锁对局。连接变化和维护取消复用同一套严格同步规则。
    public long increment(long game,long excludedCheck) {
        var session=store.one("SELECT * FROM game_session WHERE id=? FOR UPDATE",game);long old=n(session,"state_version");
        var valid=new ArrayList<PendingGameCheck>();
        for(var c:pending.selectOtherWaitingByGameForUpdate(game,excludedCheck))if(context.valid(c,old))valid.add(c);
        store.changed("UPDATE game_session SET state_version=state_version+1 WHERE id=? AND state_version=?",game,old);
        for(var c:valid)if(pending.synchronizeWaitingVersion(c.getId(),game,old,old+1)!=1)throw new BusinessException(ErrorCode.CHECK_STATE_CONFLICT);
        return old+1;
    }
}
