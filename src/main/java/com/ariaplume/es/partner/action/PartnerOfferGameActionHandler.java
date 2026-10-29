package com.ariaplume.es.partner.action;

import com.ariaplume.es.game.action.execution.GameActionExecutionContext;
import com.ariaplume.es.game.action.execution.GameActionHandler;
import com.ariaplume.es.game.action.execution.GameActionSupport;
import com.ariaplume.es.game.constant.GameConstants;
import com.ariaplume.es.game.dto.GameActionRequest;
import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.game.entity.GameSession;
import com.ariaplume.es.game.mapper.GamePlayerMapper;
import com.ariaplume.es.history.service.StructuredGameEventService;
import com.ariaplume.es.item.action.ItemChangeEvents;
import com.ariaplume.es.game.settlement.GameSettlementService;
import com.ariaplume.es.game.vo.GameActionResponse;
import com.ariaplume.es.game.vo.PlayerViewResponse;
import com.ariaplume.es.map.entity.MapCell;
import com.ariaplume.es.partner.constant.PartnerConstants;
import com.ariaplume.es.partner.entity.PartnerConfig;
import com.ariaplume.es.partner.entity.PlayerPartner;
import com.ariaplume.es.partner.service.PartnerOfferService;
import com.ariaplume.es.partner.service.result.PartnerOfferDrawResult;
import com.ariaplume.es.partner.service.result.PartnerOfferRecruitResult;
import com.ariaplume.es.partner.vo.PartnerRecruitResultVO;
import com.ariaplume.es.partner.service.PartnerSkillRuleService;
import com.ariaplume.es.quest.constant.QuestTriggerTypes;
import com.ariaplume.es.quest.service.QuestActionService;
import com.ariaplume.es.quest.service.result.QuestAcceptResult;
import com.ariaplume.es.quest.service.QuestTriggerService;
import com.ariaplume.es.quest.vo.QuestTriggerResult;
import com.ariaplume.es.quest.vo.QuestUpdateVO;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
public class PartnerOfferGameActionHandler implements GameActionHandler {

    private static final String TAG_PARTNER_SUMMON = "PARTNER_SUMMON";

    private final GameActionSupport gameActionSupport;
    private final PartnerOfferService partnerOfferService;
    private final PartnerSkillRuleService partnerSkillRuleService;
    private final QuestActionService questActionService;
    private final QuestTriggerService questTriggerService;
    private final GameSettlementService gameSettlementService;
    private final PartnerChangeEvents partnerEvents;
    private final StructuredGameEventService events;
    private final GamePlayerMapper players;

    public PartnerOfferGameActionHandler(GameActionSupport gameActionSupport,
                                         PartnerOfferService partnerOfferService,
                                         PartnerSkillRuleService partnerSkillRuleService,
                                         QuestActionService questActionService,
                                         QuestTriggerService questTriggerService,
                                         GameSettlementService gameSettlementService,
                                         PartnerChangeEvents partnerEvents, StructuredGameEventService events,
                                         GamePlayerMapper players) {
        this.gameActionSupport = gameActionSupport;
        this.partnerOfferService = partnerOfferService;
        this.partnerSkillRuleService = partnerSkillRuleService;
        this.questActionService = questActionService;
        this.questTriggerService = questTriggerService;
        this.gameSettlementService = gameSettlementService;
        this.partnerEvents = partnerEvents;
        this.events = events;
        this.players = players;
    }

    @Override
    public Set<String> supportedActionTypes() {
        return Set.of(
                GameConstants.ACTION_TYPE_DRAW_PARTNER_OFFER,
                GameConstants.ACTION_TYPE_RECRUIT_PARTNER_FROM_OFFER
        );
    }

    @Override
    public GameActionResponse execute(Long gameId, GameActionRequest request, String authorizationHeader) {
        GameActionExecutionContext context = gameActionSupport.loadCurrentTurnContext(gameId, request, authorizationHeader);
        GameSession gameSession = context.getGameSession();
        GamePlayer gamePlayer = context.getGamePlayer();
        MapCell currentCell = gameActionSupport.requireCurrentCell(gamePlayer);
        gameActionSupport.requireInteractionTag(currentCell, TAG_PARTNER_SUMMON);

        if (GameConstants.ACTION_TYPE_RECRUIT_PARTNER_FROM_OFFER.equals(request.getActionType())) {
            return recruitFromOffer(gameId, request, context, gameSession, gamePlayer);
        }

        Long newStateVersion = gameActionSupport.incrementStateVersion(gameId, request.getStateVersion());

        PartnerOfferDrawResult drawResult = partnerOfferService.drawOffer(
                gameSession,
                gamePlayer,
                newStateVersion,
                request.getPayload()
        );
        var eventResult = partnerEvents.publish(gameSession, request, newStateVersion, drawResult.getChanges());
        var drawLogs = new ArrayList<String>();
        drawLogs.add(drawResult.getMessage());
        drawLogs.addAll(eventResult.getLogs());
        var latest = players.selectById(gamePlayer.getId());
        drawResult.getPartnerOffer().refreshSocial(latest.getCurrentSocialPoints());
        String drawFinish = gameSettlementService.finishGameIfPrestigeReached(gameId, latest, latest.getPrestige(), newStateVersion);
        if (drawFinish != null) drawLogs.add(drawFinish);
        gameActionSupport.insertActionLog(
                gameId,
                newStateVersion,
                gamePlayer.getId(),
                GameConstants.ACTION_TYPE_DRAW_PARTNER_OFFER,
                drawResult.getMessage()
        );

        PlayerViewResponse playerViewState = gameActionSupport.buildPlayerView(gameId);
        return new GameActionResponse(
                gameId,
                request.getStateVersion(),
                newStateVersion,
                GameConstants.ACTION_TYPE_DRAW_PARTNER_OFFER,
                GameConstants.RESULT_TYPE_DRAW_PARTNER_OFFER,
                null,
                null,
                null,
                null,
                null,
                null,
                drawResult.getPartnerOffer(),
                null,
                null,
                eventResult.getQuestUpdates(),
                Collections.emptyList(),
                drawLogs,
                playerViewState,
                gameActionSupport.buildAvailableActions(gameId, gamePlayer.getId(), context.getCurrentUserId())
        );
    }

    private GameActionResponse recruitFromOffer(Long gameId,
                                                GameActionRequest request,
                                                GameActionExecutionContext context,
                                                GameSession gameSession,
                                                GamePlayer gamePlayer) {
        Long offerId = gameActionSupport.resolveRequiredLong(request.getPayload(), "offerId");
        Long partnerCardId = gameActionSupport.resolveRequiredLong(request.getPayload(), "partnerCardId");
        Long dismissPlayerPartnerId = resolveOptionalLong(request.getPayload(), "dismissPlayerPartnerId");
        Long newStateVersion = gameActionSupport.incrementStateVersion(gameId, request.getStateVersion());

        PartnerOfferRecruitResult recruitResult = partnerOfferService.recruitFromOffer(
                gameSession,
                gamePlayer,
                offerId,
                partnerCardId,
                dismissPlayerPartnerId,
                newStateVersion,
                request.getPayload()
        );

        gamePlayer = players.selectById(gamePlayer.getId());
        QuestTriggerResult questTriggerResult = new QuestTriggerResult(
                gamePlayer.getCoins(), gamePlayer.getPrestige(), List.of(), List.of());
        // 支付道具先发生，再记录辞退/招募/候选返回；共享原操作序号。
        questTriggerResult = ItemChangeEvents.publish(events, gameSession, gamePlayer, request,
                recruitResult.getItemChanges(), 1, newStateVersion, questTriggerResult);
        questTriggerResult = ItemChangeEvents.merge(questTriggerResult,
                partnerEvents.publish(gameSession, request, newStateVersion, recruitResult.getChanges()));
        gamePlayer = players.selectById(gamePlayer.getId());
        String finishMessage = null;
        PlayerPartner playerPartner = recruitResult.getPlayerPartner();
        PartnerConfig partnerConfig = recruitResult.getPartnerConfig();
        QuestAcceptResult autoAcceptQuest = null;
        if (playerPartner != null) {
            int coinsBefore = gamePlayer.getCoins() == null ? 0 : gamePlayer.getCoins();
            int prestigeBefore = gamePlayer.getPrestige() == null ? 0 : gamePlayer.getPrestige();
            int socialPoints = gamePlayer.getCurrentSocialPoints() == null ? 0 : gamePlayer.getCurrentSocialPoints();
            questTriggerResult = ItemChangeEvents.merge(questTriggerResult, questTriggerService.triggerQuests(
                    gameId,
                    gamePlayer,
                    QuestTriggerTypes.RECRUIT_PARTNER,
                    coinsBefore,
                    prestigeBefore,
                    socialPoints,
                    newStateVersion
            ));
            finishMessage = gameSettlementService.finishGameIfPrestigeReached(
                    gameId,
                    gamePlayer,
                    questTriggerResult.getPrestigeAfter(),
                    newStateVersion
            );
            if (partnerSkillRuleService.shouldAutoAcceptQuestAfterRecruit(
                    gameId,
                    gamePlayer.getId(),
                    partnerConfig.getId()
            )) {
                autoAcceptQuest = questActionService.acceptFirstAvailableQuestIfPossible(gameId, gamePlayer, "PARTNER_AUTO_ACCEPT");
            }
        }

        gamePlayer = players.selectById(gamePlayer.getId());
        if (finishMessage == null) finishMessage = gameSettlementService.finishGameIfPrestigeReached(
                gameId, gamePlayer, gamePlayer.getPrestige(), newStateVersion);
        PartnerRecruitResultVO partnerRecruit = new PartnerRecruitResultVO(
                playerPartner == null ? null : playerPartner.getId(),
                partnerConfig.getId(),
                partnerConfig.getPartnerName(),
                playerPartner == null ? PartnerConstants.PARTNER_OFFER_STATUS_RETURNED : playerPartner.getStatus(),
                gamePlayer.getCoins(),
                gamePlayer.getPrestige(),
                gamePlayer.getCurrentSocialPoints(),
                recruitResult.getPaymentDescription(),
                playerPartner != null,
                recruitResult.getDismissedPlayerPartnerId(),
                recruitResult.getMessage()
        );

        gameActionSupport.insertActionLog(
                gameId,
                newStateVersion,
                gamePlayer.getId(),
                GameConstants.ACTION_TYPE_RECRUIT_PARTNER_FROM_OFFER,
                recruitResult.getMessage()
        );

        PlayerViewResponse playerViewState = gameActionSupport.buildPlayerView(gameId);
        List<String> logs = new ArrayList<>();
        logs.add(recruitResult.getMessage());
        if (questTriggerResult != null) {
            logs.addAll(questTriggerResult.getLogs());
        }
        if (autoAcceptQuest != null) {
            logs.add("partner effect: " + autoAcceptQuest.getMessage());
        }
        if (finishMessage != null) {
            logs.add(finishMessage);
        }
        List<QuestUpdateVO> questUpdates = new ArrayList<>();
        if (questTriggerResult != null) {
            questUpdates.addAll(questTriggerResult.getQuestUpdates());
        }
        if (autoAcceptQuest != null) {
            questUpdates.add(autoAcceptQuest.getQuestUpdate());
        }

        return new GameActionResponse(
                gameId,
                request.getStateVersion(),
                newStateVersion,
                GameConstants.ACTION_TYPE_RECRUIT_PARTNER_FROM_OFFER,
                GameConstants.RESULT_TYPE_RECRUIT_PARTNER_FROM_OFFER,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                partnerRecruit,
                null,
                questUpdates,
                Collections.emptyList(),
                logs,
                playerViewState,
                gameActionSupport.buildAvailableActions(gameId, gamePlayer.getId(), context.getCurrentUserId())
        );
    }

    private Long resolveOptionalLong(Map<String, Object> payload, String key) {
        if (payload == null || !payload.containsKey(key) || payload.get(key) == null) {
            return null;
        }
        Object rawValue = payload.get(key);
        if (rawValue instanceof Number number) {
            return number.longValue();
        }
        if (rawValue instanceof String text && !text.isBlank()) {
            try {
                return Long.valueOf(text);
            } catch (NumberFormatException e) {
                return null;
            }
        }
        return null;
    }
}
