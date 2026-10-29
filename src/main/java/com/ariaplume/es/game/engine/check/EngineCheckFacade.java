package com.ariaplume.es.game.engine.check;

import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.game.engine.*;
import com.ariaplume.es.game.engine.turn.EnginePhases;
import com.ariaplume.es.game.idempotency.GameRequestIdempotencyService;
import com.ariaplume.es.game.mapper.GameSessionMapper;
import com.ariaplume.es.history.service.GameOperationEventScope;
import com.ariaplume.es.quest.event.QuestRewardItemEventService;
import com.ariaplume.es.rule.check.dto.SubmitCheckRollRequest;
import com.ariaplume.es.rule.check.entity.PendingGameCheck;
import com.ariaplume.es.rule.check.mapper.PendingGameCheckMapper;
import com.ariaplume.es.rule.check.vo.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDateTime;
import java.security.SecureRandom;
import java.util.*;
import static com.ariaplume.es.game.engine.EngineStore.*;

@Service
public class EngineCheckFacade {
    private final EngineStore store;private final EngineQueries queries;private final GameSessionMapper sessions;
    private final PendingGameCheckMapper pending;private final GameRequestIdempotencyService dedup;
    private final EngineChecks checks;private final EngineFacts facts;private final QuestRewardItemEventService events;private final EnginePhases phases;
    private final EnginePendingVersions versions;
    private final EngineRerolls rerolls;private final EngineCheckContext context;
    private final com.ariaplume.es.game.engine.quest.EngineQuests quests;
    public EngineCheckFacade(EngineStore store,EngineQueries queries,GameSessionMapper sessions,PendingGameCheckMapper pending,
                             GameRequestIdempotencyService dedup,EngineChecks checks,EngineFacts facts,QuestRewardItemEventService events,EnginePhases phases,EnginePendingVersions versions,EngineRerolls rerolls,EngineCheckContext context,com.ariaplume.es.game.engine.quest.EngineQuests quests) {
        this.store=store;this.queries=queries;this.sessions=sessions;this.pending=pending;this.dedup=dedup;this.checks=checks;this.facts=facts;this.events=events;this.phases=phases;this.versions=versions;
        this.rerolls=rerolls;this.context=context;this.quests=quests;
    }
    @Transactional(readOnly=true)
    public PendingCheckVO get(long gameId,String authorization) {
        long player=queries.authorize(gameId,authorization);var check=pending.selectActiveByGameAndPlayer(gameId,player);
        // 查询保持只读，损坏快照交由后台维护，不在 GET 里扣费或取消。
        return check==null?null:rerolls.view(check);
    }
    @Transactional
    public CheckRollResponse roll(long gameId,long checkId,SubmitCheckRollRequest request,String authorization) {
        if(sessions.selectByIdForUpdate(gameId)==null)throw new BusinessException(ErrorCode.GAME_NOT_FOUND);
        long player=queries.authorize(gameId,authorization);var check=pending.selectByIdForUpdate(checkId);
        if(check==null || !Objects.equals(check.getGameId(),gameId))throw new BusinessException(ErrorCode.CHECK_NOT_FOUND);
        if(!Objects.equals(check.getPlayerId(),player))throw new BusinessException(ErrorCode.AUTH_PERMISSION_DENIED);
        if(EngineAdmission.activeDice(store.state(gameId)) && (request.getRequestId()==null || request.getRequestId().isBlank()))throw new BusinessException(ErrorCode.PARAM_INVALID,"最终投骰必须提供requestId");
        request.setRequestId(dedup.normalizeRequestId(request.getRequestId()));
        var record=dedup.begin(gameId,player,request.getRequestId(),"CHECK_ROLL",dedup.hash(new Fingerprint(checkId,request)));
        if("COMPLETED".equals(record.getStatus()))return dedup.replay(record,CheckRollResponse.class);
        if(request.getDice()==null || request.getDice()<1 || request.getDice()>6)throw new BusinessException(ErrorCode.PARAM_INVALID,"骰点必须是1到6的整数");
        if(!Objects.equals(request.getStateVersion(),check.getStateVersion()))throw new BusinessException(ErrorCode.GAME_STATE_VERSION_EXPIRED);
        boolean active=EngineAdmission.activeDice(store.state(gameId));
        if(active && !Objects.equals(request.getAuthorizationRound(),check.getAuthorizationRound()))throw new BusinessException(ErrorCode.CHECK_AUTHORIZATION_EXPIRED);
        try(var scope=GameOperationEventScope.open(gameId,request.getRequestId(),check.getActionType(),"PLAYER",check.getUserId())) {
            var settled=checks.finish(check,request.getDice(),false);var result=settled.checkResult();events.flush(scope);phases.resume(gameId);events.flush(scope);
            String message="PARTNER_RECRUIT".equals(check.getBusinessType())?(settled.partnerOfferId()==null?"招募判定已完成，当前没有可抽取的伙伴卡。":"招募判定已完成，请处理实际抽出的伙伴候选。") : "WORK".equals(check.getBusinessType())?(result.getSuccess()?"打工判定成功，收入已结算。":"打工判定失败，没有打工收入。"):(result.getSuccess()?"任务判定成功。":"任务判定失败，可在满足原费用时重试。");
            var updates=new ArrayList<>(scope.questUpdates());
            // 049失败也返回三项真实目标；仅补展示快照，不再次消费事件或结算。
            if("V2_QUEST".equals(check.getSourceType()) && com.ariaplume.es.game.engine.resource.EngineAttributeQuestRules.supports(store.admitted(gameId,com.ariaplume.es.game.engine.resource.ResourceKind.QUEST,check.getQuestId()))
                    && updates.stream().noneMatch(u->Objects.equals(u.getPlayerQuestId(),check.getPlayerQuestId())))updates.add(quests.snapshot(gameId,player,check.getPlayerQuestId()));
            var response=new CheckRollResponse(rerolls.view(check),request.getDice(),result.getDice(),result,updates,queries.view(gameId,player),message,false);
            var work=settled.workResult();
            if(work!=null)work=new com.ariaplume.es.work.vo.WorkResultVO(check.getSocialCost(),(int)n(store.player(gameId,player),"current_social_points"),work.getRewardCoins(),(int)n(store.player(gameId,player),"coins"),result,false);
            response.setBusinessResults(work,settled.partnerOfferId());
            var logs=new ArrayList<>(scope.logs());logs.add(message);response.setLogs(logs);
            dedup.complete(record,response);return response;
        }
    }
    @Transactional
    public PendingCheckVO reroll(long gameId,long checkId,com.ariaplume.es.rule.check.dto.RequestCheckReroll request,String authorization) {
        if(sessions.selectByIdForUpdate(gameId)==null)throw new BusinessException(ErrorCode.GAME_NOT_FOUND);
        long player=queries.authorize(gameId,authorization);var check=pending.selectByIdForUpdate(checkId);
        if(check==null || !Objects.equals(check.getGameId(),gameId))throw new BusinessException(ErrorCode.CHECK_NOT_FOUND);
        if(!Objects.equals(check.getPlayerId(),player))throw new BusinessException(ErrorCode.AUTH_PERMISSION_DENIED);
        if(request.requestId()==null || request.requestId().isBlank())throw new BusinessException(ErrorCode.PARAM_INVALID,"重投授权必须提供requestId");
        String id=dedup.normalizeRequestId(request.requestId());var record=dedup.begin(gameId,player,id,"CHECK_REROLL",dedup.hash(new RerollFingerprint(checkId,request)));
        if("COMPLETED".equals(record.getStatus()))return dedup.replay(record,PendingCheckVO.class);
        if(request.stateVersion()==null || request.authorizationRound()==null)throw new BusinessException(ErrorCode.PARAM_INVALID);
        try(var scope=GameOperationEventScope.open(gameId,id,check.getActionType(),"PLAYER",check.getUserId())) {
            rerolls.authorize(check,request.stateVersion(),request.authorizationRound());events.flush(scope);
            var response=rerolls.view(check);dedup.complete(record,response);return response;
        }
    }
    @Transactional
    public void maintain(long checkId,boolean onlyDamage) {
        var locator=pending.selectById(checkId);if(locator==null || !store.isNew(locator.getGameId()))return;
        // 普通查询只定位。所有写入始终按对局→判定加锁，并重新读取。
        var session=sessions.selectByIdForUpdate(locator.getGameId());var check=pending.selectByIdForUpdate(checkId);
        if(check==null || !"WAITING_ROLL".equals(check.getStatus()))return;
        store.state(session.getId());String damage=damage(check);
        if(damage!=null){cancel(check,damage);return;}
        if(onlyDamage || check.getExpiresAt().isAfter(LocalDateTime.now()))return;
        try {checks.validate(check);}catch(BusinessException e) {
            if(e.getErrorCode()==ErrorCode.CHECK_STATE_CONFLICT || e.getErrorCode()==ErrorCode.ACTION_NOT_AVAILABLE){cancel(check,"CONTEXT_INVALIDATED");return;}throw e;
        }
        String operation="fallback-check-"+checkId+"-"+check.getAttemptNo();
        try(var scope=GameOperationEventScope.open(check.getGameId(),operation,check.getActionType(),"SYSTEM",null)) {
            checks.finish(check,new SecureRandom().nextInt(6)+1,true);events.flush(scope);phases.resume(check.getGameId());events.flush(scope);
        }
    }
    private void cancel(PendingGameCheck check,String reason) {
        long game=check.getGameId();var session=store.one("SELECT * FROM game_session WHERE id=? FOR UPDATE",game);long old=n(session,"state_version");
        boolean running="RUNNING".equals(s(session,"status"));long version=running?versions.increment(game,check.getId()):old;
        String operation="system-cancel-check-"+check.getId();
        if(pending.cancelWithReason(check.getId(),version,operation,reason)!=1)throw new BusinessException(ErrorCode.CHECK_STATE_CONFLICT);
        try(var scope=GameOperationEventScope.open(game,operation,"CANCEL_PENDING_CHECK","SYSTEM",null)) {
            facts.event(game,check.getPlayerId(),"CHECK_CANCELLED","PENDING_CHECK",check.getId(),"CHECK",check.getId(),"CANCELLED",null,null,Map.of("reason",reason));events.flush(scope);
        }
    }
    private String damage(PendingGameCheck c) {
        return context.damage(c);
    }
    private record Fingerprint(long checkId,SubmitCheckRollRequest request) { }
    private record RerollFingerprint(long checkId,com.ariaplume.es.rule.check.dto.RequestCheckReroll request) { }
}
