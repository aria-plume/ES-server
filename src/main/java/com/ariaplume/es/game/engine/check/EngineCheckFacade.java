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
import java.util.*;
import static com.ariaplume.es.game.engine.EngineStore.*;

@Service
public class EngineCheckFacade {
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy private CoordinatedChecks coordinated;
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy private com.ariaplume.es.game.engine.review.duel.QuestDuel duel;
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy private com.ariaplume.es.game.engine.theft.EngineTheftPenalty theftPenalty;
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy private com.ariaplume.es.game.engine.theft.EngineTheft theft;
    private final EngineStore store;private final EngineQueries queries;private final GameSessionMapper sessions;
    private final PendingGameCheckMapper pending;private final GameRequestIdempotencyService dedup;
    private final EngineChecks checks;private final EngineFacts facts;private final QuestRewardItemEventService events;private final EnginePhases phases;
    private final EnginePendingVersions versions;
    private final EngineRerolls rerolls;private final EngineCheckContext context;
    private final com.ariaplume.es.game.engine.quest.EngineQuests quests;
    @org.springframework.beans.factory.annotation.Autowired private EngineServerDice serverDice;
    @org.springframework.beans.factory.annotation.Autowired private com.ariaplume.es.game.publicoperation.GamePublicOperations publicOperations;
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
    @Transactional(readOnly=true,isolation=org.springframework.transaction.annotation.Isolation.REPEATABLE_READ)
    public Map<String,Object> preview(long game,String action,Long quest,Long instance,Long target,String attribute,String auth){
        long player=queries.authorize(game,auth);
        if(!EngineAdmission.serverDice(store.state(game)))throw new BusinessException(ErrorCode.CHECK_PROTOCOL_MISMATCH);
        var capability=queries.actions(game,player).stream().filter(a->a.getActionType().equals(action)).findFirst().orElseThrow(()->new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE));
        try{
            var result=checks.preview(game,player,action,quest,instance,target,attribute);
            if(!Boolean.TRUE.equals(capability.getAvailable())){result.put("canStart",false);result.put("unavailableReasonCode","ACTION_NOT_AVAILABLE");result.put("unavailableReason",capability.getReason());}
            result.put("stateVersion",n(store.one("SELECT state_version FROM game_session WHERE id=?",game),"state_version"));return result;
        }catch(BusinessException rejected){return new LinkedHashMap<>(Map.of("canStart",false,"unavailableReasonCode",rejected.getErrorCode().getCode(),"unavailableReason",rejected.getMessage(),"actionType",action,"diceProtocol",EngineServerDice.PROTOCOL));}
    }
    @Transactional
    public CheckRollResponse roll(long gameId,long checkId,SubmitCheckRollRequest request,String authorization) {
        return settle(gameId,checkId,request,authorization,false);
    }
    @Transactional
    public CheckRollResponse confirm(long gameId,long checkId,com.ariaplume.es.rule.check.dto.ServerDiceRequest input,String authorization){
        var request=new SubmitCheckRollRequest();request.setRequestId(input.requestId());request.setStateVersion(input.stateVersion());request.setAuthorizationRound(input.authorizationRound());
        return settle(gameId,checkId,request,authorization,true);
    }
    private CheckRollResponse settle(long gameId,long checkId,SubmitCheckRollRequest request,String authorization,boolean server) {
        if(sessions.selectByIdForUpdate(gameId)==null)throw new BusinessException(ErrorCode.GAME_NOT_FOUND);
        long player=queries.authorize(gameId,authorization);var check=pending.selectByIdForUpdate(checkId);
        if(check==null || !Objects.equals(check.getGameId(),gameId))throw new BusinessException(ErrorCode.CHECK_NOT_FOUND);
        if(!Objects.equals(check.getPlayerId(),player))throw new BusinessException(ErrorCode.AUTH_PERMISSION_DENIED);
        if(EngineAdmission.activeDice(store.state(gameId)) && (request.getRequestId()==null || request.getRequestId().isBlank()))throw new BusinessException(ErrorCode.PARAM_INVALID,"最终投骰必须提供requestId");
        request.setRequestId(dedup.normalizeRequestId(request.getRequestId()));
        var record=dedup.begin(gameId,player,request.getRequestId(),server?"CHECK_CONFIRM":"CHECK_ROLL",dedup.hash(new Fingerprint(checkId,request)));
        if("COMPLETED".equals(record.getStatus()))return dedup.replay(record,CheckRollResponse.class);
        if(server!=EngineServerDice.enabled(check))throw new BusinessException(ErrorCode.CHECK_PROTOCOL_MISMATCH);
        if(server){
            checks.validate(check);
            if(!Objects.equals(request.getStateVersion(),check.getStateVersion()))throw new BusinessException(ErrorCode.GAME_STATE_VERSION_EXPIRED);
            if(!Objects.equals(request.getAuthorizationRound(),check.getAuthorizationRound()))throw new BusinessException(ErrorCode.CHECK_AUTHORIZATION_EXPIRED);
            if(EngineServerDice.current(check).isEmpty())throw new BusinessException(ErrorCode.CHECK_DICE_NOT_GENERATED);
            request.setDice((int)n(EngineServerDice.current(check),"rawDice"));
        }
        if(request.getDice()==null || request.getDice()<1 || request.getDice()>6)throw new BusinessException(ErrorCode.PARAM_INVALID,"骰点必须是1到6的整数");
        if(!Objects.equals(request.getStateVersion(),check.getStateVersion()))throw new BusinessException(ErrorCode.GAME_STATE_VERSION_EXPIRED);
        boolean active=EngineAdmission.activeDice(store.state(gameId)) || "FOREST_MOVE".equals(check.getBusinessType());
        if(active && !Objects.equals(request.getAuthorizationRound(),check.getAuthorizationRound()))throw new BusinessException(ErrorCode.CHECK_AUTHORIZATION_EXPIRED);
        try(var scope=GameOperationEventScope.open(gameId,request.getRequestId(),check.getActionType(),"PLAYER",check.getUserId())) {
            if(com.ariaplume.es.game.engine.theft.EngineTheft.owns(check)){
                if(!server)throw new BusinessException(ErrorCode.CHECK_PROTOCOL_MISMATCH);
                theft.ensureControl(check,false);versions.increment(gameId,-1);var theftCheck=pending.selectByIdForUpdate(checkId);theft.confirm(theftCheck,false);events.flush(scope);theftCheck=pending.selectById(checkId);
                var updates=new ArrayList<com.ariaplume.es.quest.vo.QuestUpdateVO>();for(var u:scope.questUpdates())if(store.optional("SELECT id FROM player_quest WHERE game_id=? AND player_id=? AND id=?",gameId,player,u.getPlayerQuestId())!=null)updates.add(quests.snapshot(gameId,player,u.getPlayerQuestId()));
                var result="COMPLETED".equals(theftCheck.getStatus())?new com.ariaplume.es.game.vo.CheckLogVO(theftCheck.getEffectiveDice(),theftCheck.getAttributeType(),theftCheck.getAttributeValue(),theftCheck.getModifier()+EngineServerDice.skillBonus(theftCheck),theftCheck.getFinalValue(),theft.row(theftCheck).get("defender_player_id")==null?theftCheck.getDifficulty():null,theftCheck.getSuccess()):null;
                var response=new CheckRollResponse(rerolls.view(theftCheck),request.getDice(),theftCheck.getEffectiveDice(),result,updates,queries.view(gameId,player),"已锁定本人结果；以偷窃协调状态判断是否结算。",false);response.setTheft(theft.view(theft.row(theftCheck)));response.setLogs(scope.logs());response.setDeckDraws(scope.deckDraws(player));response.setRewardSettlement(scope.rewardDisplay().view(store,gameId,player,scope.createdRewardIds(player)));dedup.complete(record,response);return response;
            }
            publicOperations.bindCheck(gameId,player,checkId);
            var settled=checks.finish(check,request.getDice(),false);var result=settled.checkResult();events.flush(scope);phases.resume(gameId);events.flush(scope);
            String message=settled.storybookMessage()!=null?settled.storybookMessage():
                    "TRIAL_ATTRIBUTE".equals(check.getBusinessType())?"属性骰已确认，请继续确认服务端生成的任务判定。":"QUEST_DUEL".equals(check.getBusinessType())?"本人对决点数已确认，最终结果以双方完成后的对决状态为准。":settled.movement()!=null?("MOVED".equals(settled.movement().getMovementOutcome())?"森林方向骰已结算，已移动到实际落点。":"森林偏移方向无法通行，留在原地，已消耗1行动值。"):
                    "PARTNER_RECRUIT".equals(check.getBusinessType())?(settled.partnerOfferId()==null?"招募判定已完成，当前没有可抽取的伙伴卡。":"招募判定已完成，请处理实际抽出的伙伴候选。") : "WORK".equals(check.getBusinessType())?(result.getSuccess()?"打工判定成功，收入已结算。":"打工判定失败，没有打工收入。"):(result.getSuccess()?"任务判定成功。":"任务判定失败，可在满足原费用时重试。");
            var snapshots=new LinkedHashMap<Long,com.ariaplume.es.quest.vo.QuestUpdateVO>();
            for(var update:scope.questUpdates())snapshots.put(update.getPlayerQuestId(),quests.snapshot(gameId,player,update.getPlayerQuestId()));
            var updates=new ArrayList<>(snapshots.values());
            // 049失败也返回三项真实目标；仅补展示快照，不再次消费事件或结算。
            if("V2_QUEST".equals(check.getSourceType()) && com.ariaplume.es.game.engine.resource.EngineAttributeQuestRules.supports(store.admitted(gameId,com.ariaplume.es.game.engine.resource.ResourceKind.QUEST,check.getQuestId()))
                    && updates.stream().noneMatch(u->Objects.equals(u.getPlayerQuestId(),check.getPlayerQuestId())))updates.add(quests.snapshot(gameId,player,check.getPlayerQuestId()));
            var movement=settled.movement();
            if(movement!=null){var latest=store.player(gameId,player);movement.refreshBalances((int)n(latest,"current_speed_points"),(int)n(latest,"coins"));}
            var response=new CheckRollResponse(rerolls.view(check),request.getDice(),check.getEffectiveDice(),result,updates,queries.view(gameId,player),message,false);
            response.setMovement(movement);
            var work=settled.workResult();
            if(work!=null)work=new com.ariaplume.es.work.vo.WorkResultVO(check.getSocialCost(),(int)n(store.player(gameId,player),"current_social_points"),work.getRewardCoins(),(int)n(store.player(gameId,player),"coins"),result,false);
            response.setBusinessResults(work,settled.partnerOfferId());
            response.setPartnerResult(settled.partnerResult());
            if(server)response.setPendingRewardsCreated(store.rows("SELECT * FROM game_pending_reward WHERE game_id=? AND player_id=? AND source_operation_id=? AND status='PENDING' ORDER BY queue_seq,id",gameId,player,scope.operationId()).stream().filter(row->scope.createdRewardIds(player).contains(n(row,"id"))).map(row->{
                var summary=new LinkedHashMap<String,Object>();summary.put("rewardId",n(row,"id"));summary.put("kind",s(row,"kind"));summary.put("sourceType",s(row,"source_type"));summary.put("sourceId",row.get("source_id"));summary.put("claimCount",1);return (Map<String,Object>)summary;
            }).toList());
            var logs=new ArrayList<>(scope.logs());
            // 故事书仅由 playerFacingMessage 提示，保留抽牌明细和其他来源的独立日志。
            if(settled.storybookMessage()==null)logs.add(message);
            for(var draw:scope.deckDraws(player))if(draw.shortage() && !(settled.storybookMessage()!=null && "STORYBOOK".equals(draw.source())))logs.add(draw.message());
            response.setLogs(logs);
            if(EngineAdmission.deckLifecycle(store.state(gameId)))response.setDeckDraws(scope.deckDraws(player));
            response.setRewardSettlement(scope.rewardDisplay().view(store,gameId,player,scope.createdRewardIds(player)));
            publicOperations.capture(gameId,player,"CHECK_RESOLVED","PLAYER",checkId,response);
            response.getPlayerViewState().getEngineState().put("publicOperation",publicOperations.marker(gameId));
            dedup.complete(record,response);return response;
        }
    }
    @Transactional
    public PendingCheckVO draw(long gameId,long checkId,com.ariaplume.es.rule.check.dto.ServerDiceRequest request,String authorization){
        if(sessions.selectByIdForUpdate(gameId)==null)throw new BusinessException(ErrorCode.GAME_NOT_FOUND);
        long player=queries.authorize(gameId,authorization);var check=pending.selectByIdForUpdate(checkId);
        if(check==null || !Objects.equals(check.getGameId(),gameId))throw new BusinessException(ErrorCode.CHECK_NOT_FOUND);
        if(!Objects.equals(check.getPlayerId(),player))throw new BusinessException(ErrorCode.AUTH_PERMISSION_DENIED);
        String id=dedup.normalizeRequestId(request.requestId());
        var record=dedup.begin(gameId,player,id,"CHECK_DRAW",dedup.hash(new ServerFingerprint(checkId,request)));
        if("COMPLETED".equals(record.getStatus()))return dedup.replay(record,PendingCheckVO.class);
        if(!EngineServerDice.enabled(check))throw new BusinessException(ErrorCode.CHECK_PROTOCOL_MISMATCH);
        if(!Objects.equals(check.getStateVersion(),request.stateVersion()))throw new BusinessException(ErrorCode.GAME_STATE_VERSION_EXPIRED);
        if(!Objects.equals(check.getAuthorizationRound(),request.authorizationRound()))throw new BusinessException(ErrorCode.CHECK_AUTHORIZATION_EXPIRED);
        checks.validate(check);
        try(var scope=GameOperationEventScope.open(gameId,id,check.getActionType(),"PLAYER",check.getUserId())){
            if(com.ariaplume.es.game.engine.theft.EngineTheft.owns(check)){
                theft.ensureControl(check,true);boolean generated=EngineServerDice.current(check).isEmpty();if(generated){versions.increment(gameId,-1);check=pending.selectByIdForUpdate(checkId);serverDice.draw(check,false);}events.flush(scope);if(generated)theft.publish(gameId,check.getBusinessSourceId(),player,"THEFT_DICE_GENERATED");var response=rerolls.view(check);dedup.complete(record,response);return response;
            }
            boolean generated=serverDice.draw(check,true);events.flush(scope);var response=rerolls.view(check);
            if(generated)publicOperations.capture(gameId,player,"DICE_GENERATED","PLAYER",checkId,null);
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
            var authorizationSource=rerolls.authorize(check,request.stateVersion(),request.authorizationRound());events.flush(scope);
            var publicAuthorization=Map.<String,Object>of("socialSpent",authorizationSource.socialSpent(),"skill",Map.of("skill_effect_id",authorizationSource.effectId(),"skill_name",authorizationSource.skillName()));
            if(com.ariaplume.es.game.engine.theft.EngineTheft.owns(check))theft.publish(gameId,check.getBusinessSourceId(),player,"REROLL_AUTHORIZED",publicAuthorization);
            else publicOperations.capture(gameId,player,"REROLL_AUTHORIZED","PLAYER",checkId,publicAuthorization);
            var response=rerolls.view(check);dedup.complete(record,response);return response;
        }
    }
    // 定位查询可能先于对局锁；使用逐语句快照，避免等锁后仍读取技能提交前的旧版本。
    @Transactional(isolation=org.springframework.transaction.annotation.Isolation.READ_COMMITTED)
    public void maintain(long checkId,boolean onlyDamage) {
        var locator=pending.selectById(checkId);if(locator==null || !store.isNew(locator.getGameId()))return;
        // 普通查询只定位。所有写入始终按对局→判定加锁，并重新读取。
        var session=sessions.selectByIdForUpdate(locator.getGameId());var check=pending.selectByIdForUpdate(checkId);
        if(check==null || !"WAITING_ROLL".equals(check.getStatus()))return;
        if(com.ariaplume.es.game.engine.theft.EngineTheft.owns(check)){theft.maintain(check.getGameId(),onlyDamage);return;}
        store.state(session.getId());String damage=damage(check);
        if(damage!=null){cancel(check,damage);return;}
        if(onlyDamage || check.getExpiresAt().isAfter(LocalDateTime.now()))return;
        try {checks.validate(check);}catch(BusinessException e) {
            if(e.getErrorCode()==ErrorCode.CHECK_STATE_CONFLICT || e.getErrorCode()==ErrorCode.ACTION_NOT_AVAILABLE){cancel(check,"CONTEXT_INVALIDATED");return;}throw e;
        }
        String operation="fallback-check-"+checkId+"-"+check.getAttemptNo();
        try(var scope=GameOperationEventScope.open(check.getGameId(),operation,check.getActionType(),"SYSTEM",null)) {
            publicOperations.bindCheck(check.getGameId(),check.getPlayerId(),checkId);
            var settled=checks.finish(check,serverDice.fallback(check),true);events.flush(scope);phases.resume(check.getGameId());events.flush(scope);
            publicOperations.capture(check.getGameId(),check.getPlayerId(),"SYSTEM_TERMINAL","SYSTEM",checkId,settled);
        }
    }
    private void cancel(PendingGameCheck check,String reason) {
        long game=check.getGameId();var session=store.one("SELECT * FROM game_session WHERE id=? FOR UPDATE",game);long old=n(session,"state_version");
        boolean running="RUNNING".equals(s(session,"status"));long version=running?versions.increment(game,check.getId()):old;
        String operation="system-cancel-check-"+check.getId();
        if(pending.cancelWithReason(check.getId(),version,operation,reason)!=1)throw new BusinessException(ErrorCode.CHECK_STATE_CONFLICT);
        try(var scope=GameOperationEventScope.open(game,operation,"CANCEL_PENDING_CHECK","SYSTEM",null)) {
            facts.event(game,check.getPlayerId(),"CHECK_CANCELLED","PENDING_CHECK",check.getId(),"CHECK",check.getId(),"CANCELLED",null,null,Map.of("reason",reason));events.flush(scope);
            if(running)theftPenalty.cancelEscape(check);
            coordinated.cancelled(check);
            publicOperations.capture(game,check.getPlayerId(),"CHECK_CANCELLED","SYSTEM",check.getId(),Map.of("cancellationReason",reason));
        }
    }
    private String damage(PendingGameCheck c) {
        return context.damage(c);
    }
    private record Fingerprint(long checkId,SubmitCheckRollRequest request) { }
    private record RerollFingerprint(long checkId,com.ariaplume.es.rule.check.dto.RequestCheckReroll request) { }
    private record ServerFingerprint(long checkId,com.ariaplume.es.rule.check.dto.ServerDiceRequest request) { }
}
