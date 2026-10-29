package com.ariaplume.es.work.action;

import com.ariaplume.es.game.action.execution.GameActionExecutionContext;
import com.ariaplume.es.game.action.execution.GameActionSupport;
import com.ariaplume.es.game.dto.GameActionRequest;
import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.game.entity.GameSession;
import com.ariaplume.es.game.settlement.GameSettlementService;
import com.ariaplume.es.game.vo.GameActionResponse;
import com.ariaplume.es.game.vo.PlayerViewResponse;
import com.ariaplume.es.history.entity.GameEventLog;
import com.ariaplume.es.history.service.StructuredGameEventService;
import com.ariaplume.es.map.entity.MapCell;
import com.ariaplume.es.quest.service.QuestTriggerService;
import com.ariaplume.es.quest.vo.QuestTriggerResult;
import com.ariaplume.es.quest.vo.QuestUpdateVO;
import com.ariaplume.es.work.service.WorkActionService;
import com.ariaplume.es.work.service.result.WorkActionResult;
import com.ariaplume.es.work.vo.WorkResultVO;
import org.junit.jupiter.api.Test;

import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class WorkGameActionHandlerEventTest {

    @Test
    void 事件任务结算进入响应并按奖励后声望检查胜利() {
        GameActionSupport support = mock(GameActionSupport.class);
        WorkActionService workService = mock(WorkActionService.class);
        QuestTriggerService triggerService = mock(QuestTriggerService.class);
        GameSettlementService settlementService = mock(GameSettlementService.class);
        StructuredGameEventService eventService = mock(StructuredGameEventService.class);
        WorkGameActionHandler handler = new WorkGameActionHandler(
                support, workService, triggerService, settlementService, eventService);

        GameSession session = new GameSession();
        session.setId(1L);
        GamePlayer player = new GamePlayer();
        player.setId(2L);
        player.setUserId(3L);
        player.setCoins(4);
        player.setPrestige(18);
        player.setCurrentSocialPoints(1);
        GameActionRequest request = new GameActionRequest();
        request.setRequestId("req-work");
        request.setPlayerId(2L);
        request.setStateVersion(7L);
        request.setActionType("WORK");
        request.setPayload(Collections.emptyMap());
        when(support.loadCurrentTurnContext(1L, request, "token"))
                .thenReturn(new GameActionExecutionContext(3L, session, player));
        when(support.incrementStateVersion(1L, 7L)).thenReturn(8L);
        WorkResultVO work = new WorkResultVO(1, 0, 1, 5, null, false);
        when(workService.work(eq(1L), eq(player), eq(8L), any()))
                .thenReturn(new WorkActionResult(work, "WORK_SUCCESS", 5, 18, 0, true, "打工成功"));
        when(triggerService.triggerQuests(any(), any(), any(), any(), any(), any(), any()))
                .thenReturn(new QuestTriggerResult(5, 18, Collections.emptyList(), Collections.emptyList()));
        MapCell cell = new MapCell();
        cell.setId(9L);
        cell.setCellName("天气工厂");
        cell.setInteractionTags("WORK,WEATHER_FACTORY");
        when(support.requireCurrentCell(player)).thenReturn(cell);
        QuestUpdateVO update = new QuestUpdateVO(10L, 50L, "天气工厂任务", 1, 1,
                "COMPLETED", 0, 2);
        when(eventService.publish(eq(session), eq(player), any()))
                .thenReturn(new StructuredGameEventService.PublishResult(
                        new GameEventLog(), new QuestTriggerResult(5, 20, List.of(update), List.of("任务完成"))));
        when(settlementService.finishGameIfPrestigeReached(1L, player, 20, 8L)).thenReturn("游戏结束");
        when(support.buildPlayerView(1L)).thenReturn(mock(PlayerViewResponse.class));
        when(support.buildAvailableActions(1L, 2L, 3L)).thenReturn(Collections.emptyList());

        GameActionResponse response = handler.execute(1L, request, "token");

        assertEquals(1, response.getQuestUpdates().size());
        assertTrue(response.getLogs().contains("任务完成"));
        assertTrue(response.getLogs().contains("游戏结束"));
        verify(settlementService).finishGameIfPrestigeReached(1L, player, 20, 8L);
    }
}
