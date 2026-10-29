package com.ariaplume.es.shop.action;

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
import com.ariaplume.es.quest.service.QuestTriggerService;
import com.ariaplume.es.quest.service.result.QuestRewardContext;
import com.ariaplume.es.quest.vo.QuestTriggerResult;
import com.ariaplume.es.shop.service.ShopService;
import com.ariaplume.es.shop.service.result.ShopBuyExecutionResult;
import com.ariaplume.es.shop.service.result.ShopSellExecutionResult;
import com.ariaplume.es.shop.vo.ShopBuyResultVO;
import com.ariaplume.es.shop.vo.ShopRefreshResultVO;
import com.ariaplume.es.history.constant.GameEventTypes;
import com.ariaplume.es.history.service.StructuredGameEventService;
import com.ariaplume.es.item.action.ItemChangeEvents;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;

@Service
public class ShopGameActionHandler implements GameActionHandler {

    private static final String SHOP_CELL_TAG = "SHOP";
    private static final String CRYSTAL_MARKET_CELL_TAG = "CRYSTAL_MARKET";
    private static final String ACTION_COMPLETED_MESSAGE = "action completed";

    private final GameActionSupport gameActionSupport;
    private final ShopService shopService;
    private final GameSettlementService gameSettlementService;
    private final QuestTriggerService questTriggerService;
    private final GamePlayerMapper gamePlayerMapper;
    private final StructuredGameEventService structuredEventService;

    public ShopGameActionHandler(GameActionSupport gameActionSupport,
                                 ShopService shopService,
                                 GameSettlementService gameSettlementService,
                                 QuestTriggerService questTriggerService,
                                 GamePlayerMapper gamePlayerMapper,
                                 StructuredGameEventService structuredEventService) {
        this.gameActionSupport = gameActionSupport;
        this.shopService = shopService;
        this.gameSettlementService = gameSettlementService;
        this.questTriggerService = questTriggerService;
        this.gamePlayerMapper = gamePlayerMapper;
        this.structuredEventService = structuredEventService;
    }

    @Override
    public Set<String> supportedActionTypes() {
        return Set.of(
                GameConstants.ACTION_TYPE_SHOP_BUY_ITEM,
                GameConstants.ACTION_TYPE_SHOP_BUY_RESERVED_ITEM,
                GameConstants.ACTION_TYPE_SHOP_SELL_ITEM,
                GameConstants.ACTION_TYPE_SHOP_REFRESH
        );
    }

    @Override
    public GameActionResponse execute(Long gameId, GameActionRequest request, String authorizationHeader) {
        if (GameConstants.ACTION_TYPE_SHOP_BUY_ITEM.equals(request.getActionType())) {
            return buyItem(gameId, request, authorizationHeader);
        }
        if (GameConstants.ACTION_TYPE_SHOP_BUY_RESERVED_ITEM.equals(request.getActionType())) {
            return buyReservedItem(gameId, request, authorizationHeader);
        }
        if (GameConstants.ACTION_TYPE_SHOP_SELL_ITEM.equals(request.getActionType())) {
            return sellItem(gameId, request, authorizationHeader);
        }
        if (GameConstants.ACTION_TYPE_SHOP_REFRESH.equals(request.getActionType())) {
            return refreshShop(gameId, request, authorizationHeader);
        }
        throw new IllegalArgumentException("unsupported shop action type");
    }

    private GameActionResponse buyItem(Long gameId,
                                       GameActionRequest request,
                                       String authorizationHeader) {
        GameActionExecutionContext context = gameActionSupport.loadCurrentTurnContext(gameId, request, authorizationHeader);
        GameSession gameSession = context.getGameSession();
        GamePlayer gamePlayer = context.getGamePlayer();
        MapCell currentCell = requireShopCell(gamePlayer);
        Long shelfSlotId = gameActionSupport.resolveRequiredLong(request.getPayload(), "shelfSlotId");
        Long newStateVersion = gameActionSupport.incrementStateVersion(gameId, request.getStateVersion());

        ShopBuyExecutionResult buyResult = shopService.buyItem(gameSession, gamePlayer, currentCell.getId(), shelfSlotId);
        ShopBuyResultVO shopBuy = buyResult.getShopBuy();
        gameActionSupport.insertActionLog(
                gameId,
                newStateVersion,
                gamePlayer.getId(),
                GameConstants.ACTION_TYPE_SHOP_BUY_ITEM,
                ACTION_COMPLETED_MESSAGE
        );

        List<String> logs = new ArrayList<>();
        logs.add(ACTION_COMPLETED_MESSAGE);
        logs.addAll(buyResult.getMessages());
        QuestTriggerResult questTriggerResult = triggerCrystalMarketSpendQuest(
                gameId,
                gamePlayer,
                currentCell,
                buyResult,
                newStateVersion
        );
        QuestTriggerResult eventQuestResult = publishBuyEvents(
                gameSession, gamePlayer, currentCell, request, buyResult, newStateVersion);
        questTriggerResult = mergeQuestResults(questTriggerResult, eventQuestResult);
        logs.addAll(questTriggerResult.getLogs());
        String finishMessage = questTriggerResult.getQuestUpdates().isEmpty()
                ? null
                : gameSettlementService.finishGameIfPrestigeReached(
                gameId,
                gamePlayerMapper.selectById(gamePlayer.getId()),
                questTriggerResult.getPrestigeAfter(),
                newStateVersion
        );
        if (finishMessage != null) {
            logs.add(finishMessage);
        }
        PlayerViewResponse playerViewState = gameActionSupport.buildPlayerView(gameId);
        return new GameActionResponse(
                gameId,
                request.getStateVersion(),
                newStateVersion,
                GameConstants.ACTION_TYPE_SHOP_BUY_ITEM,
                GameConstants.RESULT_TYPE_SHOP_BUY_ITEM,
                null,
                null,
                shopBuy,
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

    private GameActionResponse buyReservedItem(Long gameId,
                                               GameActionRequest request,
                                               String authorizationHeader) {
        GameActionExecutionContext context = gameActionSupport.loadCurrentTurnContext(gameId, request, authorizationHeader);
        GameSession gameSession = context.getGameSession();
        GamePlayer gamePlayer = context.getGamePlayer();
        MapCell currentCell = requireShopCell(gamePlayer);
        Long reservedItemId = gameActionSupport.resolveRequiredLong(request.getPayload(), "reservedItemId");
        Long newStateVersion = gameActionSupport.incrementStateVersion(gameId, request.getStateVersion());

        ShopBuyExecutionResult buyResult = shopService.buyReservedItem(gameSession, gamePlayer, reservedItemId);
        ShopBuyResultVO shopBuy = buyResult.getShopBuy();
        gameActionSupport.insertActionLog(
                gameId,
                newStateVersion,
                gamePlayer.getId(),
                GameConstants.ACTION_TYPE_SHOP_BUY_RESERVED_ITEM,
                ACTION_COMPLETED_MESSAGE
        );

        List<String> logs = new ArrayList<>();
        logs.add(ACTION_COMPLETED_MESSAGE);
        logs.addAll(buyResult.getMessages());
        QuestTriggerResult questTriggerResult = triggerCrystalMarketSpendQuest(
                gameId,
                gamePlayer,
                currentCell,
                buyResult,
                newStateVersion
        );
        QuestTriggerResult eventQuestResult = publishBuyEvents(
                gameSession, gamePlayer, currentCell, request, buyResult, newStateVersion);
        questTriggerResult = mergeQuestResults(questTriggerResult, eventQuestResult);
        logs.addAll(questTriggerResult.getLogs());
        String finishMessage = questTriggerResult.getQuestUpdates().isEmpty()
                ? null
                : gameSettlementService.finishGameIfPrestigeReached(
                gameId,
                gamePlayerMapper.selectById(gamePlayer.getId()),
                questTriggerResult.getPrestigeAfter(),
                newStateVersion
        );
        if (finishMessage != null) {
            logs.add(finishMessage);
        }
        PlayerViewResponse playerViewState = gameActionSupport.buildPlayerView(gameId);
        return new GameActionResponse(
                gameId,
                request.getStateVersion(),
                newStateVersion,
                GameConstants.ACTION_TYPE_SHOP_BUY_RESERVED_ITEM,
                GameConstants.RESULT_TYPE_SHOP_BUY_RESERVED_ITEM,
                null,
                null,
                shopBuy,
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

    private GameActionResponse sellItem(Long gameId,
                                        GameActionRequest request,
                                        String authorizationHeader) {
        GameActionExecutionContext context = gameActionSupport.loadCurrentTurnContext(gameId, request, authorizationHeader);
        GameSession gameSession = context.getGameSession();
        GamePlayer gamePlayer = context.getGamePlayer();
        requireShopCell(gamePlayer);
        Long playerItemId = gameActionSupport.resolveRequiredLong(request.getPayload(), "playerItemId");
        Long newStateVersion = gameActionSupport.incrementStateVersion(gameId, request.getStateVersion());

        ShopSellExecutionResult sellResult = shopService.sellItem(
                gameSession,
                gamePlayer,
                playerItemId,
                request.getPayload()
        );
        QuestTriggerResult eventQuestResult = publishSellEvents(gameSession, gamePlayer, request, sellResult, newStateVersion);
        String finishMessage = null;
        if (sellResult.getPrestigeAfter() != null || !eventQuestResult.getQuestUpdates().isEmpty()) {
            GamePlayer latestPlayer = gamePlayerMapper.selectById(gamePlayer.getId());
            finishMessage = gameSettlementService.finishGameIfPrestigeReached(
                    gameId,
                    latestPlayer == null ? gamePlayer : latestPlayer,
                    latestPlayer == null ? eventQuestResult.getPrestigeAfter() : safeInt(latestPlayer.getPrestige()),
                    newStateVersion
            );
        }

        gameActionSupport.insertActionLog(
                gameId,
                newStateVersion,
                gamePlayer.getId(),
                GameConstants.ACTION_TYPE_SHOP_SELL_ITEM,
                ACTION_COMPLETED_MESSAGE
        );

        List<String> logs = new ArrayList<>();
        logs.add(ACTION_COMPLETED_MESSAGE);
        logs.addAll(sellResult.getMessages());
        logs.addAll(eventQuestResult.getLogs());
        if (finishMessage != null) {
            logs.add(finishMessage);
        }

        PlayerViewResponse playerViewState = gameActionSupport.buildPlayerView(gameId);
        return new GameActionResponse(
                gameId,
                request.getStateVersion(),
                newStateVersion,
                GameConstants.ACTION_TYPE_SHOP_SELL_ITEM,
                GameConstants.RESULT_TYPE_SHOP_SELL_ITEM,
                null,
                null,
                null,
                null,
                null,
                sellResult.getItemSell(),
                null,
                null,
                eventQuestResult.getQuestUpdates(),
                Collections.emptyList(),
                logs,
                playerViewState,
                gameActionSupport.buildAvailableActions(gameId, gamePlayer.getId(), context.getCurrentUserId())
        );
    }

    private GameActionResponse refreshShop(Long gameId,
                                           GameActionRequest request,
                                           String authorizationHeader) {
        GameActionExecutionContext context = gameActionSupport.loadCurrentTurnContext(gameId, request, authorizationHeader);
        GameSession gameSession = context.getGameSession();
        GamePlayer gamePlayer = context.getGamePlayer();
        MapCell currentCell = requireShopCell(gamePlayer);
        Long newStateVersion = gameActionSupport.incrementStateVersion(gameId, request.getStateVersion());

        ShopRefreshResultVO shopRefresh = shopService.refreshShop(gamePlayer, currentCell.getId(), request.getPayload());
        QuestTriggerResult eventQuestResult = publishRefreshEvents(
                gameSession, gamePlayer, currentCell, request, shopRefresh, newStateVersion);
        String finishMessage = eventQuestResult.getQuestUpdates().isEmpty()
                ? null
                : gameSettlementService.finishGameIfPrestigeReached(
                gameId,
                gamePlayerMapper.selectById(gamePlayer.getId()),
                eventQuestResult.getPrestigeAfter(),
                newStateVersion
        );
        gameActionSupport.insertActionLog(
                gameId,
                newStateVersion,
                gamePlayer.getId(),
                GameConstants.ACTION_TYPE_SHOP_REFRESH,
                ACTION_COMPLETED_MESSAGE
        );

        PlayerViewResponse playerViewState = gameActionSupport.buildPlayerView(gameId);
        List<String> logs = new ArrayList<>();
        logs.add(ACTION_COMPLETED_MESSAGE);
        logs.addAll(shopRefresh.getMessages());
        logs.addAll(eventQuestResult.getLogs());
        if (finishMessage != null) {
            logs.add(finishMessage);
        }

        return new GameActionResponse(
                gameId,
                request.getStateVersion(),
                newStateVersion,
                GameConstants.ACTION_TYPE_SHOP_REFRESH,
                GameConstants.RESULT_TYPE_SHOP_REFRESH,
                null,
                null,
                null,
                shopRefresh,
                null,
                null,
                null,
                null,
                eventQuestResult.getQuestUpdates(),
                Collections.emptyList(),
                logs,
                playerViewState,
                gameActionSupport.buildAvailableActions(gameId, gamePlayer.getId(), context.getCurrentUserId())
        );
    }

    private QuestTriggerResult publishRefreshEvents(GameSession session,
                                                     GamePlayer player,
                                                     MapCell cell,
                                                     GameActionRequest request,
                                                     ShopRefreshResultVO result,
                                                     Long stateVersion) {
        int sequence = 1;
        QuestTriggerResult merged = emptyQuestResult(player);
        int socialCost = Math.max(0, safeInt(result.getSocialCost()));
        if (socialCost > 0) {
            merged = mergeQuestResults(merged, structuredEventService.publish(session, player,
                    new StructuredGameEventService.EventDraft(
                            request.getRequestId(), request.getActionType(), GameEventTypes.SOCIAL_SPENT,
                            "PLAYER", sequence++, "CELL", cell.getId(), cell.getInteractionTags(), cell.getCellName(),
                            "SHOP", cell.getId(), cell.getCellName(), "SUCCESS",
                            "SOCIAL", -socialCost, null, stateVersion)).questResult());
        }
        if (result.getRefreshCreditsConsumed() > 0) {
            merged = mergeQuestResults(merged, structuredEventService.publish(session, player,
                    new StructuredGameEventService.EventDraft(
                            request.getRequestId(), request.getActionType(), GameEventTypes.SHOP_REFRESH_CREDIT_SPENT,
                            "PLAYER", sequence++, "CELL", cell.getId(), cell.getInteractionTags(), cell.getCellName(),
                            "SHOP_REFRESH_CREDIT", player.getId(), "PLAYER_SHOP_REFRESH_CREDIT", "SUCCESS",
                            "SHOP_REFRESH_CREDIT", -result.getRefreshCreditsConsumed(), null, stateVersion)).questResult());
        }
        int refreshedCount = result.getItems() == null ? 0 : result.getItems().size();
        if (refreshedCount > 0) {
            merged = mergeQuestResults(merged, structuredEventService.publish(session, player,
                    new StructuredGameEventService.EventDraft(
                            request.getRequestId(), request.getActionType(), GameEventTypes.SHOP_REFRESHED,
                            "PLAYER", sequence++, "CELL", cell.getId(), cell.getInteractionTags(), cell.getCellName(),
                            "SHOP_SHELF", cell.getId(), cell.getCellName(), "SUCCESS",
                            "ITEM_SLOT", refreshedCount, null, stateVersion)).questResult());
        }
        return ItemChangeEvents.publish(structuredEventService, session, player, request,
                result.getItemChanges(), sequence, stateVersion, merged);
    }

    private MapCell requireShopCell(GamePlayer gamePlayer) {
        MapCell currentCell = gameActionSupport.requireCurrentCell(gamePlayer);
        gameActionSupport.requireInteractionTag(currentCell, SHOP_CELL_TAG);
        return currentCell;
    }

    private QuestTriggerResult triggerCrystalMarketSpendQuest(Long gameId,
                                                              GamePlayer gamePlayer,
                                                              MapCell currentCell,
                                                              ShopBuyExecutionResult buyResult,
                                                              Long stateVersion) {
        GamePlayer latestPlayer = gamePlayerMapper.selectById(gamePlayer.getId());
        GamePlayer questPlayer = latestPlayer == null ? gamePlayer : latestPlayer;
        if (!hasInteractionTag(currentCell, CRYSTAL_MARKET_CELL_TAG)) {
            return new QuestTriggerResult(
                    questPlayer.getCoins() == null ? 0 : questPlayer.getCoins(),
                    questPlayer.getPrestige() == null ? 0 : questPlayer.getPrestige(),
                    Collections.emptyList(),
                    Collections.emptyList()
            );
        }
        return questTriggerService.triggerQuests(
                gameId,
                questPlayer,
                QuestTriggerTypes.SHOP_SPEND_COINS,
                questPlayer.getCoins(),
                questPlayer.getPrestige(),
                questPlayer.getCurrentSocialPoints(),
                stateVersion,
                new QuestRewardContext(buyResult.getSpentCoins())
        );
    }

    private QuestTriggerResult publishBuyEvents(GameSession session,
                                                GamePlayer player,
                                                MapCell cell,
                                                GameActionRequest request,
                                                ShopBuyExecutionResult result,
                                                Long stateVersion) {
        int sequence = 1;
        int spentCoins = result.getSpentCoins() == null
                ? Math.max(0, safeInt(player.getCoins()) - safeInt(result.getShopBuy().getCoinsAfter()))
                : result.getSpentCoins();
        QuestTriggerResult eventQuestResult = emptyQuestResult(player);
        if (spentCoins > 0) {
            eventQuestResult = structuredEventService.publish(session, player,
                    new StructuredGameEventService.EventDraft(
                            request.getRequestId(), request.getActionType(), GameEventTypes.COINS_SPENT,
                            "PLAYER", sequence++, "CELL", cell.getId(), cell.getInteractionTags(), cell.getCellName(),
                            "SHOP_ITEM", result.getShopBuy().getBoughtItem().getItemId(),
                            result.getShopBuy().getBoughtItem().getItemName(), "SUCCESS",
                            "COINS", -spentCoins, null, stateVersion)).questResult();
        }
        GamePlayer latest = gamePlayerMapper.selectById(player.getId());
        int socialSpent = Math.max(0, safeInt(player.getCurrentSocialPoints())
                - safeInt(latest == null ? null : latest.getCurrentSocialPoints()));
        if (socialSpent > 0) {
            structuredEventService.publish(session, player,
                    new StructuredGameEventService.EventDraft(
                            request.getRequestId(), request.getActionType(), GameEventTypes.SOCIAL_SPENT,
                            "PLAYER", sequence++, "CELL", cell.getId(), cell.getInteractionTags(), cell.getCellName(),
                            "SHOP_ITEM", result.getShopBuy().getBoughtItem().getItemId(),
                            result.getShopBuy().getBoughtItem().getItemName(), "SUCCESS",
                            "SOCIAL", -socialSpent, null, stateVersion));
        }
        structuredEventService.publish(session, player,
                new StructuredGameEventService.EventDraft(
                        request.getRequestId(), request.getActionType(), GameEventTypes.ITEM_ACQUIRED,
                        "PLAYER", sequence, "CELL", cell.getId(), cell.getInteractionTags(), cell.getCellName(),
                        "SHOP_ITEM", result.getShopBuy().getBoughtItem().getItemId(),
                        result.getShopBuy().getBoughtItem().getItemName(), "SUCCESS",
                        "ITEM", 1, null, stateVersion));
        return eventQuestResult;
    }

    private QuestTriggerResult publishSellEvents(GameSession session,
                                   GamePlayer player,
                                   GameActionRequest request,
                                   ShopSellExecutionResult result,
                                   Long stateVersion) {
        int sequence = 1;
        QuestTriggerResult merged = emptyQuestResult(player);
        GamePlayer latest = gamePlayerMapper.selectById(player.getId());
        int socialSpent = Math.max(0, safeInt(player.getCurrentSocialPoints())
                - safeInt(latest == null ? null : latest.getCurrentSocialPoints()));
        if (socialSpent > 0) {
            merged = mergeQuestResults(merged, structuredEventService.publish(session, player, new StructuredGameEventService.EventDraft(
                    request.getRequestId(), request.getActionType(), GameEventTypes.SOCIAL_SPENT,
                    "PLAYER", sequence++, "PLAYER_ITEM", result.getItemSell().getPlayerItemId(), null,
                    result.getItemSell().getItemName(), "SHOP_ITEM", result.getItemSell().getItemId(),
                    result.getItemSell().getItemName(), "SUCCESS", "SOCIAL", -socialSpent, null, stateVersion)).questResult());
        }
        int gainedCoins = Math.max(0, safeInt(result.getItemSell().getCoinsAfter()) - safeInt(player.getCoins()));
        if (gainedCoins > 0) {
            merged = mergeQuestResults(merged, structuredEventService.publish(session, player, new StructuredGameEventService.EventDraft(
                    request.getRequestId(), request.getActionType(), GameEventTypes.COINS_GAINED,
                    "PLAYER", sequence++, "PLAYER_ITEM", result.getItemSell().getPlayerItemId(), null,
                    result.getItemSell().getItemName(), "SHOP_ITEM", result.getItemSell().getItemId(),
                    result.getItemSell().getItemName(), "SUCCESS", "COINS", gainedCoins, null, stateVersion)).questResult());
        }
        int prestigeDelta = result.getItemSell().getPrestigeAfter() == null
                ? 0 : result.getItemSell().getPrestigeAfter() - safeInt(player.getPrestige());
        if (prestigeDelta != 0) {
            merged = mergeQuestResults(merged, structuredEventService.publish(session, player, new StructuredGameEventService.EventDraft(
                    request.getRequestId(), request.getActionType(),
                    prestigeDelta > 0 ? GameEventTypes.PRESTIGE_GAINED : GameEventTypes.PRESTIGE_SPENT,
                    "PLAYER", sequence++, "PLAYER_ITEM", result.getItemSell().getPlayerItemId(), null,
                    result.getItemSell().getItemName(), "SHOP_ITEM", result.getItemSell().getItemId(),
                    result.getItemSell().getItemName(), "SUCCESS", "PRESTIGE", prestigeDelta, null, stateVersion)).questResult());
        }
        merged = mergeQuestResults(merged, structuredEventService.publish(session, player, new StructuredGameEventService.EventDraft(
                request.getRequestId(), request.getActionType(), GameEventTypes.ITEM_SOLD,
                "PLAYER", sequence++, "PLAYER_ITEM", result.getItemSell().getPlayerItemId(), null,
                result.getItemSell().getItemName(), "SHOP_ITEM", result.getItemSell().getItemId(),
                result.getItemSell().getItemName(), "SUCCESS", "ITEM", -1, null, stateVersion)).questResult());
        return ItemChangeEvents.publish(structuredEventService, session, player, request,
                result.getItemChanges(), sequence, stateVersion, merged);
    }

    private QuestTriggerResult mergeQuestResults(QuestTriggerResult first, QuestTriggerResult second) {
        List<com.ariaplume.es.quest.vo.QuestUpdateVO> updates = new ArrayList<>(first.getQuestUpdates());
        updates.addAll(second.getQuestUpdates());
        List<String> logs = new ArrayList<>(first.getLogs());
        logs.addAll(second.getLogs());
        return new QuestTriggerResult(
                second.getQuestUpdates().isEmpty() ? first.getCoinsAfter() : second.getCoinsAfter(),
                second.getQuestUpdates().isEmpty() ? first.getPrestigeAfter() : second.getPrestigeAfter(),
                updates, logs);
    }

    private QuestTriggerResult emptyQuestResult(GamePlayer player) {
        return new QuestTriggerResult(safeInt(player.getCoins()), safeInt(player.getPrestige()),
                Collections.emptyList(), Collections.emptyList());
    }

    private int safeInt(Integer value) {
        return value == null ? 0 : value;
    }

    private boolean hasInteractionTag(MapCell cell, String expectedTag) {
        if (cell == null || cell.getInteractionTags() == null || cell.getInteractionTags().isBlank()) {
            return false;
        }
        String[] tags = cell.getInteractionTags().split(",");
        for (String tag : tags) {
            if (expectedTag.equalsIgnoreCase(tag.trim())) {
                return true;
            }
        }
        return false;
    }
}
