package com.ariaplume.es.game.engine;

import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.game.dto.GameActionRequest;
import com.ariaplume.es.game.engine.action.*;
import com.ariaplume.es.game.engine.check.EngineChecks;
import com.ariaplume.es.game.engine.quest.EngineQuests;
import com.ariaplume.es.game.engine.reward.EngineRewards;
import com.ariaplume.es.game.engine.turn.EnginePhases;
import com.ariaplume.es.game.idempotency.GameRequestIdempotencyService;
import com.ariaplume.es.game.mapper.GameSessionMapper;
import com.ariaplume.es.game.vo.*;
import com.ariaplume.es.history.service.GameOperationEventScope;
import com.ariaplume.es.quest.event.QuestRewardItemEventService;
import com.ariaplume.es.rule.check.mapper.PendingGameCheckMapper;
import com.ariaplume.es.rule.check.vo.PendingCheckVO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.*;
import static com.ariaplume.es.game.engine.EngineStore.*;
import static com.ariaplume.es.game.engine.reward.EngineRewards.number;

@Service
public class EngineGameFacade {
    private final EngineStore store;
    private final EngineQueries queries;
    private final GameSessionMapper sessions;
    private final GameRequestIdempotencyService dedup;
    private final EngineAdmission admission;
    private final EngineMovementActions movement;
    private final EngineItemActions items;
    private final EngineQuestActions questActions;
    private final EnginePartnerActions partners;
    private final EngineQuests quests;
    private final EngineRewards rewards;
    private final EngineChecks checks;
    private final EnginePhases phases;
    private final PendingGameCheckMapper pending;
    private final QuestRewardItemEventService events;
    private final EngineActionViews actionViews;
    private final com.ariaplume.es.game.engine.connection.EngineConnections connections;
    private final com.ariaplume.es.game.engine.check.EngineRerolls rerolls;

    public EngineGameFacade(EngineStore store,EngineQueries queries,GameSessionMapper sessions,GameRequestIdempotencyService dedup,
                            EngineAdmission admission,EngineMovementActions movement,EngineItemActions items,EngineQuestActions questActions,
                            EnginePartnerActions partners,EngineQuests quests,EngineRewards rewards,EngineChecks checks,EnginePhases phases,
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
        if(EngineAdmission.activeDice(state) && Set.of("WORK","DRAW_PARTNER_OFFER","QUEST_SOCIAL_CHECK","QUEST_FULL_SOCIAL_CHECK").contains(action)) {
            Set<String> keys=switch(action){case "WORK"->Set.of("attributeType");case "DRAW_PARTNER_OFFER"->Set.of();default->Set.of("questId","attributeType");};
            if(!keys.containsAll(payload.keySet()))throw new BusinessException(ErrorCode.PARAM_INVALID,"判定准备只接收业务选择，不接收中间骰点、历史结果或奖励");
        }
        boolean resolve=Set.of("RESOLVE_TURN_START_EFFECT","RECRUIT_PARTNER","RECRUIT_PARTNER_FROM_OFFER").contains(action);
        if(head!=null) {
            if(n(head,"player_id")!=playerId)throw new BusinessException(ErrorCode.GAME_PHASE_BLOCKED,"等待其他玩家处理队首");
            if(!resolve && !EngineRewards.ORGANIZE_ACTIONS.contains(action))throw new BusinessException(ErrorCode.GAME_PHASE_BLOCKED,"请先执行队首待办或合法整理");
            if(!resolve && n(state,"current_player_id")!=playerId)throw new BusinessException(ErrorCode.GAME_PHASE_BLOCKED,"非自己的回合不能整理道具");
            if(Set.of("RECRUIT_PARTNER","RECRUIT_PARTNER_FROM_OFFER").contains(action) && !"PARTNER".equals(s(head,"kind")))throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE,"队首不是伙伴候选");
        } else if(n(state,"current_player_id")!=playerId || !"MIDDLE".equals(s(state,"phase")) || s(state,"paused_reason")!=null)throw new BusinessException(ErrorCode.GAME_PHASE_BLOCKED);
        if(pending.countActiveByGameAndPlayer(gameId,playerId)>0)throw new BusinessException(ErrorCode.CHECK_ROLL_PENDING);
        long old=n(session,"state_version");
        store.changed("UPDATE game_session SET state_version=state_version+1 WHERE id=? AND state_version=?",gameId,old);
        try(var scope=GameOperationEventScope.open(gameId,request.getRequestId(),action,"PLAYER",n(store.player(gameId,playerId),"user_id"))) {
            var presentationBefore=actionViews.before(gameId,playerId,action,payload);
            MovementResultVO moved=null;com.ariaplume.es.work.vo.WorkResultVO work=null;PendingCheckVO check=null;
            switch(action) {
                case "MOVE_ONE_STEP","USE_RAILWAY" -> moved=movement.move(gameId,playerId,number(payload,"targetCellId"),action.equals("USE_RAILWAY"));
                case "WORK" -> {
                    if(EngineAdmission.activeDice(state))check=new PendingCheckVO(checks.createWork(gameId,playerId,requiredText(payload,"attributeType")));
                    else work=movement.doWork(gameId,playerId,requiredText(payload,"attributeType"));
                }
                case "ACCEPT_QUEST" -> quests.accept(gameId,playerId,number(payload,"questId"));
                case "ABANDON_QUEST" -> quests.terminate(gameId,playerId,number(payload,"questId"),true,"PLAYER_ABANDONED");
                case "SUBMIT_QUEST_ITEM" -> questActions.submit(gameId,playerId,number(payload,"questId"),number(payload,"playerItemId"));
                case "PAY_QUEST_RESOURCE" -> questActions.pay(gameId,playerId,number(payload,"questId"));
                case "REFRESH_QUEST_OFFERS" -> questActions.refresh(gameId,playerId);
                case "QUEST_SOCIAL_CHECK","QUEST_FULL_SOCIAL_CHECK" -> check=new PendingCheckVO(checks.create(gameId,playerId,number(payload,"questId"),action,requiredText(payload,"attributeType")));
                case "DRAW_PARTNER_OFFER" -> {
                    if(EngineAdmission.activeDice(state))check=new PendingCheckVO(checks.createRecruit(gameId,playerId));
                    else partners.draw(gameId,playerId);
                }
                case "RECRUIT_PARTNER","RECRUIT_PARTNER_FROM_OFFER","RESOLVE_TURN_START_EFFECT" -> rewards.resolve(gameId,playerId,rewardPayload(gameId,payload));
                case "SHOP_BUY_ITEM" -> items.buy(gameId,playerId,number(payload,"shelfSlotId"));
                case "SHOP_SELL_ITEM" -> items.sell(gameId,playerId,number(payload,"playerItemId"));
                case "SHOP_REFRESH" -> items.refresh(gameId,playerId);
                case "PLAY_ITEM","EQUIP_ITEM","USE_ITEM","UNEQUIP_ITEM","DISCARD_ITEM" -> items.item(gameId,playerId,action,payload);
                case "USE_CHARACTER_SKILL" -> partners.skill(gameId,playerId);
                case "END_TURN" -> phases.end(gameId);
                default -> throw new BusinessException(ErrorCode.GAME_RESOURCE_NOT_ADMITTED);
            }
            events.flush(scope);phases.resume(gameId);events.flush(scope);
            var updates=new LinkedHashMap<Long,com.ariaplume.es.quest.vo.QuestUpdateVO>();
            for(var u:scope.questUpdates())updates.put(u.getPlayerQuestId(),u);
            // 接取和放弃也返回最终展示快照，不重放任何结算。
            if(payload.get("questId") instanceof Number id)for(var q:store.rows("SELECT id FROM player_quest WHERE game_id=? AND player_id=? AND quest_id=?",gameId,playerId,id.longValue()))updates.put(n(q,"id"),quests.snapshot(gameId,playerId,n(q,"id")));
            var logs=new ArrayList<>(scope.logs());logs.add(check==null?com.ariaplume.es.common.localization.ChineseTextMapper.actionText(action)+"已完成。":"判定已准备，请投骰并确认最终点数，尚未结算。");
            var response=new GameActionResponse(gameId,old,n(store.one("SELECT state_version FROM game_session WHERE id=?",gameId),"state_version"),action,check==null?action:"CHECK_ROLL_PENDING",moved,work,null,null,null,null,null,null,new ArrayList<>(updates.values()),List.of(),logs,queries.view(gameId,playerId),queries.actions(gameId,playerId));
            actionViews.populate(response,gameId,playerId,action,payload,presentationBefore);
            response.setPendingCheck(check==null?null:rerolls.view(pending.selectById(check.getCheckId())));
            String message=response.getPlayerFacingMessage();
            store.insert("INSERT INTO game_action_log(game_id,state_version,player_id,action_type,message) VALUES(?,?,?,?,?)",gameId,response.getNewStateVersion(),playerId,action,message);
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
