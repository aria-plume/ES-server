package com.ariaplume.es.game.engine;

import com.ariaplume.es.game.engine.pending.PendingPolicy;
import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.game.dto.GameActionRequest;
import com.ariaplume.es.game.engine.action.*;
import com.ariaplume.es.game.engine.skill.SkillDispatcher;
import com.ariaplume.es.game.engine.check.EngineChecks;
import com.ariaplume.es.game.engine.quest.EngineQuests;
import com.ariaplume.es.game.engine.pending.PendingService;
import com.ariaplume.es.game.engine.turn.EnginePhases;
import com.ariaplume.es.game.idempotency.GameRequestIdempotencyService;
import com.ariaplume.es.game.mapper.GameSessionMapper;
import com.ariaplume.es.game.vo.*;
import com.ariaplume.es.history.service.GameOperationEventScope;
import com.ariaplume.es.partner.vo.PartnerDismissalResultVO;
import com.ariaplume.es.partner.vo.PartnerRecruitPaymentVO;
import com.ariaplume.es.quest.event.QuestRewardItemEventService;
import com.ariaplume.es.rule.check.mapper.PendingGameCheckMapper;
import com.ariaplume.es.rule.check.vo.PendingCheckVO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.*;
import static com.ariaplume.es.game.engine.EngineStore.*;
import static com.ariaplume.es.game.engine.pending.PendingParameters.number;

@Service
public class EngineGameFacade {
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy private com.ariaplume.es.game.engine.check.CoordinatedChecks coordinated;
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy private com.ariaplume.es.game.engine.review.ReviewRuntime review;
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy com.ariaplume.es.game.engine.action.PartnerRosterService roster;

    @org.springframework.beans.factory.annotation.Autowired private com.ariaplume.es.game.engine.action.EngineItemUseEligibility itemUse;
    @org.springframework.beans.factory.annotation.Autowired private com.ariaplume.es.game.engine.resource.EngineEquipmentChanges equipmentChanges;
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy private com.ariaplume.es.game.engine.theft.EngineTheft theft;
    @org.springframework.beans.factory.annotation.Autowired private EngineResourceExchange exchange;
    private final EngineStore store;
    private final EngineQueries queries;
    private final GameSessionMapper sessions;
    private final GameRequestIdempotencyService dedup;
    private final EngineAdmission admission;
    private final EngineMovementActions movement;
    private final EngineItemActions items;
    private final EngineQuestActions questActions;
    private final SkillDispatcher partners;
    private final EngineQuests quests;
    private final PendingService rewards;
    private final EngineChecks checks;
    private final EnginePhases phases;
    private final PendingGameCheckMapper pending;
    private final QuestRewardItemEventService events;
    private final EngineActionViews actionViews;
    private final com.ariaplume.es.game.engine.connection.EngineConnections connections;
    private final com.ariaplume.es.game.engine.check.EngineRerolls rerolls;
    @org.springframework.beans.factory.annotation.Autowired private com.ariaplume.es.game.engine.check.EngineServerDice serverDice;
    @org.springframework.beans.factory.annotation.Autowired private com.ariaplume.es.game.engine.check.EnginePendingVersions pendingVersions;
    @org.springframework.beans.factory.annotation.Autowired private com.ariaplume.es.game.publicoperation.GamePublicOperations publicOperations;

    public EngineGameFacade(EngineStore store,EngineQueries queries,GameSessionMapper sessions,GameRequestIdempotencyService dedup,
                            EngineAdmission admission,EngineMovementActions movement,EngineItemActions items,EngineQuestActions questActions,
                            SkillDispatcher partners,EngineQuests quests,PendingService rewards,EngineChecks checks,EnginePhases phases,
                            PendingGameCheckMapper pending,QuestRewardItemEventService events,EngineActionViews actionViews,com.ariaplume.es.game.engine.connection.EngineConnections connections,com.ariaplume.es.game.engine.check.EngineRerolls rerolls) {
        this.store=store;this.queries=queries;this.sessions=sessions;this.dedup=dedup;this.admission=admission;this.movement=movement;
        this.items=items;this.questActions=questActions;this.partners=partners;this.quests=quests;this.rewards=rewards;this.checks=checks;this.phases=phases;this.pending=pending;this.events=events;this.actionViews=actionViews;this.connections=connections;
        this.rerolls=rerolls;
    }
    @Transactional
    public GameActionResponse submit(long gameId,GameActionRequest request,String authorization) {
        if(sessions.selectByIdForUpdate(gameId)==null)throw new BusinessException(ErrorCode.GAME_NOT_FOUND);
        long playerId=queries.authorize(gameId,authorization);
        if(!Objects.equals(playerId,request.getPlayerId()))throw new BusinessException(ErrorCode.AUTH_PERMISSION_DENIED);
        if(EngineAdmission.activeDice(store.state(gameId)) && (request.getRequestId()==null || request.getRequestId().isBlank()))throw new BusinessException(ErrorCode.PARAM_INVALID,"本批行动必须提供requestId以恢复原响应");
        request.setRequestId(dedup.normalizeRequestId(request.getRequestId()));
        var record=dedup.begin(gameId,playerId,request.getRequestId(),"ACTION",dedup.hash(request));
        // 首次成功但响应丢失时，必须在版本和回合校验之前重放。
        if("COMPLETED".equals(record.getStatus()))return dedup.replay(record,GameActionResponse.class);
        var state=store.state(gameId);var session=store.one("SELECT * FROM game_session WHERE id=?",gameId);
        if(!"RUNNING".equals(s(session,"status")))throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE,"对局已经结束");
        if(!Objects.equals(request.getStateVersion(),n(session,"state_version")))throw new BusinessException(ErrorCode.GAME_STATE_VERSION_EXPIRED);
        String action=request.getActionType();admission.action(action,state);
        var payload=request.getPayload()==null?Map.<String,Object>of():request.getPayload();var head=rewards.head(gameId);
        boolean tokenUse=itemUse.tokenRequest(gameId,playerId,action,payload);
        if(Set.of("USE_ITEM","PLAY_ITEM").contains(action))itemUse.require(gameId,playerId,action,payload);


        boolean questCapacity=head==null || !PendingPolicy.paperQuest(head) || quests.hasCapacity(gameId,playerId);
        if(head!=null && PendingPolicy.paperQuest(head)){
            if("RESOLVE_TURN_START_EFFECT".equals(action)){
                if(!Set.of("rewardId","cardId","abandon").containsAll(payload.keySet()))throw new BusinessException(ErrorCode.PARAM_INVALID);
                com.ariaplume.es.game.engine.pending.PendingParameters.positive(payload,"rewardId");if(!Boolean.TRUE.equals(payload.get("abandon")))com.ariaplume.es.game.engine.pending.PendingParameters.positive(payload,"cardId");
            }
            var paperBlock=PendingPolicy.paperCapacity(head,questCapacity,action,Boolean.TRUE.equals(payload.get("abandon")));
            if(paperBlock!=null)throw paperBlock.exception();
        }
        var previousTheft=theft.active(gameId);

        if("RESOLVE_TURN_START_EFFECT".equals(action) && head!=null && Set.of("THEFT_SELECTION","THEFT_TRANSFER","THEFT_PENALTY","TOKEN_CHOICE").contains(s(head,"source_type"))){
            if(!Set.of("rewardId","cardId","abandon").containsAll(payload.keySet()))throw new BusinessException(ErrorCode.PARAM_INVALID,"偷窃选领只接收rewardId、cardId或abandon");
            com.ariaplume.es.game.engine.pending.PendingParameters.positive(payload,"rewardId");if(!Boolean.TRUE.equals(payload.get("abandon")))com.ariaplume.es.game.engine.pending.PendingParameters.positive(payload,"cardId");
        }
        boolean serverProtocol=payload.containsKey("diceProtocol");
        if(Set.of("QUEST_SOCIAL_CHECK","QUEST_FULL_SOCIAL_CHECK").contains(action) && com.ariaplume.es.game.engine.review.expansion.QuestPackRules.supports(s(store.admitted(gameId,com.ariaplume.es.game.engine.resource.ResourceKind.QUEST,number(payload,"questId")),"quest_code")) && !serverProtocol)throw new BusinessException(ErrorCode.CHECK_PROTOCOL_MISMATCH);
        if("QUEST_FULL_SOCIAL_CHECK".equals(action) && com.ariaplume.es.game.engine.review.partnerquests.PartnerQuestReviewService.requiresServerDice(store.admitted(gameId,com.ariaplume.es.game.engine.resource.ResourceKind.QUEST,number(payload,"questId"))) && !serverProtocol)throw new BusinessException(ErrorCode.CHECK_PROTOCOL_MISMATCH);
        if(serverProtocol && (!EngineAdmission.serverDice(state) || !review.handles(action) && !Set.of("WORK","DRAW_PARTNER_OFFER","QUEST_SOCIAL_CHECK","QUEST_FULL_SOCIAL_CHECK","MOVE_ONE_STEP").contains(action)
                || !com.ariaplume.es.game.engine.check.EngineServerDice.PROTOCOL.equals(payload.get("diceProtocol"))))throw new BusinessException(ErrorCode.CHECK_PROTOCOL_MISMATCH);
        if("SUBMIT_QUEST".equals(action) && (!payload.keySet().equals(Set.of("playerQuestId")) || !(payload.get("playerQuestId") instanceof Integer || payload.get("playerQuestId") instanceof Long) || number(payload,"playerQuestId")<=0))throw new BusinessException(ErrorCode.PARAM_INVALID,"提交任务仅接收正整数playerQuestId");
        if("STAFF_GAP_MOVE".equals(action)){if(!payload.keySet().equals(Set.of("targetCellId")))throw new BusinessException(ErrorCode.PARAM_INVALID,"跨缝仅接收targetCellId");com.ariaplume.es.game.engine.pending.PendingParameters.positive(payload,"targetCellId");}
        if("SHOP_BUY_ITEM".equals(action)){String key=payload.containsKey("reservedItemId")?"reservedItemId":"shelfSlotId";if(!payload.keySet().equals(Set.of(key)))throw new BusinessException(ErrorCode.PARAM_INVALID,"购买仅接收shelfSlotId或reservedItemId其中之一");com.ariaplume.es.game.engine.pending.PendingParameters.positive(payload,key);}
        if(Set.of("MOVE_ONE_STEP","USE_RAILWAY").contains(action) && (!(serverProtocol?Set.of("targetCellId","diceProtocol"):Set.of("targetCellId")).equals(payload.keySet()) || !(payload.get("targetCellId") instanceof Integer || payload.get("targetCellId") instanceof Long) || ((Number)payload.get("targetCellId")).longValue()<=0))throw new BusinessException(ErrorCode.PARAM_INVALID,"移动只接收正整数targetCellId及已声明投骰协议，不接收路径、骰点、属性或费用");
        if(EngineAdmission.activeDice(state) && Set.of("WORK","DRAW_PARTNER_OFFER","QUEST_SOCIAL_CHECK","QUEST_FULL_SOCIAL_CHECK").contains(action)) {
            Set<String> keys=switch(action){case "WORK"->Set.of("attributeType");case "DRAW_PARTNER_OFFER"->Set.of();default->EngineAdmission.deckLifecycle(state)?Set.of("questId","attributeType","playerQuestId"):Set.of("questId","attributeType");};
            keys=new HashSet<>(keys);if(serverProtocol)keys.add("diceProtocol");
            if(!keys.containsAll(payload.keySet()))throw new BusinessException(ErrorCode.PARAM_INVALID,"判定准备只接收业务选择，不接收中间骰点、历史结果或奖励");
        }
        boolean dismiss=EngineAdmission.DISMISS_PARTNER.equals(action);
        boolean waitingRoll=pending.countActiveByGameAndPlayer(gameId,playerId)>0;
        String moduleBlock=review.actionBlock(gameId,playerId,action,state);if(moduleBlock!=null)throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE,moduleBlock);
        if(!waitingRoll && review.foreignCheck(gameId,playerId))throw new BusinessException(ErrorCode.CHECK_ROLL_PENDING,"等待反派对抗另一方完成判定");
        boolean pendingSkill=waitingRoll && ("USE_CHARACTER_SKILL".equals(action) && com.ariaplume.es.game.engine.check.EngineServerDice.enabled(pending.selectActiveByGameAndPlayer(gameId,playerId)) || "USE_PARTNER_SKILL".equals(action) && partners.partnerAllowsCheck(gameId,playerId,payload));
        if(dismiss) {
            if(!payload.keySet().equals(Set.of("playerPartnerId")))
                throw new BusinessException(ErrorCode.PARAM_INVALID,"遣散仅接收正整数playerPartnerId");
            com.ariaplume.es.game.engine.pending.PendingParameters.positive(payload,"playerPartnerId");
            var block=roster.dismissalTiming(state,head,playerId,true,waitingRoll);
            if(block!=null)throw block.exception();
        } else {
            var block=PendingPolicy.action(state,head,playerId,action,waitingRoll,pendingSkill,
                    tokenUse || pendingSkill && (theft.specialSkill(gameId,playerId) || coordinated.owns(pending.selectActiveByGameAndPlayer(gameId,playerId))),questCapacity);
            if(block!=null)throw block.exception();
        }
        boolean paperTransfer=Set.of("USE_ITEM","PLAY_ITEM").contains(action) && payload.get("playerItemId") instanceof Number item && store.optional("SELECT id FROM player_item WHERE game_id=? AND player_id=? AND id=? AND item_id=1022 AND location='HAND'",gameId,playerId,item.longValue())!=null;
        if(EngineAdmission.deckLifecycle(state) && payload.containsKey("playerQuestId") && !"SUBMIT_QUEST".equals(action) && !"QUEST_041_ROLL_ATTRIBUTE".equals(action) && !paperTransfer){
            if(!Set.of("ABANDON_QUEST","SUBMIT_QUEST_ITEM","PAY_QUEST_RESOURCE","QUEST_SOCIAL_CHECK","QUEST_FULL_SOCIAL_CHECK").contains(action)
                    || ("ABANDON_QUEST".equals(action)?n(quests.held(gameId,playerId,number(payload,"playerQuestId")),"quest_id")!=number(payload,"questId"):number(payload,"playerQuestId")!=n(quests.active(gameId,playerId,number(payload,"questId")),"id")))throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE,"任务实例已变化，请刷新当前任务");
        }
        if("USE_CHARACTER_SKILL".equals(action))partners.validateSkillRequest(gameId,playerId,payload);
        var effectiveBefore=equipmentChanges.snapshot(gameId,playerId);
        long old=n(session,"state_version");
        if(pendingSkill)pendingVersions.increment(gameId,-1);
        else store.changed("UPDATE game_session SET state_version=state_version+1 WHERE id=? AND state_version=?",gameId,old);
        try(var scope=GameOperationEventScope.open(gameId,request.getRequestId(),action,"PLAYER",n(store.player(gameId,playerId),"user_id"))) {
            publicOperations.bindAction(gameId,playerId,action,payload);
            var presentationBefore=actionViews.before(gameId,playerId,action,payload);
            MovementResultVO moved=null;com.ariaplume.es.work.vo.WorkResultVO work=null;PendingCheckVO check=null;
            com.ariaplume.es.quest.vo.QuestSettlementVO questSettlement=null;
            PartnerDismissalResultVO dismissal=null;
            ResourceExchangeResultVO exchangeResult=null;
            PartnerRecruitPaymentVO recruitPayment=null;
            Map<String,Object> characterSkill=null;
            Map<String,Object> partnerSkill=null;
            switch(action) {
                case "MOVE_ONE_STEP" -> {
                    if(movement.requiresDirection(gameId,playerId))check=new PendingCheckVO(checks.createForest(gameId,playerId,number(payload,"targetCellId")));
                    else moved=movement.move(gameId,playerId,number(payload,"targetCellId"),false);
                }
                case "USE_RAILWAY" -> moved=movement.move(gameId,playerId,number(payload,"targetCellId"),true);
                case "STAFF_GAP_MOVE" -> moved=movement.staffJump(gameId,playerId,number(payload,"targetCellId"));
                case "WORK" -> {
                    check=new PendingCheckVO(checks.createWork(gameId,playerId,requiredText(payload,"attributeType")));
                }
                case "STEAL" -> check=new PendingCheckVO(theft.start(gameId,playerId,payload));
                case "ACCEPT_QUEST" -> quests.accept(gameId,playerId,number(payload,"questId"));
                case "SUBMIT_QUEST" -> questSettlement=quests.submitQuest(gameId,playerId,number(payload,"playerQuestId"));
                case "ABANDON_QUEST" -> quests.terminate(gameId,playerId,number(payload,"questId"),true,"PLAYER_ABANDONED");
                case "SUBMIT_QUEST_ITEM" -> questActions.submit(gameId,playerId,number(payload,"questId"),number(payload,"playerItemId"));
                case "PAY_QUEST_RESOURCE" -> questActions.pay(gameId,playerId,number(payload,"questId"));
                case "REFRESH_QUEST_OFFERS" -> questActions.refresh(gameId,playerId);
                case "QUEST_SOCIAL_CHECK","QUEST_FULL_SOCIAL_CHECK" -> check=new PendingCheckVO(checks.create(gameId,playerId,number(payload,"questId"),action,requiredText(payload,"attributeType")));
                case "DRAW_PARTNER_OFFER" -> {
                    check=new PendingCheckVO(checks.createRecruit(gameId,playerId));
                }
                case "RECRUIT_PARTNER","RECRUIT_PARTNER_FROM_OFFER","RESOLVE_TURN_START_EFFECT" -> {
                    var handled=rewards.resolve(gameId,playerId,rewardPayload(gameId,payload));
                    scope.rewardDisplay().resolved(playerId,head);
                    if(handled.receipt() instanceof PartnerRecruitPaymentVO payment)recruitPayment=payment;
                    if(handled.receipt() instanceof com.ariaplume.es.game.engine.partner.PartnerRecruitment.Acquisition acquisition){recruitPayment=acquisition.payment();check=acquisition.pendingCheck();}
                }
                case EngineAdmission.DISMISS_PARTNER -> dismissal=roster.dismiss(gameId,playerId,number(payload,"playerPartnerId"));
                case "SHOP_BUY_ITEM" -> {if(payload.containsKey("reservedItemId"))items.buyReserved(gameId,playerId,number(payload,"reservedItemId"));else items.buy(gameId,playerId,number(payload,"shelfSlotId"));}
                case "SHOP_SELL_ITEM" -> items.sell(gameId,playerId,number(payload,"playerItemId"));
                case "SHOP_REFRESH" -> items.refresh(gameId,playerId);
                case "RESOURCE_EXCHANGE" -> exchangeResult=exchange.execute(gameId,playerId,payload);
                case "PLAY_ITEM","EQUIP_ITEM","USE_ITEM","UNEQUIP_ITEM","DISCARD_ITEM" -> items.item(gameId,playerId,action,payload);
                case "USE_CHARACTER_SKILL" -> characterSkill=partners.skill(gameId,playerId,payload);
                case "USE_PARTNER_SKILL" -> {partnerSkill=partners.partnerSkill(gameId,playerId,payload);if(partnerSkill.get("pendingCheck") instanceof PendingCheckVO created){check=created;partnerSkill.remove("pendingCheck");partnerSkill.put("checkId",created.getCheckId());partnerSkill.put("state","CHECK_PENDING");}}
                case "END_TURN" -> phases.end(gameId);
                default -> {var result=review.execute(gameId,playerId,action,payload);if(result.get("pendingCheck") instanceof PendingCheckVO created)check=created;if(result.get("message") instanceof String message)scope.recordPlayerMessage(message);}
            }
            if(check==null && ("RESOLVE_TURN_START_EFFECT".equals(action) || review.handles(action))){var created=pending.selectActiveByGameAndPlayer(gameId,playerId);if(created!=null)check=new PendingCheckVO(created);}
            if(serverProtocol && !review.handles(action)){
                if(check==null)throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE,"本次行动不产生方向骰或主动判定");
                serverDice.begin(pending.selectByIdForUpdate(check.getCheckId()));
            }
            equipmentChanges.reconcile(gameId,playerId,effectiveBefore,false);
            events.flush(scope);
            rewards.refresh(gameId);
            if(!dismiss){phases.resume(gameId);events.flush(scope);}
            if(moved!=null){var latest=store.player(gameId,playerId);moved.refreshBalances((int)n(latest,"current_speed_points"),(int)n(latest,"coins"));}
            var updates=new LinkedHashMap<Long,com.ariaplume.es.quest.vo.QuestUpdateVO>();
            for(var u:scope.questUpdates())updates.put(u.getPlayerQuestId(),quests.snapshot(gameId,playerId,u.getPlayerQuestId()));
            // 接取和放弃也返回最终展示快照，不重放任何结算。
            if(payload.get("questId") instanceof Number id)for(var q:store.rows("SELECT id FROM player_quest WHERE game_id=? AND player_id=? AND quest_id=? ORDER BY id DESC LIMIT 1",gameId,playerId,id.longValue()))updates.put(n(q,"id"),quests.snapshot(gameId,playerId,n(q,"id")));
            if("SUBMIT_QUEST".equals(action))updates.put(number(payload,"playerQuestId"),quests.snapshot(gameId,playerId,number(payload,"playerQuestId")));
            var logs=new ArrayList<>(scope.logs());if(scope.playerMessage()==null)logs.add("STEAL".equals(action)?(theft.active(gameId).get("defender_player_id")!=null?"双方判定已准备，请被偷方先出点，尚未结算。":"服务端已出点，请确认，尚未结算。"):check==null?com.ariaplume.es.common.localization.ChineseTextMapper.actionText(action)+"已完成。":(serverProtocol || com.ariaplume.es.game.engine.check.EngineServerDice.PROTOCOL.equals(check.getDiceProtocol()))?"服务端已出点，请确认，尚未结算。":"判定已准备，请投骰并确认最终点数，尚未结算。");
            for(var draw:scope.deckDraws(playerId))if(draw.shortage())logs.add(draw.message());
            var projection=queries.viewWithActions(gameId,playerId);
            var response=new GameActionResponse(gameId,old,n(store.one("SELECT state_version FROM game_session WHERE id=?",gameId),"state_version"),action,check==null?action:"CHECK_ROLL_PENDING",moved,work,null,null,null,null,null,null,new ArrayList<>(updates.values()),List.of(),logs,projection.view(),projection.actions());
            actionViews.populate(response,gameId,playerId,action,payload,presentationBefore);
            if(characterSkill!=null)response.setCharacterSkill(characterSkill);
            if(partnerSkill!=null)response.setPartnerSkill(partnerSkill);
            var currentTheft=theft.active(gameId);if(currentTheft!=null || previousTheft!=null)response.setTheft(theft.view(currentTheft!=null?currentTheft:theft.row(gameId,n(previousTheft,"id"))));
            if(exchangeResult!=null){var latest=store.player(gameId,playerId);response.setResourceExchange(new ResourceExchangeResultVO(exchangeResult.direction(),exchangeResult.groups(),exchangeResult.coinsChange(),exchangeResult.prestigeChange(),exchangeResult.socialChange(),(int)n(latest,"coins"),(int)n(latest,"prestige"),(int)n(latest,"current_social_points")));}
            if(dismissal!=null)response.setPartnerDismissal(dismissal);
            if(recruitPayment!=null){EngineAdmission.partnerRecruitment(state);if(check!=null)response.setPartnerRecruitment(Map.of("state","CHECK_PENDING","rewardId",number(payload,"rewardId"),"cardId",number(payload,"cardId"),"payment",recruitPayment));else response.getPartnerRecruit().setPayment(recruitPayment);}
            if(questSettlement!=null) {
                var latest=store.player(gameId,playerId);
                response.setQuestSettlement(new com.ariaplume.es.quest.vo.QuestSettlementVO(questSettlement.playerQuestId(),questSettlement.questId(),questSettlement.coinsGranted(),questSettlement.prestigeGranted(),questSettlement.partnerBonusCoins(),(int)n(latest,"coins"),(int)n(latest,"prestige"),questSettlement.pendingItemRewardCount()));
            }
            if(EngineAdmission.deckLifecycle(state) || "SUBMIT_QUEST".equals(action))response.setDeckDraws(scope.deckDraws(playerId));
            response.setRewardSettlement(scope.rewardDisplay().view(store,gameId,playerId,scope.createdRewardIds(playerId)));
            response.setPendingCheck(check==null?(pendingSkill?rerolls.view(pending.selectActiveByGameAndPlayer(gameId,playerId)):null):rerolls.view(pending.selectById(check.getCheckId())));
            if(scope.playerMessage()!=null)response.setPlayerFacingMessage(scope.playerMessage());
            String message=response.getPlayerFacingMessage();
            store.insert("INSERT INTO game_action_log(game_id,state_version,player_id,action_type,message) VALUES(?,?,?,?,?)",gameId,response.getNewStateVersion(),playerId,action,message);
            var skillCheck=pendingSkill?pending.selectActiveByGameAndPlayer(gameId,playerId):null;
            if(com.ariaplume.es.game.engine.theft.EngineTheft.owns(skillCheck) && characterSkill!=null)theft.publish(gameId,skillCheck.getBusinessSourceId(),playerId,"SKILL_USED",Map.of("skill",Map.of("skill_effect_id",characterSkill.get("skillEffectId"),"skill_name",characterSkill.get("skillName"))));
            else if(!"STEAL".equals(action))publicOperations.capture(gameId,playerId,check==null?("USE_CHARACTER_SKILL".equals(action)?"SKILL_USED":"ACTION_RESOLVED"):"CHECK_PREPARED","PLAYER",check==null?(pendingSkill?pending.selectActiveByGameAndPlayer(gameId,playerId).getId():null):check.getCheckId(),response);
            response.getPlayerViewState().getEngineState().put("publicOperation",publicOperations.marker(gameId));
            dedup.complete(record,response);return response;
        }
    }
    private Map<String,Object> rewardPayload(long gameId,Map<String,Object> payload) {
        var copy=new LinkedHashMap<>(payload);var head=rewards.head(gameId);
        if(head==null)throw new BusinessException(ErrorCode.GAME_REWARD_NOT_HEAD);
        // 兼容原候选卡参数，但仍核对队首身份，不能从 partnerId 任意招募。
        if(!copy.containsKey("rewardId") && copy.get("offerId") instanceof Number offer && n(head,"source_id")==offer.longValue())copy.put("rewardId",n(head,"id"));
        if(!copy.containsKey("cardId") && copy.containsKey("partnerCardId"))copy.put("cardId",copy.get("partnerCardId"));
        return copy;
    }
    private String requiredText(Map<String,Object> payload,String key) {
        Object value=payload.get(key);if(!(value instanceof String text) || text.isBlank())throw new BusinessException(ErrorCode.PARAM_INVALID,"缺少参数："+key);return text.toUpperCase(Locale.ROOT);
    }
    @Transactional
    public PlayerViewResponse connection(long gameId,long playerId,boolean connected,com.ariaplume.es.game.dto.PlayerConnectionRequest request,String authorization) {
        var session=sessions.selectByIdForUpdate(gameId);if(session==null)throw new BusinessException(ErrorCode.GAME_NOT_FOUND);
        queries.own(gameId,playerId,authorization);
        if(!"RUNNING".equals(session.getStatus()))throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE,"对局已经结束，不能续约或恢复阶段");
        var receipt=connections.heartbeat(gameId,playerId,connected,request);
        var view=queries.view(gameId,playerId);view.getEngineState().put("connection",receipt);return view;
    }
}
