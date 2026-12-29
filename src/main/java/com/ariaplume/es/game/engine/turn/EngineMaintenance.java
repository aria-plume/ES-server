package com.ariaplume.es.game.engine.turn;

import com.ariaplume.es.game.engine.*;
import com.ariaplume.es.game.engine.check.EngineChecks;
import com.ariaplume.es.game.engine.pending.PendingService;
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
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy private com.ariaplume.es.game.engine.review.boss.BossReviewService bossChoices;
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy private com.ariaplume.es.game.engine.review.duel.QuestDuel duel;
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy private com.ariaplume.es.game.engine.review.ReviewRuntime review;
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy com.ariaplume.es.game.engine.pending.PendingEffects pendingEffects;

    @org.springframework.beans.factory.annotation.Autowired private com.ariaplume.es.game.engine.action.EnginePartnerToken token;
    @org.springframework.beans.factory.annotation.Autowired private com.ariaplume.es.game.engine.theft.EngineTheftPenalty theftPenalty;
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy private com.ariaplume.es.game.engine.theft.EngineTheft theft;
    private final EngineStore store;private final GameSessionMapper sessions;private final EnginePhases phases;
    private final PendingService rewards;private final PendingGameCheckMapper pending;private final EngineChecks checks;private final QuestRewardItemEventService events;
    private final com.ariaplume.es.game.engine.connection.EngineConnections connections;
    @org.springframework.beans.factory.annotation.Autowired private com.ariaplume.es.game.engine.check.EngineServerDice serverDice;
    @org.springframework.beans.factory.annotation.Autowired private com.ariaplume.es.game.publicoperation.GamePublicOperations publicOperations;
    public EngineMaintenance(EngineStore store,GameSessionMapper sessions,EnginePhases phases,PendingService rewards,PendingGameCheckMapper pending,EngineChecks checks,QuestRewardItemEventService events,com.ariaplume.es.game.engine.connection.EngineConnections connections) {
        this.store=store;this.sessions=sessions;this.phases=phases;this.rewards=rewards;this.pending=pending;this.checks=checks;this.events=events;this.connections=connections;
    }
    @Transactional
    public void advance(long gameId) {
        var session=sessions.selectByIdForUpdate(gameId);
        if(session==null || !"RUNNING".equals(session.getStatus()))return;
        connections.expireAll(gameId);
        var tokenHead=rewards.head(gameId);
        if(tokenHead!=null && "TOKEN_CHOICE".equals(s(tokenHead,"kind"))){
            if(!token.due(tokenHead))return;
            try(var scope=GameOperationEventScope.open(gameId,"TOKEN_TIMEOUT:"+n(tokenHead,"id"),"SYSTEM_ADVANCE","SYSTEM",null)){
                store.changed("UPDATE game_session SET state_version=state_version+1 WHERE id=? AND state_version=?",gameId,sessions.selectByIdForUpdate(gameId).getStateVersion());
                rewards.resolveOfflineHead(gameId,n(tokenHead,"player_id"));events.flush(scope);
                recordChoiceLog(gameId,n(tokenHead,"player_id"),scope);
            }return;
        }
        var penaltyState=theft.active(gameId);
        if(theftPenalty.waiting(penaltyState)){
            var penalty=object(object(penaltyState.get("result_json")).get("penalty"));
            if(LocalDateTime.parse(s(penalty,"expiresAt")).isAfter(LocalDateTime.now()))return;
            try(var scope=GameOperationEventScope.open(gameId,"THEFT_PENALTY_TIMEOUT:"+n(penaltyState,"id"),"STEAL","SYSTEM",null)){
                store.changed("UPDATE game_session SET state_version=state_version+1 WHERE id=? AND state_version=?",gameId,sessions.selectByIdForUpdate(gameId).getStateVersion());
                rewards.resolveOfflineHead(gameId,n(penaltyState,"attacker_player_id"));events.flush(scope);
                recordChoiceLog(gameId,n(penaltyState,"attacker_player_id"),scope);
                publicOperations.capture(gameId,n(penaltyState,"attacker_player_id"),"SYSTEM_ADVANCE","SYSTEM",null,null);
            }return;
        }
        var theftState=theft.active(gameId);if(theftState!=null && "CHECKING".equals(s(theftState,"status"))){theft.maintain(gameId,false);return;}
        var state=store.state(gameId);if(s(state,"paused_reason")!=null)return;
        if(review.foreignCheck(gameId,n(state,"current_player_id")) && pending.selectActiveByGameAndPlayer(gameId,n(state,"current_player_id"))==null)return;
        session=sessions.selectByIdForUpdate(gameId);
        long current=n(state,"current_player_id");var head=rewards.head(gameId);
        long waiting=head==null?current:n(head,"player_id");var player=store.player(gameId,waiting);
        boolean offline=connections.fallbackDue(player) || head!=null && duel.attributeDue(head) || bossChoices.choiceDue(head);
        boolean phaseWork=!"MIDDLE".equals(s(state,"phase")) && head==null;
        boolean noForcedTarget=head!=null && "FORCED_TARGET".equals(s(head,"kind")) && pendingEffects.legalForcedCandidates(gameId,head).isEmpty();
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
            var currentHead=rewards.head(gameId);
            if(head!=null && currentHead!=null && n(currentHead,"id")==n(head,"id") && n(currentHead,"player_id")==waiting && (offline || noForcedTarget)) {
                rewards.resolveOfflineHead(gameId,waiting);
            }
            events.flush(scope);phases.resume(gameId);events.flush(scope);
            if(offline && waiting==current && connections.fallbackDue(store.player(gameId,current)) && rewards.head(gameId)==null && !review.waitingCheck(gameId) && "MIDDLE".equals(s(store.state(gameId),"phase")) && n(store.state(gameId),"current_player_id")==current)phases.end(gameId);
            events.flush(scope);
            publicOperations.capture(gameId,current,resolved==null?"SYSTEM_ADVANCE":"SYSTEM_TERMINAL","SYSTEM",check==null?null:check.getId(),resolved);
        }
    }
    private void recordChoiceLog(long game,long player,GameOperationEventScope scope){
        if(scope.playerMessage()!=null)store.insert("INSERT INTO game_action_log(game_id,player_id,action_type,message,state_version) VALUES(?,?,?,?,?)",game,player,"SYSTEM_ADVANCE",scope.playerMessage(),n(store.one("SELECT state_version FROM game_session WHERE id=?",game),"state_version"));
    }
}
