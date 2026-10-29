package com.ariaplume.es.item.action;

import com.ariaplume.es.game.action.execution.GameActionExecutionContext;
import com.ariaplume.es.game.action.execution.GameActionSupport;
import com.ariaplume.es.game.constant.GameConstants;
import com.ariaplume.es.game.dto.GameActionRequest;
import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.game.entity.GameSession;
import com.ariaplume.es.game.mapper.GamePlayerMapper;
import com.ariaplume.es.game.settlement.GameSettlementService;
import com.ariaplume.es.history.constant.GameEventTypes;
import com.ariaplume.es.history.entity.GameEventLog;
import com.ariaplume.es.history.service.StructuredGameEventService;
import com.ariaplume.es.item.constant.ItemConstants;
import com.ariaplume.es.item.service.PlayerItemActionService;
import com.ariaplume.es.item.service.PlayerItemUseService;
import com.ariaplume.es.item.service.result.PlayerItemActionResult;
import com.ariaplume.es.item.service.result.PlayerItemUseExecutionResult;
import com.ariaplume.es.map.entity.MapCell;
import com.ariaplume.es.map.mapper.MapCellMapper;
import com.ariaplume.es.quest.service.QuestTriggerService;
import com.ariaplume.es.quest.vo.QuestTriggerResult;
import com.ariaplume.es.shop.vo.ItemUseResultVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ItemStructuredEventTest {

    private final GameActionSupport support = mock(GameActionSupport.class);
    private final PlayerItemUseService useService = mock(PlayerItemUseService.class);
    private final PlayerItemActionService actionService = mock(PlayerItemActionService.class);
    private final QuestTriggerService triggerService = mock(QuestTriggerService.class);
    private final GamePlayerMapper playerMapper = mock(GamePlayerMapper.class);
    private final MapCellMapper cellMapper = mock(MapCellMapper.class);
    private final StructuredGameEventService eventService = mock(StructuredGameEventService.class);
    private final List<StructuredGameEventService.EventDraft> events = new ArrayList<>();
    private ItemGameActionHandler handler;
    private GameSession session;
    private GamePlayer before;
    private GamePlayer after;

    @BeforeEach
    void setUp() {
        handler = new ItemGameActionHandler(
                support, useService, actionService, triggerService,
                mock(GameSettlementService.class), cellMapper, playerMapper, eventService);
        session = new GameSession();
        session.setId(1L);
        before = player(10, 1, 4, 3, 5L);
        after = player(12, 2, 3, 5, 6L);
        when(support.loadCurrentTurnContext(any(), any(), any()))
                .thenReturn(new GameActionExecutionContext(3L, session, before));
        when(support.resolveRequiredLong(any(), any())).thenReturn(20L);
        when(support.incrementStateVersion(1L, 7L)).thenReturn(8L);
        when(playerMapper.selectById(2L)).thenReturn(after);
        when(eventService.publish(any(), any(), any())).thenAnswer(invocation -> {
            StructuredGameEventService.EventDraft draft = invocation.getArgument(2);
            events.add(draft);
            return new StructuredGameEventService.PublishResult(
                    new GameEventLog(), new QuestTriggerResult(12, 2, Collections.emptyList(), Collections.emptyList()));
        });
        MapCell from = new MapCell();
        from.setId(5L);
        from.setCellCode("A1");
        MapCell to = new MapCell();
        to.setId(6L);
        to.setCellCode("A2");
        to.setCellName("目标格");
        to.setInteractionTags("NORMAL");
        when(cellMapper.selectById(5L)).thenReturn(from);
        when(cellMapper.selectById(6L)).thenReturn(to);
        when(triggerService.triggerArrivalQuestPoint(session, after, 6L, 8L))
                .thenReturn(new QuestTriggerResult(12, 2, Collections.emptyList(), Collections.emptyList()));
    }

    @Test
    void 打出道具记录状态资源和单条到达事件() {
        when(useService.playItem(any(), any(), any(), any()))
                .thenReturn(useResult(ItemConstants.ITEM_LOCATION_USED, 5L, 6L));

        handler.execute(1L, request(GameConstants.ACTION_TYPE_PLAY_ITEM), "Bearer token");

        assertEquals(List.of(
                        GameEventTypes.ITEM_USED,
                        GameEventTypes.SPEED_SPENT,
                        GameEventTypes.SOCIAL_GAINED,
                        GameEventTypes.COINS_GAINED,
                        GameEventTypes.PRESTIGE_GAINED,
                        GameEventTypes.ARRIVE_CELL),
                events.stream().map(StructuredGameEventService.EventDraft::eventType).toList());
        assertEquals(1, events.stream().filter(e -> GameEventTypes.ARRIVE_CELL.equals(e.eventType())).count());
    }

    @Test
    void 道具没有改变位置不记录到达也不触发旧到达任务() {
        after = player(10, 1, 4, 3, 5L);
        when(playerMapper.selectById(2L)).thenReturn(after);
        when(useService.playItem(any(), any(), any(), any()))
                .thenReturn(useResult(ItemConstants.ITEM_LOCATION_USED, 5L, 5L));
        handler.execute(1L, request(GameConstants.ACTION_TYPE_PLAY_ITEM), "Bearer token");
        assertEquals(List.of(GameEventTypes.ITEM_USED),
                events.stream().map(StructuredGameEventService.EventDraft::eventType).toList());
        verify(triggerService, never()).triggerArrivalQuestPoint(any(), any(), any(), any());
    }

    @Test
    void 装备使用卸下丢弃分别记录对应状态事件() {
        after = player(10, 1, 4, 3, 5L);
        when(playerMapper.selectById(2L)).thenReturn(after);
        when(useService.equipItem(any(), any(), any(), any()))
                .thenReturn(useResult(ItemConstants.ITEM_LOCATION_EQUIPPED, null, null));
        handler.execute(1L, request(GameConstants.ACTION_TYPE_EQUIP_ITEM), "Bearer token");
        assertEquals(List.of(GameEventTypes.ITEM_EQUIPPED),
                events.stream().map(StructuredGameEventService.EventDraft::eventType).toList());

        events.clear();
        when(useService.useItem(any(), any(), any(), any()))
                .thenReturn(useResult(ItemConstants.ITEM_LOCATION_USED, null, null));
        handler.execute(1L, request(GameConstants.ACTION_TYPE_USE_ITEM), "Bearer token");
        assertEquals(List.of(GameEventTypes.ITEM_USED),
                events.stream().map(StructuredGameEventService.EventDraft::eventType).toList());

        events.clear();
        when(actionService.unequipItem(before, 20L))
                .thenReturn(new PlayerItemActionResult(item(ItemConstants.ITEM_LOCATION_HAND), "测试道具"));
        handler.execute(1L, request(GameConstants.ACTION_TYPE_UNEQUIP_ITEM), "Bearer token");
        assertEquals(List.of(GameEventTypes.ITEM_UNEQUIPPED),
                events.stream().map(StructuredGameEventService.EventDraft::eventType).toList());

        events.clear();
        when(actionService.discardItem(before, null, 20L, Map.of("playerItemId", 20L)))
                .thenReturn(new PlayerItemActionResult(item(ItemConstants.ITEM_LOCATION_DISCARD), "测试道具"));
        handler.execute(1L, request(GameConstants.ACTION_TYPE_DISCARD_ITEM), "Bearer token");
        assertEquals(List.of(GameEventTypes.ITEM_DISCARDED),
                events.stream().map(StructuredGameEventService.EventDraft::eventType).toList());
    }

    @Test
    void 道具结算失败不写成功事件() {
        when(useService.useItem(any(), any(), any(), any())).thenThrow(new IllegalStateException("test"));

        assertThrows(IllegalStateException.class,
                () -> handler.execute(1L, request(GameConstants.ACTION_TYPE_USE_ITEM), "Bearer token"));

        verify(eventService, never()).publish(any(), any(), any());
    }

    private GamePlayer player(int coins, int prestige, int speed, int social, Long cellId) {
        GamePlayer player = new GamePlayer();
        player.setId(2L);
        player.setGameId(1L);
        player.setUserId(3L);
        player.setCoins(coins);
        player.setPrestige(prestige);
        player.setCurrentSpeedPoints(speed);
        player.setCurrentSocialPoints(social);
        player.setCurrentCellId(cellId);
        return player;
    }

    private PlayerItemUseExecutionResult useResult(String location, Long from, Long to) {
        return new PlayerItemUseExecutionResult(item(location), from, to, after.getCurrentSpeedPoints(),
                after.getPrestige(), Collections.emptyList());
    }

    private ItemUseResultVO item(String location) {
        return new ItemUseResultVO(20L, 30L, "测试道具", "CONSUMABLE", location,
                null, 0, after.getCurrentSpeedPoints(), null, after.getCurrentSocialPoints(), null, null);
    }

    private GameActionRequest request(String actionType) {
        GameActionRequest request = new GameActionRequest();
        request.setRequestId("item-" + actionType);
        request.setPlayerId(2L);
        request.setStateVersion(7L);
        request.setActionType(actionType);
        request.setPayload(Map.of("playerItemId", 20L));
        return request;
    }
}
