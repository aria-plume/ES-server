package com.ariaplume.es.quest.action;

import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.boss.vo.BossProgressResultVO;
import com.ariaplume.es.game.action.execution.GameActionExecutionContext;
import com.ariaplume.es.game.action.execution.GameActionHandler;
import com.ariaplume.es.game.action.execution.GameActionSupport;
import com.ariaplume.es.game.constant.GameConstants;
import com.ariaplume.es.game.dto.GameActionRequest;
import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.game.entity.GameSession;
import com.ariaplume.es.game.mapper.GamePlayerMapper;
import com.ariaplume.es.game.settlement.GameSettlementService;
import com.ariaplume.es.game.vo.GameActionResponse;
import com.ariaplume.es.game.vo.PlayerViewResponse;
import com.ariaplume.es.map.entity.MapCell;
import com.ariaplume.es.quest.constant.QuestTriggerTypes;
import com.ariaplume.es.quest.service.QuestActionService;
import com.ariaplume.es.quest.service.QuestCheckActionService;
import com.ariaplume.es.quest.service.QuestDuelActionService;
import com.ariaplume.es.quest.service.QuestExchangeActionService;
import com.ariaplume.es.quest.service.QuestPayResourceActionService;
import com.ariaplume.es.quest.service.QuestReleaseBossActionService;
import com.ariaplume.es.quest.service.QuestSubmitItemActionService;
import com.ariaplume.es.quest.service.QuestTriggerService;
import com.ariaplume.es.quest.service.QuestTerminationService;
import com.ariaplume.es.quest.service.PlayerQuestQueryService;
import com.ariaplume.es.quest.entity.PlayerQuestDetail;
import com.ariaplume.es.quest.mapper.PlayerQuestMapper;
import com.ariaplume.es.quest.service.result.QuestAcceptResult;
import com.ariaplume.es.quest.service.result.QuestCheckActionResult;
import com.ariaplume.es.quest.service.result.QuestDuelActionResult;
import com.ariaplume.es.quest.service.result.QuestExchangeActionResult;
import com.ariaplume.es.quest.service.result.QuestPayResourceActionResult;
import com.ariaplume.es.quest.service.result.QuestRefreshResult;
import com.ariaplume.es.quest.service.result.QuestReleaseBossActionResult;
import com.ariaplume.es.quest.service.result.QuestRewardContext;
import com.ariaplume.es.quest.service.result.QuestSubmitItemActionResult;
import com.ariaplume.es.quest.vo.QuestCheckResultVO;
import com.ariaplume.es.quest.vo.QuestTriggerResult;
import com.ariaplume.es.quest.vo.QuestUpdateVO;
import com.ariaplume.es.rule.check.entity.PendingGameCheck;
import com.ariaplume.es.rule.check.vo.PendingCheckVO;
import com.ariaplume.es.shop.vo.ItemUseResultVO;
import com.ariaplume.es.shop.mapper.ItemConfigMapper;
import com.ariaplume.es.shop.entity.ItemConfig;
import com.ariaplume.es.history.constant.GameEventTypes;
import com.ariaplume.es.history.service.StructuredGameEventService;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
public class QuestGameActionHandler implements GameActionHandler {

    private static final int QUEST_REFRESH_SOCIAL_COST = 1;

    private final GameActionSupport gameActionSupport;
    private final QuestActionService questActionService;
    private final QuestCheckActionService questCheckActionService;
    private final QuestDuelActionService questDuelActionService;
    private final QuestExchangeActionService questExchangeActionService;
    private final QuestPayResourceActionService questPayResourceActionService;
    private final QuestReleaseBossActionService questReleaseBossActionService;
    private final QuestSubmitItemActionService questSubmitItemActionService;
    private final QuestTriggerService questTriggerService;
    private final GameSettlementService gameSettlementService;
    private final GamePlayerMapper gamePlayerMapper;
    private final StructuredGameEventService structuredEventService;
    private final ItemConfigMapper itemConfigMapper;
    private final QuestTerminationService questTerminationService;
    private final PlayerQuestMapper playerQuestMapper;
    private final PlayerQuestQueryService playerQuestQueryService;

    public QuestGameActionHandler(GameActionSupport gameActionSupport,
                                  QuestActionService questActionService,
                                  QuestCheckActionService questCheckActionService,
                                  QuestDuelActionService questDuelActionService,
                                  QuestExchangeActionService questExchangeActionService,
                                  QuestPayResourceActionService questPayResourceActionService,
                                  QuestReleaseBossActionService questReleaseBossActionService,
                                  QuestSubmitItemActionService questSubmitItemActionService,
                                  QuestTriggerService questTriggerService,
                                  GameSettlementService gameSettlementService,
                                  GamePlayerMapper gamePlayerMapper,
                                  StructuredGameEventService structuredEventService,
                                  ItemConfigMapper itemConfigMapper,
                                  QuestTerminationService questTerminationService,
                                  PlayerQuestMapper playerQuestMapper,
                                  PlayerQuestQueryService playerQuestQueryService) {
        this.gameActionSupport = gameActionSupport;
        this.questActionService = questActionService;
        this.questCheckActionService = questCheckActionService;
        this.questDuelActionService = questDuelActionService;
        this.questExchangeActionService = questExchangeActionService;
        this.questPayResourceActionService = questPayResourceActionService;
        this.questReleaseBossActionService = questReleaseBossActionService;
        this.questSubmitItemActionService = questSubmitItemActionService;
        this.questTriggerService = questTriggerService;
        this.gameSettlementService = gameSettlementService;
        this.gamePlayerMapper = gamePlayerMapper;
        this.structuredEventService = structuredEventService;
        this.itemConfigMapper = itemConfigMapper;
        this.questTerminationService = questTerminationService;
        this.playerQuestMapper = playerQuestMapper;
        this.playerQuestQueryService = playerQuestQueryService;
    }

    @Override
    public Set<String> supportedActionTypes() {
        return Set.of(
                GameConstants.ACTION_TYPE_ACCEPT_QUEST,
                GameConstants.ACTION_TYPE_REFRESH_QUEST_OFFERS,
                GameConstants.ACTION_TYPE_QUEST_FULL_SOCIAL_CHECK,
                GameConstants.ACTION_TYPE_QUEST_SOCIAL_CHECK,
                GameConstants.ACTION_TYPE_SUBMIT_QUEST_ITEM,
                GameConstants.ACTION_TYPE_PAY_QUEST_RESOURCE,
                GameConstants.ACTION_TYPE_QUEST_EXCHANGE,
                GameConstants.ACTION_TYPE_QUEST_DUEL,
                GameConstants.ACTION_TYPE_QUEST_RELEASE_BOSS,
                GameConstants.ACTION_TYPE_ABANDON_QUEST
        );
    }

    @Override
    public GameActionResponse execute(Long gameId, GameActionRequest request, String authorizationHeader) {
        if (GameConstants.ACTION_TYPE_ACCEPT_QUEST.equals(request.getActionType())) {
            return acceptQuest(gameId, request, authorizationHeader);
        }
        if (GameConstants.ACTION_TYPE_REFRESH_QUEST_OFFERS.equals(request.getActionType())) {
            return refreshQuestOffers(gameId, request, authorizationHeader);
        }
        if (GameConstants.ACTION_TYPE_QUEST_FULL_SOCIAL_CHECK.equals(request.getActionType())) {
            return fullSocialCheck(gameId, request, authorizationHeader);
        }
        if (GameConstants.ACTION_TYPE_QUEST_SOCIAL_CHECK.equals(request.getActionType())) {
            return socialCheck(gameId, request, authorizationHeader);
        }
        if (GameConstants.ACTION_TYPE_SUBMIT_QUEST_ITEM.equals(request.getActionType())) {
            return submitQuestItem(gameId, request, authorizationHeader);
        }
        if (GameConstants.ACTION_TYPE_PAY_QUEST_RESOURCE.equals(request.getActionType())) {
            return payQuestResource(gameId, request, authorizationHeader);
        }
        if (GameConstants.ACTION_TYPE_QUEST_EXCHANGE.equals(request.getActionType())) {
            return exchangeQuest(gameId, request, authorizationHeader);
        }
        if (GameConstants.ACTION_TYPE_QUEST_DUEL.equals(request.getActionType())) {
            return duelQuest(gameId, request, authorizationHeader);
        }
        if (GameConstants.ACTION_TYPE_QUEST_RELEASE_BOSS.equals(request.getActionType())) {
            return releaseBossQuest(gameId, request, authorizationHeader);
        }
        if (GameConstants.ACTION_TYPE_ABANDON_QUEST.equals(request.getActionType())) {
            return abandonQuest(gameId, request, authorizationHeader);
        }
        throw new IllegalArgumentException("unsupported quest action type");
    }

    private GameActionResponse abandonQuest(Long gameId,
                                            GameActionRequest request,
                                            String authorizationHeader) {
        GameActionExecutionContext context = gameActionSupport.loadCurrentTurnContext(gameId, request, authorizationHeader);
        GamePlayer gamePlayer = context.getGamePlayer();
        Long playerQuestId = resolveRequiredLong(request.getPayload(), "playerQuestId");
        PlayerQuestDetail quest = playerQuestMapper.selectInProgressDetailById(playerQuestId);
        if (quest == null) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "任务不存在或已结束");
        }
        boolean owned = playerQuestMapper.selectAcceptedDetailsByGameAndPlayer(gameId, gamePlayer.getId()).stream()
                .anyMatch(candidate -> playerQuestId.equals(candidate.getPlayerQuestId()));
        if (!owned) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "不能放弃其他玩家的任务");
        }
        if (gamePlayer.getPrestige() == null || gamePlayer.getPrestige() < 1) {
            throw new BusinessException(ErrorCode.RESOURCE_NOT_ENOUGH, "放弃任务至少需要1点声望");
        }
        Long newStateVersion = gameActionSupport.incrementStateVersion(gameId, request.getStateVersion());
        questTerminationService.terminate(
                gameId, gamePlayer, quest, 1, 0, "ABANDONED",
                request.getRequestId(), newStateVersion, "PLAYER");
        String message = "玩家放弃任务「" + quest.getQuestName() + "」，失去1点声望。";
        gameActionSupport.insertActionLog(gameId, newStateVersion, gamePlayer.getId(),
                GameConstants.ACTION_TYPE_ABANDON_QUEST, message);
        return new GameActionResponse(
                gameId, request.getStateVersion(), newStateVersion,
                GameConstants.ACTION_TYPE_ABANDON_QUEST, GameConstants.RESULT_TYPE_ABANDON_QUEST,
                null, null, null, null, null, null, null, null, null,
                List.of(playerQuestQueryService.getQuestUpdateSnapshot(gameId, gamePlayer.getId(), playerQuestId)),
                Collections.emptyList(), List.of(message),
                gameActionSupport.buildPlayerView(gameId),
                gameActionSupport.buildAvailableActions(gameId, gamePlayer.getId(), context.getCurrentUserId()));
    }

    private Long resolveRequiredLong(Map<String, Object> payload, String key) {
        Object value = payload == null ? null : payload.get(key);
        if (value instanceof Number number) {
            return number.longValue();
        }
        if (value instanceof String text && !text.isBlank()) {
            try {
                return Long.parseLong(text);
            } catch (NumberFormatException ignored) {
                // 统一由参数错误返回处理。
            }
        }
        throw new BusinessException(ErrorCode.PARAM_INVALID, key + "必须是整数");
    }

    private GameActionResponse releaseBossQuest(Long gameId,
                                                GameActionRequest request,
                                                String authorizationHeader) {
        GameActionExecutionContext context = gameActionSupport.loadCurrentTurnContext(gameId, request, authorizationHeader);
        GameSession gameSession = context.getGameSession();
        GamePlayer gamePlayer = context.getGamePlayer();
        Long newStateVersion = gameActionSupport.incrementStateVersion(gameId, request.getStateVersion());

        QuestReleaseBossActionResult releaseResult = questReleaseBossActionService.releaseBoss(
                gameSession,
                gamePlayer,
                newStateVersion,
                request.getPayload()
        );
        QuestTriggerResult questTriggerResult = releaseResult.getQuestTriggerResult();
        String finishMessage = gameSettlementService.finishGameIfPrestigeReached(
                gameId,
                gamePlayer,
                questTriggerResult.getPrestigeAfter(),
                newStateVersion
        );

        String message = releaseResult.getMessage();
        gameActionSupport.insertActionLog(
                gameId,
                newStateVersion,
                gamePlayer.getId(),
                GameConstants.ACTION_TYPE_QUEST_RELEASE_BOSS,
                message
        );

        PlayerViewResponse playerViewState = gameActionSupport.buildPlayerView(gameId);
        List<String> logs = new ArrayList<>();
        logs.add(message);
        logs.addAll(releaseResult.getEffectLogs());
        logs.addAll(questTriggerResult.getLogs());
        if (finishMessage != null) {
            logs.add(finishMessage);
        }

        BossProgressResultVO bossProgress = new BossProgressResultVO(
                releaseResult.getBoss(),
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                releaseResult.getEffectLogs(),
                null
        );
        return new GameActionResponse(
                gameId,
                request.getStateVersion(),
                newStateVersion,
                GameConstants.ACTION_TYPE_QUEST_RELEASE_BOSS,
                GameConstants.RESULT_TYPE_QUEST_RELEASE_BOSS,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                bossProgress,
                questTriggerResult.getQuestUpdates(),
                Collections.emptyList(),
                logs,
                playerViewState,
                gameActionSupport.buildAvailableActions(gameId, gamePlayer.getId(), context.getCurrentUserId())
        );
    }

    private GameActionResponse duelQuest(Long gameId,
                                         GameActionRequest request,
                                         String authorizationHeader) {
        GameActionExecutionContext context = gameActionSupport.loadCurrentTurnContext(gameId, request, authorizationHeader);
        GamePlayer gamePlayer = context.getGamePlayer();
        Long newStateVersion = gameActionSupport.incrementStateVersion(gameId, request.getStateVersion());

        QuestDuelActionResult duelResult = questDuelActionService.duel(
                gameId,
                gamePlayer,
                newStateVersion,
                request.getPayload()
        );
        QuestTriggerResult questTriggerResult = duelResult.getQuestTriggerResult();
        String finishMessage = gameSettlementService.finishGameIfPrestigeReached(
                gameId,
                gamePlayer,
                questTriggerResult.getPrestigeAfter(),
                newStateVersion
        );

        String message = duelResult.getMessage();
        gameActionSupport.insertActionLog(
                gameId,
                newStateVersion,
                gamePlayer.getId(),
                GameConstants.ACTION_TYPE_QUEST_DUEL,
                message
        );

        PlayerViewResponse playerViewState = gameActionSupport.buildPlayerView(gameId);
        List<String> logs = new ArrayList<>();
        logs.add(message);
        logs.add("Duel attacker final value: " + duelResult.getAttackerCheckLog().getFinalValue());
        logs.add("Duel defender final value: " + duelResult.getDefenderCheckLog().getFinalValue());
        if (duelResult.isSuccess()) {
            logs.add("Duel prestige transferred: " + duelResult.getStolenPrestige());
        }
        logs.addAll(questTriggerResult.getLogs());
        if (finishMessage != null) {
            logs.add(finishMessage);
        }

        return new GameActionResponse(
                gameId,
                request.getStateVersion(),
                newStateVersion,
                GameConstants.ACTION_TYPE_QUEST_DUEL,
                duelResult.isSuccess()
                        ? GameConstants.RESULT_TYPE_QUEST_DUEL_SUCCESS
                        : GameConstants.RESULT_TYPE_QUEST_DUEL_FAIL,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                questTriggerResult.getQuestUpdates(),
                Collections.emptyList(),
                logs,
                playerViewState,
                gameActionSupport.buildAvailableActions(gameId, gamePlayer.getId(), context.getCurrentUserId())
        );
    }

    private GameActionResponse exchangeQuest(Long gameId,
                                             GameActionRequest request,
                                             String authorizationHeader) {
        GameActionExecutionContext context = gameActionSupport.loadCurrentTurnContext(gameId, request, authorizationHeader);
        GamePlayer gamePlayer = context.getGamePlayer();
        Long newStateVersion = gameActionSupport.incrementStateVersion(gameId, request.getStateVersion());

        QuestExchangeActionResult exchangeResult = questExchangeActionService.exchange(
                gameId,
                gamePlayer,
                newStateVersion,
                request.getPayload()
        );
        QuestTriggerResult questTriggerResult = exchangeResult.getQuestTriggerResult();
        String finishMessage = gameSettlementService.finishGameIfPrestigeReached(
                gameId,
                gamePlayer,
                questTriggerResult.getPrestigeAfter(),
                newStateVersion
        );

        String message = exchangeResult.getMessage();
        gameActionSupport.insertActionLog(
                gameId,
                newStateVersion,
                gamePlayer.getId(),
                GameConstants.ACTION_TYPE_QUEST_EXCHANGE,
                message
        );

        PlayerViewResponse playerViewState = gameActionSupport.buildPlayerView(gameId);
        List<String> logs = new ArrayList<>();
        logs.add(message);
        logs.addAll(questTriggerResult.getLogs());
        if (finishMessage != null) {
            logs.add(finishMessage);
        }

        return new GameActionResponse(
                gameId,
                request.getStateVersion(),
                newStateVersion,
                GameConstants.ACTION_TYPE_QUEST_EXCHANGE,
                GameConstants.RESULT_TYPE_QUEST_EXCHANGE,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                questTriggerResult.getQuestUpdates(),
                Collections.emptyList(),
                logs,
                playerViewState,
                gameActionSupport.buildAvailableActions(gameId, gamePlayer.getId(), context.getCurrentUserId())
        );
    }

    private GameActionResponse acceptQuest(Long gameId,
                                           GameActionRequest request,
                                           String authorizationHeader) {
        GameActionExecutionContext context = gameActionSupport.loadCurrentTurnContext(gameId, request, authorizationHeader);
        GamePlayer gamePlayer = context.getGamePlayer();
        MapCell currentCell = gameActionSupport.requireCurrentCell(gamePlayer);
        boolean consumeFullSocial = false;
        if (!questActionService.canAcceptQuestAtCell(gamePlayer, currentCell)) {
            questActionService.validateQuestBoardCell(currentCell);
        } else {
            consumeFullSocial = questActionService.shouldConsumeFullSocialWhenAcceptingAtCell(gamePlayer, currentCell);
        }

        Integer slotNo = resolveQuestOfferSlotNo(request.getPayload());
        Long newStateVersion = gameActionSupport.incrementStateVersion(gameId, request.getStateVersion());

        QuestAcceptResult acceptResult = questActionService.acceptQuest(gameId, gamePlayer, slotNo, consumeFullSocial);
        questActionService.markAcceptQuestAnywhereUsedIfNeeded(gamePlayer, currentCell);
        QuestUpdateVO questUpdate = acceptResult.getQuestUpdate();
        String message = acceptResult.getMessage();
        gameActionSupport.insertActionLog(
                gameId,
                newStateVersion,
                gamePlayer.getId(),
                GameConstants.ACTION_TYPE_ACCEPT_QUEST,
                message
        );

        PlayerViewResponse playerViewState = gameActionSupport.buildPlayerView(gameId);
        return new GameActionResponse(
                gameId,
                request.getStateVersion(),
                newStateVersion,
                GameConstants.ACTION_TYPE_ACCEPT_QUEST,
                GameConstants.RESULT_TYPE_ACCEPT_QUEST,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                Collections.singletonList(questUpdate),
                Collections.emptyList(),
                Collections.singletonList(message),
                playerViewState,
                gameActionSupport.buildAvailableActions(gameId, gamePlayer.getId(), context.getCurrentUserId())
        );
    }

    private GameActionResponse payQuestResource(Long gameId,
                                                GameActionRequest request,
                                                String authorizationHeader) {
        GameActionExecutionContext context = gameActionSupport.loadCurrentTurnContext(gameId, request, authorizationHeader);
        GamePlayer gamePlayer = context.getGamePlayer();
        Long newStateVersion = gameActionSupport.incrementStateVersion(gameId, request.getStateVersion());

        QuestPayResourceActionResult payResult = questPayResourceActionService.payResource(
                gameId,
                gamePlayer,
                newStateVersion,
                request.getPayload()
        );
        QuestTriggerResult questTriggerResult = payResult.getQuestTriggerResult();
        String finishMessage = gameSettlementService.finishGameIfPrestigeReached(
                gameId,
                gamePlayer,
                questTriggerResult.getPrestigeAfter(),
                newStateVersion
        );

        String message = payResult.getMessage();
        gameActionSupport.insertActionLog(
                gameId,
                newStateVersion,
                gamePlayer.getId(),
                GameConstants.ACTION_TYPE_PAY_QUEST_RESOURCE,
                message
        );

        PlayerViewResponse playerViewState = gameActionSupport.buildPlayerView(gameId);
        List<String> logs = new ArrayList<>();
        logs.add(message);
        logs.addAll(questTriggerResult.getLogs());
        if (finishMessage != null) {
            logs.add(finishMessage);
        }

        return new GameActionResponse(
                gameId,
                request.getStateVersion(),
                newStateVersion,
                GameConstants.ACTION_TYPE_PAY_QUEST_RESOURCE,
                GameConstants.RESULT_TYPE_PAY_QUEST_RESOURCE,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                questTriggerResult.getQuestUpdates(),
                Collections.emptyList(),
                logs,
                playerViewState,
                gameActionSupport.buildAvailableActions(gameId, gamePlayer.getId(), context.getCurrentUserId())
        );
    }

    private GameActionResponse submitQuestItem(Long gameId,
                                               GameActionRequest request,
                                               String authorizationHeader) {
        GameActionExecutionContext context = gameActionSupport.loadCurrentTurnContext(gameId, request, authorizationHeader);
        GamePlayer gamePlayer = context.getGamePlayer();
        Long newStateVersion = gameActionSupport.incrementStateVersion(gameId, request.getStateVersion());

        QuestSubmitItemActionResult submitResult = questSubmitItemActionService.submitItem(
                gameId,
                gamePlayer,
                newStateVersion,
                request.getPayload()
        );
        QuestTriggerResult questTriggerResult = submitResult.getQuestTriggerResult();
        ItemUseResultVO submittedItem = submitResult.getItemUse();
        ItemConfig submittedItemConfig = itemConfigMapper.selectById(submittedItem.getItemId());
        StructuredGameEventService.PublishResult eventResult = structuredEventService.publish(
                context.getGameSession(), gamePlayer,
                new StructuredGameEventService.EventDraft(
                        request.getRequestId(), request.getActionType(), GameEventTypes.QUEST_ITEM_SUBMITTED,
                        "PLAYER", 1, "QUEST", submitResult.getQuestId(), submitResult.getQuestCode(), null,
                        "ITEM_CATEGORY", submittedItem.getItemId(),
                        submittedItemConfig == null ? null : submittedItemConfig.getItemCategory(),
                        "SUCCESS", "ITEM_DISCARDED", -1, null, newStateVersion
                ));
        if (!eventResult.questResult().getQuestUpdates().isEmpty()) {
            questTriggerResult = eventResult.questResult();
        }
        String finishMessage = gameSettlementService.finishGameIfPrestigeReached(
                gameId,
                gamePlayer,
                questTriggerResult.getPrestigeAfter(),
                newStateVersion
        );

        String message = submitResult.getMessage();
        gameActionSupport.insertActionLog(
                gameId,
                newStateVersion,
                gamePlayer.getId(),
                GameConstants.ACTION_TYPE_SUBMIT_QUEST_ITEM,
                message
        );

        PlayerViewResponse playerViewState = gameActionSupport.buildPlayerView(gameId);
        ItemUseResultVO itemUse = submittedItem;
        List<String> logs = new ArrayList<>();
        logs.add(message);
        logs.addAll(questTriggerResult.getLogs());
        if (finishMessage != null) {
            logs.add(finishMessage);
        }

        return new GameActionResponse(
                gameId,
                request.getStateVersion(),
                newStateVersion,
                GameConstants.ACTION_TYPE_SUBMIT_QUEST_ITEM,
                GameConstants.RESULT_TYPE_SUBMIT_QUEST_ITEM,
                null,
                null,
                null,
                null,
                itemUse,
                null,
                null,
                null,
                questTriggerResult.getQuestUpdates(),
                Collections.emptyList(),
                logs,
                playerViewState,
                gameActionSupport.buildAvailableActions(gameId, gamePlayer.getId(), context.getCurrentUserId())
        );
    }

    private GameActionResponse refreshQuestOffers(Long gameId,
                                                  GameActionRequest request,
                                                  String authorizationHeader) {
        GameActionExecutionContext context = gameActionSupport.loadCurrentTurnContext(gameId, request, authorizationHeader);
        GamePlayer gamePlayer = context.getGamePlayer();
        MapCell currentCell = gameActionSupport.requireCurrentCell(gamePlayer);
        questActionService.validateQuestBoardCell(currentCell);

        Long newStateVersion = gameActionSupport.incrementStateVersion(gameId, request.getStateVersion());
        QuestRefreshResult refreshResult = questActionService.refreshQuestOffers(
                gameId,
                gamePlayer,
                QUEST_REFRESH_SOCIAL_COST
        );
        String message = refreshResult.getMessage();
        gameActionSupport.insertActionLog(
                gameId,
                newStateVersion,
                gamePlayer.getId(),
                GameConstants.ACTION_TYPE_REFRESH_QUEST_OFFERS,
                message
        );

        PlayerViewResponse playerViewState = gameActionSupport.buildPlayerView(gameId);
        return new GameActionResponse(
                gameId,
                request.getStateVersion(),
                newStateVersion,
                GameConstants.ACTION_TYPE_REFRESH_QUEST_OFFERS,
                GameConstants.RESULT_TYPE_REFRESH_QUEST_OFFERS,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                Collections.emptyList(),
                Collections.emptyList(),
                Collections.singletonList(message),
                playerViewState,
                gameActionSupport.buildAvailableActions(gameId, gamePlayer.getId(), context.getCurrentUserId())
        );
    }

    private GameActionResponse fullSocialCheck(Long gameId,
                                               GameActionRequest request,
                                               String authorizationHeader) {
        return questCheck(
                gameId,
                request,
                authorizationHeader,
                GameConstants.ACTION_TYPE_QUEST_FULL_SOCIAL_CHECK,
                QuestTriggerTypes.FULL_SOCIAL_CHECK,
                true
        );
    }

    private GameActionResponse socialCheck(Long gameId,
                                           GameActionRequest request,
                                           String authorizationHeader) {
        return questCheck(
                gameId,
                request,
                authorizationHeader,
                GameConstants.ACTION_TYPE_QUEST_SOCIAL_CHECK,
                QuestTriggerTypes.SOCIAL_CHECK,
                false
        );
    }

    private GameActionResponse questCheck(Long gameId,
                                          GameActionRequest request,
                                          String authorizationHeader,
                                          String actionType,
                                          String triggerType,
                                          boolean requireFullSocial) {
        GameActionExecutionContext context = gameActionSupport.loadCurrentTurnContext(gameId, request, authorizationHeader);
        GameSession gameSession = context.getGameSession();
        GamePlayer gamePlayer = context.getGamePlayer();
        Long newStateVersion = gameActionSupport.incrementStateVersion(gameId, request.getStateVersion());

        PendingGameCheck pendingCheck = requireFullSocial
                ? questCheckActionService.createFullSocialCheck(
                gameId,
                gameSession.getMapConfigId(),
                gamePlayer,
                newStateVersion,
                request.getPayload()
        )
                : questCheckActionService.createSocialCheck(
                gameId,
                gameSession.getMapConfigId(),
                gamePlayer,
                newStateVersion,
                request.getPayload()
        );

        String message = "Player " + gamePlayer.getId() + " created pending quest check " + pendingCheck.getId();
        gameActionSupport.insertActionLog(
                gameId,
                newStateVersion,
                gamePlayer.getId(),
                actionType,
                message
        );

        PlayerViewResponse playerViewState = gameActionSupport.buildPlayerView(gameId);
        GameActionResponse response = new GameActionResponse(
                gameId,
                request.getStateVersion(),
                newStateVersion,
                actionType,
                GameConstants.RESULT_TYPE_CHECK_ROLL_PENDING,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                List.of(playerQuestQueryService.getQuestUpdateSnapshot(gameId, gamePlayer.getId(), pendingCheck.getPlayerQuestId())),
                Collections.emptyList(),
                Collections.singletonList(message),
                playerViewState,
                gameActionSupport.buildAvailableActions(gameId, gamePlayer.getId(), context.getCurrentUserId())
        );
        response.setPendingCheck(new PendingCheckVO(pendingCheck));
        return response;
    }

    private Integer resolveQuestOfferSlotNo(Map<String, Object> payload) {
        if (payload == null || !payload.containsKey("slotNo")) {
            return 1;
        }

        Object rawSlotNo = payload.get("slotNo");
        if (rawSlotNo instanceof Number number) {
            return number.intValue();
        }
        if (rawSlotNo instanceof String text && !text.isBlank()) {
            try {
                return Integer.valueOf(text);
            } catch (NumberFormatException e) {
                throw new BusinessException(ErrorCode.PARAM_INVALID, "invalid action");
            }
        }
        throw new BusinessException(ErrorCode.PARAM_INVALID, "invalid action");
    }

    private String resolveOptionalString(Map<String, Object> payload, String key) {
        if (payload == null || !payload.containsKey(key)) {
            return null;
        }
        Object rawValue = payload.get(key);
        if (rawValue instanceof String text) {
            return text.isBlank() ? null : text.trim();
        }
        return rawValue == null ? null : String.valueOf(rawValue);
    }

    private boolean isQuestBoardCell(MapCell cell) {
        if (cell == null || cell.getInteractionTags() == null || cell.getInteractionTags().isBlank()) {
            return false;
        }
        String[] tags = cell.getInteractionTags().split(",");
        for (String tag : tags) {
            if ("QUEST_BOARD".equals(tag.trim())) {
                return true;
            }
        }
        return false;
    }
}
