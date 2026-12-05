package com.ariaplume.es.game.engine.turn;

import com.ariaplume.es.game.engine.*;
import com.ariaplume.es.game.engine.check.EngineChecks;
import com.ariaplume.es.game.engine.reward.EngineRewards;
import com.ariaplume.es.game.mapper.GameSessionMapper;
import com.ariaplume.es.history.service.GameOperationEventScope;
import com.ariaplume.es.quest.event.QuestRewardItemEventService;
import com.ariaplume.es.rule.check.mapper.PendingGameCheckMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDateTime;
import java.util.*;
import static com.ariaplume.es.game.engine.EngineStore.*;

@Service
public class EngineMaintenance {
    private final EngineStore store;private final GameSessionMapper sessions;private final EnginePhases phases;
    private final EngineRewards rewards;private final PendingGameCheckMapper pending;private final EngineChecks checks;private final QuestRewardItemEventService events;
    private final com.ariaplume.es.game.engine.connection.EngineConnections connections;
    @org.springframework.beans.factory.annotation.Autowired private com.ariaplume.es.game.engine.check.EngineServerDice serverDice;
    @org.springframework.beans.factory.annotation.Autowired private com.ariaplume.es.game.publicoperation.GamePublicOperations publicOperations;
    public EngineMaintenance(EngineStore store,GameSessionMapper sessions,EnginePhases phases,EngineRewards rewards,PendingGameCheckMapper pending,EngineChecks checks,QuestRewardItemEventService events,com.ariaplume.es.game.engine.connection.EngineConnections connections) {
        this.store=store;this.sessions=sessions;this.phases=phases;this.rewards=rewards;this.pending=pending;this.checks=checks;this.events=events;this.connections=connections;
    }
    @Transactional
    public void advance(long gameId) {
        var session=sessions.selectByIdForUpdate(gameId);
        if(session==null || !"RUNNING".equals(session.getStatus()))return;
        connections.expireAll(gameId);
        var state=store.state(gameId);if(s(state,"paused_reason")!=null)return;
        session=sessions.selectByIdForUpdate(gameId);
        long current=n(state,"current_player_id");var head=rewards.head(gameId);
        long waiting=head==null?current:n(head,"player_id");var player=store.player(gameId,waiting);
        boolean offline=connections.fallbackDue(player);
        boolean phaseWork=!"MIDDLE".equals(s(state,"phase")) && head==null;
        boolean noForcedTarget=head!=null && "FORCED_TARGET".equals(s(head,"kind")) && rewards.legalForcedCandidates(gameId,head).isEmpty();
        if(!offline && !phaseWork && !noForcedTarget)return;
        String operation="SYSTEM:"+gameId+":"+session.getStateVersion();
        try(var scope=GameOperationEventScope.open(gameId,operation,"SYSTEM_ADVANCE","SYSTEM",null)) {
            var check=pending.selectActiveByGameAndPlayer(gameId,current);
            EngineChecks.Resolution resolved=null;
            // 后台也始终先持有对局锁，再锁判定。每个资格/阶段均有持久化去重依据。
            if(check!=null) {
                if(!connections.fallbackDue(store.player(gameId,current)))return;
                check=pending.selectByIdForUpdate(check.getId());publicOperations.bindCheck(gameId,current,check.getId());resolved=checks.finish(check,serverDice.fallback(check),true);
            } else store.changed("UPDATE game_session SET state_version=state_version+1 WHERE id=? AND state_version=?",gameId,session.getStateVersion());
            if(head!=null && (offline || noForcedTarget)) {
                rewards.resolveOfflineHead(gameId,waiting);
            }
            events.flush(scope);phases.resume(gameId);events.flush(scope);
            if(offline && rewards.head(gameId)==null && "MIDDLE".equals(s(store.state(gameId),"phase")) && n(store.state(gameId),"current_player_id")==current)phases.end(gameId);
            events.flush(scope);
            publicOperations.capture(gameId,current,resolved==null?"SYSTEM_ADVANCE":"SYSTEM_TERMINAL","SYSTEM",check==null?null:check.getId(),resolved);
        }
    }
}
