package com.ariaplume.es.shop.action;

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
import com.ariaplume.es.map.entity.MapCell;
import com.ariaplume.es.quest.service.QuestTriggerService;
import com.ariaplume.es.quest.vo.QuestTriggerResult;
import com.ariaplume.es.shop.service.ShopService;
import com.ariaplume.es.shop.vo.ShopRefreshResultVO;
import com.ariaplume.es.shop.vo.ShopShelfItemVO;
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

class ShopRefreshStructuredEventTest {

    private final GameActionSupport support = mock(GameActionSupport.class);
    private final ShopService shopService = mock(ShopService.class);
    private final StructuredGameEventService eventService = mock(StructuredGameEventService.class);
    private final List<StructuredGameEventService.EventDraft> events = new ArrayList<>();
    private ShopGameActionHandler handler;
    private GamePlayer player;
    private MapCell shopCell;

    @BeforeEach
    void setUp() {
        GameSettlementService settlementService = mock(GameSettlementService.class);
        QuestTriggerService triggerService = mock(QuestTriggerService.class);
        GamePlayerMapper playerMapper = mock(GamePlayerMapper.class);
        handler = new ShopGameActionHandler(
                support, shopService, settlementService, triggerService, playerMapper, eventService);
        GameSession session = new GameSession();
        session.setId(1L);
        player = new GamePlayer();
        player.setId(2L);
        player.setGameId(1L);
        player.setUserId(3L);
        player.setCoins(10);
        player.setPrestige(0);
        player.setCurrentSocialPoints(4);
        shopCell = new MapCell();
        shopCell.setId(9L);
        shopCell.setCellName("水晶集市");
        shopCell.setInteractionTags("SHOP,CRYSTAL_MARKET");
        when(support.loadCurrentTurnContext(any(), any(), any()))
                .thenReturn(new GameActionExecutionContext(3L, session, player));
        when(support.requireCurrentCell(player)).thenReturn(shopCell);
        when(support.incrementStateVersion(1L, 7L)).thenReturn(8L);
        when(eventService.publish(any(), any(), any())).thenAnswer(invocation -> {
            StructuredGameEventService.EventDraft draft = invocation.getArgument(2);
            events.add(draft);
            return new StructuredGameEventService.PublishResult(
                    new GameEventLog(), new QuestTriggerResult(10, 0, Collections.emptyList(), Collections.emptyList()));
        });
    }

    @Test
    void 付费刷新只记录真实社交支出和货架刷新() {
        when(shopService.refreshShop(player, 9L, Map.of()))
                .thenReturn(new ShopRefreshResultVO(2, 2, List.of(shopItem())));

        handler.execute(1L, request(), "Bearer token");

        assertEquals(List.of(GameEventTypes.SOCIAL_SPENT, GameEventTypes.SHOP_REFRESHED),
                events.stream().map(StructuredGameEventService.EventDraft::eventType).toList());
        assertEquals(-2, events.get(0).changeAmount());
        assertEquals(1, events.get(1).changeAmount());
    }

    @Test
    void 免费刷新不伪造社交支出() {
        when(shopService.refreshShop(player, 9L, Map.of()))
                .thenReturn(new ShopRefreshResultVO(0, 4, List.of(shopItem())));

        handler.execute(1L, request(), "Bearer token");

        assertEquals(List.of(GameEventTypes.SHOP_REFRESHED),
                events.stream().map(StructuredGameEventService.EventDraft::eventType).toList());
    }

    @Test
    void 刷新失败不写成功事件() {
        when(shopService.refreshShop(player, 9L, Map.of())).thenThrow(new IllegalStateException("test"));

        assertThrows(IllegalStateException.class,
                () -> handler.execute(1L, request(), "Bearer token"));

        verify(eventService, never()).publish(any(), any(), any());
    }

    private GameActionRequest request() {
        GameActionRequest request = new GameActionRequest();
        request.setRequestId("refresh-1");
        request.setPlayerId(2L);
        request.setStateVersion(7L);
        request.setActionType(GameConstants.ACTION_TYPE_SHOP_REFRESH);
        request.setPayload(Map.of());
        return request;
    }

    private ShopShelfItemVO shopItem() {
        return new ShopShelfItemVO(1L, 11L, "测试道具", "CONSUMABLE",
                "TEST", 2, 1, "", "");
    }
}
