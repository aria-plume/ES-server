package com.ariaplume.es.exchange.action;

import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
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
import com.ariaplume.es.quest.constant.QuestRewardEffectIds;
import com.ariaplume.es.quest.constant.QuestTriggerTypes;
import com.ariaplume.es.quest.entity.PlayerQuest;
import com.ariaplume.es.quest.entity.QuestConfig;
import com.ariaplume.es.quest.mapper.PlayerQuestMapper;
import com.ariaplume.es.quest.mapper.QuestConfigMapper;
import com.ariaplume.es.quest.service.QuestTriggerService;
import com.ariaplume.es.quest.vo.QuestTriggerResult;
import com.ariaplume.es.quest.vo.QuestUpdateVO;
import com.ariaplume.es.history.constant.GameEventTypes;
import com.ariaplume.es.history.service.StructuredGameEventService;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@Service
public class ResourceExchangeGameActionHandler implements GameActionHandler {

    private static final String EXCHANGE_TAG = "EXCHANGE";
    private static final String PAYLOAD_DIRECTION = "direction";
    private static final String DIRECTION_COINS_TO_PRESTIGE = "COINS_TO_PRESTIGE";
    private static final String DIRECTION_PRESTIGE_TO_COINS = "PRESTIGE_TO_COINS";
    private static final String QUEST_FEIGNED_RETREAT = "OFFICIAL_QUEST_070";
    private static final String QUEST_STATUS_COMPLETED = "COMPLETED";
    private static final int SOCIAL_COST = 2;
    private static final int DEFAULT_COIN_TO_PRESTIGE_COST = 3;
    private static final int PRESTIGE_TO_COIN_COST = 1;
    private static final int PRESTIGE_GAIN = 1;
    private static final int COIN_GAIN = 3;

    private final GameActionSupport gameActionSupport;
    private final GamePlayerMapper gamePlayerMapper;
    private final QuestTriggerService questTriggerService;
    private final QuestConfigMapper questConfigMapper;
    private final PlayerQuestMapper playerQuestMapper;
    private final GameSettlementService gameSettlementService;
    private final StructuredGameEventService structuredEventService;

    public ResourceExchangeGameActionHandler(GameActionSupport gameActionSupport,
                                             GamePlayerMapper gamePlayerMapper,
                                             QuestTriggerService questTriggerService,
                                             QuestConfigMapper questConfigMapper,
                                             PlayerQuestMapper playerQuestMapper,
                                             GameSettlementService gameSettlementService,
                                             StructuredGameEventService structuredEventService) {
        this.gameActionSupport = gameActionSupport;
        this.gamePlayerMapper = gamePlayerMapper;
        this.questTriggerService = questTriggerService;
        this.questConfigMapper = questConfigMapper;
        this.playerQuestMapper = playerQuestMapper;
        this.gameSettlementService = gameSettlementService;
        this.structuredEventService = structuredEventService;
    }

    @Override
    public Set<String> supportedActionTypes() {
        return Set.of(GameConstants.ACTION_TYPE_RESOURCE_EXCHANGE);
    }

    @Override
    public GameActionResponse execute(Long gameId, GameActionRequest request, String authorizationHeader) {
        GameActionExecutionContext context = gameActionSupport.loadCurrentTurnContext(gameId, request, authorizationHeader);
        GamePlayer gamePlayer = context.getGamePlayer();
        Long newStateVersion = gameActionSupport.incrementStateVersion(gameId, request.getStateVersion());

        MapCell currentCell = gameActionSupport.requireCurrentCell(gamePlayer);
        gameActionSupport.requireInteractionTag(currentCell, EXCHANGE_TAG);

        int coins = safeInt(gamePlayer.getCoins());
        int prestige = safeInt(gamePlayer.getPrestige());
        int social = safeInt(gamePlayer.getCurrentSocialPoints());
        if (social < SOCIAL_COST) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "not enough social points");
        }

        List<String> logs = new ArrayList<>();
        QuestTriggerResult preExchangeQuestResult = questTriggerService.triggerQuests(
                gameId,
                gamePlayer,
                QuestTriggerTypes.TREASURE_STATE_CHECK,
                coins,
                prestige,
                social,
                newStateVersion
        );
        coins = preExchangeQuestResult.getCoinsAfter();
        prestige = preExchangeQuestResult.getPrestigeAfter();
        List<QuestUpdateVO> questUpdates = new ArrayList<>(preExchangeQuestResult.getQuestUpdates());
        logs.addAll(preExchangeQuestResult.getLogs());

        GameSession latestSession = gameActionSupport.getExistingGameSession(gameId);
        if (GameConstants.GAME_STATUS_FINISHED.equals(latestSession.getStatus())) {
            return buildResponse(gameId, request, newStateVersion, context, questUpdates, logs);
        }

        String direction = resolveDirection(request.getPayload());
        int coinsBeforeExchange = coins;
        int prestigeBeforeExchange = prestige;
        int socialBeforeExchange = social;
        if (DIRECTION_COINS_TO_PRESTIGE.equals(direction)) {
            int coinCost = resolveCoinToPrestigeCost(gameId, gamePlayer.getId());
            if (coins < coinCost) {
                throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "not enough coins");
            }
            coins -= coinCost;
            prestige += PRESTIGE_GAIN;
            social -= SOCIAL_COST;
            logs.add("resource exchange: spent " + coinCost + " coins and "
                    + SOCIAL_COST + " social for +" + PRESTIGE_GAIN + " prestige");
        } else {
            if (prestige < PRESTIGE_TO_COIN_COST) {
                throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "not enough prestige");
            }
            prestige -= PRESTIGE_TO_COIN_COST;
            coins += COIN_GAIN;
            social -= SOCIAL_COST;
            logs.add("resource exchange: spent " + PRESTIGE_TO_COIN_COST + " prestige and "
                    + SOCIAL_COST + " social for +" + COIN_GAIN + " coins");
        }

        gamePlayerMapper.updateCoinsPrestigeAndSocialPoints(gamePlayer.getId(), coins, prestige, social);
        publishExchangeEvents(
                context.getGameSession(), gamePlayer, currentCell, request, newStateVersion,
                coinsBeforeExchange, prestigeBeforeExchange, socialBeforeExchange, coins, prestige, social);
        gameActionSupport.insertActionLog(
                gameId,
                newStateVersion,
                gamePlayer.getId(),
                GameConstants.ACTION_TYPE_RESOURCE_EXCHANGE,
                "resource exchange completed"
        );

        QuestTriggerResult postExchangeQuestResult = questTriggerService.triggerQuests(
                gameId,
                gamePlayer,
                QuestTriggerTypes.TREASURE_STATE_CHECK,
                coins,
                prestige,
                social,
                newStateVersion
        );
        logs.addAll(postExchangeQuestResult.getLogs());
        questUpdates.addAll(postExchangeQuestResult.getQuestUpdates());
        prestige = postExchangeQuestResult.getPrestigeAfter();
        String finishMessage = gameSettlementService.finishGameIfPrestigeReached(
                gameId,
                gamePlayer,
                prestige,
                newStateVersion
        );
        if (finishMessage != null) {
            logs.add(finishMessage);
        }

        return buildResponse(gameId, request, newStateVersion, context, questUpdates, logs);
    }

    private GameActionResponse buildResponse(Long gameId,
                                             GameActionRequest request,
                                             Long newStateVersion,
                                             GameActionExecutionContext context,
                                             List<QuestUpdateVO> questUpdates,
                                             List<String> logs) {
        PlayerViewResponse playerViewState = gameActionSupport.buildPlayerView(gameId);
        return new GameActionResponse(
                gameId,
                request.getStateVersion(),
                newStateVersion,
                GameConstants.ACTION_TYPE_RESOURCE_EXCHANGE,
                GameConstants.RESULT_TYPE_RESOURCE_EXCHANGE,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                questUpdates,
                Collections.emptyList(),
                logs,
                playerViewState,
                gameActionSupport.buildAvailableActions(gameId, context.getGamePlayer().getId(), context.getCurrentUserId())
        );
    }

    private int resolveCoinToPrestigeCost(Long gameId, Long playerId) {
        QuestConfig questConfig = questConfigMapper.selectByQuestCode(QUEST_FEIGNED_RETREAT);
        if (questConfig == null
                || !QuestRewardEffectIds.QUEST_EXCHANGE_PRESTIGE_COIN_COST_MINUS_1.equals(
                questConfig.getRewardSpecialEffectId())) {
            return DEFAULT_COIN_TO_PRESTIGE_COST;
        }
        PlayerQuest playerQuest = playerQuestMapper.selectByGamePlayerAndQuest(gameId, playerId, questConfig.getId());
        if (playerQuest == null || !QUEST_STATUS_COMPLETED.equals(playerQuest.getStatus())) {
            return DEFAULT_COIN_TO_PRESTIGE_COST;
        }
        return DEFAULT_COIN_TO_PRESTIGE_COST - 1;
    }

    private String resolveDirection(Map<String, Object> payload) {
        if (payload == null || !payload.containsKey(PAYLOAD_DIRECTION)) {
            return DIRECTION_COINS_TO_PRESTIGE;
        }
        Object rawDirection = payload.get(PAYLOAD_DIRECTION);
        if (rawDirection == null) {
            return DIRECTION_COINS_TO_PRESTIGE;
        }
        String direction = rawDirection.toString().trim().toUpperCase(Locale.ROOT);
        if (direction.isBlank() || DIRECTION_COINS_TO_PRESTIGE.equals(direction)) {
            return DIRECTION_COINS_TO_PRESTIGE;
        }
        if (DIRECTION_PRESTIGE_TO_COINS.equals(direction)) {
            return DIRECTION_PRESTIGE_TO_COINS;
        }
        throw new BusinessException(ErrorCode.PARAM_INVALID, "invalid exchange direction");
    }

    private int safeInt(Integer value) {
        return value == null ? 0 : value;
    }

    private void publishExchangeEvents(GameSession session,
                                       GamePlayer player,
                                       MapCell cell,
                                       GameActionRequest request,
                                       Long stateVersion,
                                       int coinsBefore,
                                       int prestigeBefore,
                                       int socialBefore,
                                       int coinsAfter,
                                       int prestigeAfter,
                                       int socialAfter) {
        int sequence = 1;
        sequence = publishResourceDelta(session, player, cell, request, stateVersion, sequence,
                "COINS", coinsAfter - coinsBefore,
                coinsAfter < coinsBefore ? GameEventTypes.COINS_SPENT : GameEventTypes.COINS_GAINED);
        sequence = publishResourceDelta(session, player, cell, request, stateVersion, sequence,
                "PRESTIGE", prestigeAfter - prestigeBefore,
                prestigeAfter < prestigeBefore ? GameEventTypes.PRESTIGE_SPENT : GameEventTypes.PRESTIGE_GAINED);
        publishResourceDelta(session, player, cell, request, stateVersion, sequence,
                "SOCIAL", socialAfter - socialBefore, GameEventTypes.SOCIAL_SPENT);
    }

    private int publishResourceDelta(GameSession session,
                                     GamePlayer player,
                                     MapCell cell,
                                     GameActionRequest request,
                                     Long stateVersion,
                                     int sequence,
                                     String resource,
                                     int delta,
                                     String eventType) {
        if (delta == 0) {
            return sequence;
        }
        structuredEventService.publish(session, player, new StructuredGameEventService.EventDraft(
                request.getRequestId(), request.getActionType(), eventType, "PLAYER", sequence,
                "CELL", cell.getId(), cell.getInteractionTags(), cell.getCellName(),
                "RESOURCE", null, resource, "SUCCESS", resource, delta, null, stateVersion));
        return sequence + 1;
    }
}
