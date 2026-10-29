package com.ariaplume.es.item.action;

import com.ariaplume.es.game.action.execution.GameActionExecutionContext;
import com.ariaplume.es.game.action.execution.GameActionHandler;
import com.ariaplume.es.game.action.execution.GameActionSupport;
import com.ariaplume.es.game.constant.GameConstants;
import com.ariaplume.es.game.dto.GameActionRequest;
import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.game.entity.GameSession;
import com.ariaplume.es.game.mapper.GamePlayerMapper;
import com.ariaplume.es.game.settlement.GameSettlementService;
import com.ariaplume.es.game.vo.ActionAnimationVO;
import com.ariaplume.es.game.vo.GameActionResponse;
import com.ariaplume.es.game.vo.MovementResultVO;
import com.ariaplume.es.game.vo.PlayerViewResponse;
import com.ariaplume.es.item.service.PlayerItemActionService;
import com.ariaplume.es.item.service.PlayerItemUseService;
import com.ariaplume.es.item.service.result.PlayerItemActionResult;
import com.ariaplume.es.item.service.result.PlayerItemUseExecutionResult;
import com.ariaplume.es.item.constant.ItemConstants;
import com.ariaplume.es.history.constant.GameEventTypes;
import com.ariaplume.es.history.service.StructuredGameEventService;
import com.ariaplume.es.map.entity.MapCell;
import com.ariaplume.es.map.mapper.MapCellMapper;
import com.ariaplume.es.quest.service.QuestTriggerService;
import com.ariaplume.es.quest.vo.QuestTriggerResult;
import com.ariaplume.es.shop.vo.ItemUseResultVO;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
public class ItemGameActionHandler implements GameActionHandler {

    private static final String ACTION_COMPLETED_MESSAGE = "action completed";

    private final GameActionSupport gameActionSupport;
    private final PlayerItemUseService playerItemUseService;
    private final PlayerItemActionService playerItemActionService;
    private final QuestTriggerService questTriggerService;
    private final GameSettlementService gameSettlementService;
    private final MapCellMapper mapCellMapper;
    private final GamePlayerMapper gamePlayerMapper;
    private final StructuredGameEventService structuredEventService;

    public ItemGameActionHandler(GameActionSupport gameActionSupport,
                                 PlayerItemUseService playerItemUseService,
                                 PlayerItemActionService playerItemActionService,
                                 QuestTriggerService questTriggerService,
                                 GameSettlementService gameSettlementService,
                                 MapCellMapper mapCellMapper,
                                 GamePlayerMapper gamePlayerMapper,
                                 StructuredGameEventService structuredEventService) {
        this.gameActionSupport = gameActionSupport;
        this.playerItemUseService = playerItemUseService;
        this.playerItemActionService = playerItemActionService;
        this.questTriggerService = questTriggerService;
        this.gameSettlementService = gameSettlementService;
        this.mapCellMapper = mapCellMapper;
        this.gamePlayerMapper = gamePlayerMapper;
        this.structuredEventService = structuredEventService;
    }

    @Override
    public Set<String> supportedActionTypes() {
        return Set.of(
                GameConstants.ACTION_TYPE_PLAY_ITEM,
                GameConstants.ACTION_TYPE_EQUIP_ITEM,
                GameConstants.ACTION_TYPE_USE_ITEM,
                GameConstants.ACTION_TYPE_UNEQUIP_ITEM,
                GameConstants.ACTION_TYPE_DISCARD_ITEM
        );
    }

    @Override
    public GameActionResponse execute(Long gameId, GameActionRequest request, String authorizationHeader) {
        if (GameConstants.ACTION_TYPE_PLAY_ITEM.equals(request.getActionType())) {
            return playItem(gameId, request, authorizationHeader);
        }
        if (GameConstants.ACTION_TYPE_EQUIP_ITEM.equals(request.getActionType())) {
            return equipItem(gameId, request, authorizationHeader);
        }
        if (GameConstants.ACTION_TYPE_USE_ITEM.equals(request.getActionType())) {
            return useItem(gameId, request, authorizationHeader);
        }
        if (GameConstants.ACTION_TYPE_UNEQUIP_ITEM.equals(request.getActionType())) {
            return unequipItem(gameId, request, authorizationHeader);
        }
        if (GameConstants.ACTION_TYPE_DISCARD_ITEM.equals(request.getActionType())) {
            return discardItem(gameId, request, authorizationHeader);
        }
        throw new IllegalArgumentException("unsupported item action type");
    }

    private GameActionResponse playItem(Long gameId,
                                        GameActionRequest request,
                                        String authorizationHeader) {
        return playUseOrEquipItem(
                gameId,
                request,
                authorizationHeader,
                GameConstants.ACTION_TYPE_PLAY_ITEM,
                GameConstants.RESULT_TYPE_PLAY_ITEM,
                ItemPlayMode.AUTO
        );
    }

    private GameActionResponse equipItem(Long gameId,
                                         GameActionRequest request,
                                         String authorizationHeader) {
        return playUseOrEquipItem(
                gameId,
                request,
                authorizationHeader,
                GameConstants.ACTION_TYPE_EQUIP_ITEM,
                GameConstants.RESULT_TYPE_EQUIP_ITEM,
                ItemPlayMode.EQUIP_ONLY
        );
    }

    private GameActionResponse useItem(Long gameId,
                                       GameActionRequest request,
                                       String authorizationHeader) {
        return playUseOrEquipItem(
                gameId,
                request,
                authorizationHeader,
                GameConstants.ACTION_TYPE_USE_ITEM,
                GameConstants.RESULT_TYPE_USE_ITEM,
                ItemPlayMode.USE_ONLY
        );
    }

    private GameActionResponse playUseOrEquipItem(Long gameId,
                                                  GameActionRequest request,
                                                  String authorizationHeader,
                                                  String actionType,
                                                  String resultType,
                                                  ItemPlayMode playMode) {
        GameActionExecutionContext context = gameActionSupport.loadCurrentTurnContext(gameId, request, authorizationHeader);
        GameSession gameSession = context.getGameSession();
        GamePlayer gamePlayer = context.getGamePlayer();
        PlayerResourceSnapshot before = snapshot(gamePlayer);
        Long playerItemId = gameActionSupport.resolveRequiredLong(request.getPayload(), "playerItemId");
        Long newStateVersion = gameActionSupport.incrementStateVersion(gameId, request.getStateVersion());

        PlayerItemUseExecutionResult useResult = executeItemByPlayMode(
                playMode,
                gameSession,
                gamePlayer,
                playerItemId,
                request.getPayload()
        );
        ItemUseResultVO itemUse = useResult.getItemUse();
        GamePlayer afterItemAction = gamePlayerMapper.selectById(gamePlayer.getId());
        if (afterItemAction == null) {
            afterItemAction = gamePlayer;
        }
        QuestTriggerResult eventQuestResult = publishItemEvents(
                gameSession, gamePlayer, before, snapshot(afterItemAction), request, itemUse,
                useResult.getFromCellId(), useResult.getToCellId(), newStateVersion, useResult.getItemChanges());
        MovementResultVO movement = null;
        List<ActionAnimationVO> animations = new ArrayList<>();
        QuestTriggerResult questTriggerResult = new QuestTriggerResult(
                afterItemAction.getCoins() == null ? 0 : afterItemAction.getCoins(),
                afterItemAction.getPrestige() == null ? 0 : afterItemAction.getPrestige(),
                Collections.emptyList(),
                Collections.emptyList()
        );
        String finishMessage = null;
        if (useResult.getFromCellId() != null && useResult.getToCellId() != null
                && !useResult.getFromCellId().equals(useResult.getToCellId())) {
            MapCell fromCell = mapCellMapper.selectById(useResult.getFromCellId());
            MapCell toCell = mapCellMapper.selectById(useResult.getToCellId());
            movement = new MovementResultVO(
                    useResult.getFromCellId(),
                    fromCell == null ? null : fromCell.getCellCode(),
                    fromCell == null ? null : fromCell.getCellName(),
                    useResult.getToCellId(),
                    toCell == null ? null : toCell.getCellCode(),
                    toCell == null ? null : toCell.getCellName(),
                    useResult.getToCellId(),
                    toCell == null ? null : toCell.getCellCode(),
                    toCell == null ? null : toCell.getCellName(),
                    0,
                    useResult.getSpeedAfter() == null ? 0 : useResult.getSpeedAfter()
            );
            animations.add(new ActionAnimationVO(
                    GameConstants.ANIMATION_TYPE_PLAYER_MOVE,
                    gamePlayer.getId(),
                    useResult.getFromCellId(),
                    useResult.getToCellId()
            ));
            GamePlayer arrivalPlayer = gamePlayerMapper.selectById(gamePlayer.getId());
            if (arrivalPlayer == null) {
                arrivalPlayer = afterItemAction;
            }
            questTriggerResult = questTriggerService.triggerArrivalQuestPoint(
                    gameSession,
                    arrivalPlayer,
                    useResult.getToCellId(),
                    newStateVersion
            );
        }
        questTriggerResult = mergeQuestResults(eventQuestResult, questTriggerResult);
        GamePlayer finalPlayer = gamePlayerMapper.selectById(gamePlayer.getId());
        int finalPrestige = questTriggerResult.getQuestUpdates().isEmpty()
                ? safeInt(finalPlayer == null ? useResult.getPrestigeAfter() : finalPlayer.getPrestige())
                : questTriggerResult.getPrestigeAfter();
        finishMessage = gameSettlementService.finishGameIfPrestigeReached(
                gameId,
                finalPlayer == null ? gamePlayer : finalPlayer,
                finalPrestige,
                newStateVersion
        );

        gameActionSupport.insertActionLog(
                gameId,
                newStateVersion,
                gamePlayer.getId(),
                actionType,
                ACTION_COMPLETED_MESSAGE
        );

        PlayerViewResponse playerViewState = gameActionSupport.buildPlayerView(gameId);
        List<String> logs = new ArrayList<>();
        logs.add(ACTION_COMPLETED_MESSAGE);
        logs.addAll(useResult.getMessages());
        logs.addAll(questTriggerResult.getLogs());
        if (finishMessage != null) {
            logs.add(finishMessage);
        }

        return new GameActionResponse(
                gameId,
                request.getStateVersion(),
                newStateVersion,
                actionType,
                resultType,
                movement,
                null,
                null,
                null,
                itemUse,
                null,
                null,
                null,
                questTriggerResult.getQuestUpdates(),
                animations,
                logs,
                playerViewState,
                gameActionSupport.buildAvailableActions(gameId, gamePlayer.getId(), context.getCurrentUserId())
        );
    }

    private PlayerItemUseExecutionResult executeItemByPlayMode(ItemPlayMode playMode,
                                                               GameSession gameSession,
                                                               GamePlayer gamePlayer,
                                                               Long playerItemId,
                                                               Map<String, Object> payload) {
        if (ItemPlayMode.AUTO.equals(playMode)) {
            return playerItemUseService.playItem(gameSession, gamePlayer, playerItemId, payload);
        }
        if (ItemPlayMode.EQUIP_ONLY.equals(playMode)) {
            return playerItemUseService.equipItem(gameSession, gamePlayer, playerItemId, payload);
        }
        return playerItemUseService.useItem(gameSession, gamePlayer, playerItemId, payload);
    }

    private enum ItemPlayMode {
        AUTO,
        EQUIP_ONLY,
        USE_ONLY
    }

    private GameActionResponse unequipItem(Long gameId,
                                           GameActionRequest request,
                                           String authorizationHeader) {
        GameActionExecutionContext context = gameActionSupport.loadCurrentTurnContext(gameId, request, authorizationHeader);
        GameSession gameSession = context.getGameSession();
        GamePlayer gamePlayer = context.getGamePlayer();
        Long playerItemId = gameActionSupport.resolveRequiredLong(request.getPayload(), "playerItemId");
        Long newStateVersion = gameActionSupport.incrementStateVersion(gameId, request.getStateVersion());

        PlayerItemActionResult itemResult = playerItemActionService.unequipItem(gamePlayer, playerItemId);
        ItemUseResultVO itemUse = itemResult.getItemUse();
        QuestTriggerResult eventQuestResult = publishSimpleItemStateEvent(
                gameSession, gamePlayer, request, itemUse, GameEventTypes.ITEM_UNEQUIPPED, newStateVersion);
        String finishMessage = finishFromEventResult(gameId, gamePlayer, eventQuestResult, newStateVersion);
        String message = "\u73a9\u5bb6" + gamePlayer.getId() + " \u5378\u4e0b\u4e86" + itemResult.getItemName();
        gameActionSupport.insertActionLog(
                gameId,
                newStateVersion,
                gamePlayer.getId(),
                GameConstants.ACTION_TYPE_UNEQUIP_ITEM,
                message
        );

        PlayerViewResponse playerViewState = gameActionSupport.buildPlayerView(gameId);
        return new GameActionResponse(
                gameId,
                request.getStateVersion(),
                newStateVersion,
                GameConstants.ACTION_TYPE_UNEQUIP_ITEM,
                GameConstants.RESULT_TYPE_UNEQUIP_ITEM,
                null,
                null,
                null,
                null,
                itemUse,
                null,
                null,
                null,
                eventQuestResult.getQuestUpdates(),
                Collections.emptyList(),
                mergeLogs(Collections.singletonList(message), eventQuestResult.getLogs(), finishMessage),
                playerViewState,
                gameActionSupport.buildAvailableActions(gameId, gamePlayer.getId(), context.getCurrentUserId())
        );
    }

    private GameActionResponse discardItem(Long gameId,
                                           GameActionRequest request,
                                           String authorizationHeader) {
        GameActionExecutionContext context = gameActionSupport.loadCurrentTurnContext(gameId, request, authorizationHeader);
        GameSession gameSession = context.getGameSession();
        GamePlayer gamePlayer = context.getGamePlayer();
        Long playerItemId = gameActionSupport.resolveRequiredLong(request.getPayload(), "playerItemId");
        Long newStateVersion = gameActionSupport.incrementStateVersion(gameId, request.getStateVersion());

        PlayerItemActionResult itemResult = playerItemActionService.discardItem(
                gamePlayer,
                gameSession.getCurrentRound(),
                playerItemId,
                request.getPayload()
        );
        ItemUseResultVO itemUse = itemResult.getItemUse();
        QuestTriggerResult eventQuestResult = publishSimpleItemStateEvent(
                gameSession, gamePlayer, request, itemUse, GameEventTypes.ITEM_DISCARDED, newStateVersion);
        eventQuestResult = ItemChangeEvents.publish(structuredEventService, gameSession, gamePlayer, request,
                itemResult.getItemChanges(), 2, newStateVersion, eventQuestResult);
        String finishMessage = finishFromEventResult(gameId, gamePlayer, eventQuestResult, newStateVersion);
        String message = "\u73a9\u5bb6" + gamePlayer.getId() + " \u4e22\u5f03\u4e86" + itemResult.getItemName();
        gameActionSupport.insertActionLog(
                gameId,
                newStateVersion,
                gamePlayer.getId(),
                GameConstants.ACTION_TYPE_DISCARD_ITEM,
                message
        );

        PlayerViewResponse playerViewState = gameActionSupport.buildPlayerView(gameId);
        List<String> logs = new ArrayList<>();
        logs.add(message);
        logs.addAll(itemResult.getMessages());
        logs.addAll(eventQuestResult.getLogs());
        if (finishMessage != null) {
            logs.add(finishMessage);
        }

        return new GameActionResponse(
                gameId,
                request.getStateVersion(),
                newStateVersion,
                GameConstants.ACTION_TYPE_DISCARD_ITEM,
                GameConstants.RESULT_TYPE_DISCARD_ITEM,
                null,
                null,
                null,
                null,
                itemUse,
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

    private QuestTriggerResult publishItemEvents(GameSession session,
                                                 GamePlayer player,
                                                 PlayerResourceSnapshot before,
                                                 PlayerResourceSnapshot after,
                                                 GameActionRequest request,
                                                 ItemUseResultVO item,
                                                 Long fromCellId,
                                                 Long toCellId,
                                                 Long stateVersion,
                                                 List<com.ariaplume.es.item.service.result.ItemCardChange> itemChanges) {
        int sequence = 1;
        QuestTriggerResult merged = emptyQuestResult(after);
        String stateEvent = ItemConstants.ITEM_LOCATION_EQUIPPED.equals(item.getLocationAfter())
                ? GameEventTypes.ITEM_EQUIPPED : GameEventTypes.ITEM_USED;
        merged = mergeQuestResults(merged, publishItemEvent(
                session, player, request, item, stateEvent, sequence++, "ITEM_LOCATION", 1, stateVersion));
        merged = publishResourceDelta(session, player, request, item, before.speed(), after.speed(),
                GameEventTypes.SPEED_GAINED, GameEventTypes.SPEED_SPENT, "SPEED", sequence, stateVersion, merged);
        if (before.speed() != after.speed()) {
            sequence++;
        }
        merged = publishResourceDelta(session, player, request, item, before.social(), after.social(),
                GameEventTypes.SOCIAL_GAINED, GameEventTypes.SOCIAL_SPENT, "SOCIAL", sequence, stateVersion, merged);
        if (before.social() != after.social()) {
            sequence++;
        }
        merged = publishResourceDelta(session, player, request, item, before.coins(), after.coins(),
                GameEventTypes.COINS_GAINED, GameEventTypes.COINS_SPENT, "COINS", sequence, stateVersion, merged);
        if (before.coins() != after.coins()) {
            sequence++;
        }
        merged = publishResourceDelta(session, player, request, item, before.prestige(), after.prestige(),
                GameEventTypes.PRESTIGE_GAINED, GameEventTypes.PRESTIGE_SPENT, "PRESTIGE", sequence, stateVersion, merged);
        if (before.prestige() != after.prestige()) {
            sequence++;
        }
        if (fromCellId != null && toCellId != null && !fromCellId.equals(toCellId)) {
            MapCell targetCell = mapCellMapper.selectById(toCellId);
            merged = mergeQuestResults(merged, structuredEventService.publish(session, player,
                    new StructuredGameEventService.EventDraft(
                            request.getRequestId(), request.getActionType(), GameEventTypes.ARRIVE_CELL,
                            "PLAYER", sequence++, "CELL", toCellId,
                            targetCell == null ? null : targetCell.getInteractionTags(),
                            targetCell == null ? null : targetCell.getCellName(),
                            "PLAYER_ITEM", item.getPlayerItemId(), item.getItemName(), "SUCCESS",
                            "POSITION", 1, null, stateVersion)).questResult());
        }
        return ItemChangeEvents.publish(structuredEventService, session, player, request,
                itemChanges, sequence, stateVersion, merged);
    }

    private QuestTriggerResult publishResourceDelta(GameSession session,
                                                    GamePlayer player,
                                                    GameActionRequest request,
                                                    ItemUseResultVO item,
                                                    int before,
                                                    int after,
                                                    String gainEvent,
                                                    String spendEvent,
                                                    String changeType,
                                                    int sequence,
                                                    Long stateVersion,
                                                    QuestTriggerResult current) {
        int delta = after - before;
        if (delta == 0) {
            return current;
        }
        return mergeQuestResults(current, publishItemEvent(
                session, player, request, item, delta > 0 ? gainEvent : spendEvent,
                sequence, changeType, delta, stateVersion));
    }

    private QuestTriggerResult publishSimpleItemStateEvent(GameSession session,
                                                           GamePlayer player,
                                                           GameActionRequest request,
                                                           ItemUseResultVO item,
                                                           String eventType,
                                                           Long stateVersion) {
        return publishItemEvent(session, player, request, item, eventType, 1,
                "ITEM_LOCATION", 1, stateVersion);
    }

    private QuestTriggerResult publishItemEvent(GameSession session,
                                                GamePlayer player,
                                                GameActionRequest request,
                                                ItemUseResultVO item,
                                                String eventType,
                                                int sequence,
                                                String changeType,
                                                int changeAmount,
                                                Long stateVersion) {
        return structuredEventService.publish(session, player,
                new StructuredGameEventService.EventDraft(
                        request.getRequestId(), request.getActionType(), eventType,
                        "PLAYER", sequence, "PLAYER_ITEM", item.getPlayerItemId(), item.getItemType(), item.getItemName(),
                        "ITEM", item.getItemId(), item.getItemName(), "SUCCESS",
                        changeType, changeAmount, null, stateVersion)).questResult();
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

    private QuestTriggerResult emptyQuestResult(PlayerResourceSnapshot snapshot) {
        return new QuestTriggerResult(snapshot.coins(), snapshot.prestige(),
                Collections.emptyList(), Collections.emptyList());
    }

    private PlayerResourceSnapshot snapshot(GamePlayer player) {
        return new PlayerResourceSnapshot(
                safeInt(player == null ? null : player.getCoins()),
                safeInt(player == null ? null : player.getPrestige()),
                safeInt(player == null ? null : player.getCurrentSpeedPoints()),
                safeInt(player == null ? null : player.getCurrentSocialPoints()));
    }

    private int safeInt(Integer value) {
        return value == null ? 0 : value;
    }

    private List<String> mergeLogs(List<String> first, List<String> second) {
        List<String> logs = new ArrayList<>(first);
        logs.addAll(second);
        return logs;
    }

    private List<String> mergeLogs(List<String> first, List<String> second, String extra) {
        List<String> logs = mergeLogs(first, second);
        if (extra != null) {
            logs.add(extra);
        }
        return logs;
    }

    private String finishFromEventResult(Long gameId,
                                         GamePlayer player,
                                         QuestTriggerResult result,
                                         Long stateVersion) {
        if (result.getQuestUpdates().isEmpty()) {
            return null;
        }
        GamePlayer latest = gamePlayerMapper.selectById(player.getId());
        return gameSettlementService.finishGameIfPrestigeReached(
                gameId, latest == null ? player : latest, result.getPrestigeAfter(), stateVersion);
    }

    private record PlayerResourceSnapshot(int coins, int prestige, int speed, int social) {
    }
}
