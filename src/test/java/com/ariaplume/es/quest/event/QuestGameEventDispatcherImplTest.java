package com.ariaplume.es.quest.event;

import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.game.mapper.GamePlayerMapper;
import com.ariaplume.es.history.entity.GameEventLog;
import com.ariaplume.es.map.entity.MapCell;
import com.ariaplume.es.map.mapper.MapCellMapper;
import com.ariaplume.es.quest.service.QuestTriggerService;
import com.ariaplume.es.quest.vo.QuestTriggerResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Collections;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.nullable;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class QuestGameEventDispatcherImplTest {

    private final QuestEventObjectiveMapper objectiveMapper = mock(QuestEventObjectiveMapper.class);
    private final GamePlayerMapper gamePlayerMapper = mock(GamePlayerMapper.class);
    private final MapCellMapper mapCellMapper = mock(MapCellMapper.class);
    private final QuestTriggerService questTriggerService = mock(QuestTriggerService.class);
    private QuestGameEventDispatcherImpl dispatcher;

    @BeforeEach
    void setUp() {
        dispatcher = new QuestGameEventDispatcherImpl(
                objectiveMapper, gamePlayerMapper, mapCellMapper, questTriggerService);
    }

    @Test
    void 系统取消判定不读取目标配置或推进任何任务() {
        var event = workEvent("CANCELLED");
        event.setEventType("CHECK_CANCELLED");
        dispatcher.dispatch(event);
        org.mockito.Mockito.verifyNoInteractions(objectiveMapper, gamePlayerMapper, mapCellMapper, questTriggerService);
    }

    @Test
    void 天气工厂打工成功推进任务() {
        GameEventLog event = workEvent("SUCCESS");
        QuestEventObjective objective = workObjective();
        GamePlayer player = player();
        MapCell cell = cell("WORK,WEATHER_FACTORY");
        when(objectiveMapper.selectActiveObjectives(1L, 2L, "WORK_RESOLVED"))
                .thenReturn(List.of(objective));
        when(gamePlayerMapper.selectById(2L)).thenReturn(player);
        when(mapCellMapper.selectById(9L)).thenReturn(cell);
        when(objectiveMapper.insertConsumptionIgnore(100L, 20L, 30L)).thenReturn(1);
        when(objectiveMapper.selectCompletedCount(20L, 30L)).thenReturn(1);
        when(questTriggerService.triggerQuest(any(), any(), any(), any(), any(), any(), any(), any(), nullable(com.ariaplume.es.quest.service.result.QuestRewardContext.class)))
                .thenReturn(new QuestTriggerResult(2, 3, Collections.emptyList(), Collections.emptyList()));

        dispatcher.dispatch(event);

        verify(questTriggerService).triggerQuest(eq(1L), eq(player), eq(50L),
                eq("WORK"), eq(2), eq(3), eq(1), eq(7L), nullable(com.ariaplume.es.quest.service.result.QuestRewardContext.class));
    }

    @Test
    void 打工失败和地点不符均不推进() {
        QuestEventObjective objective = workObjective();
        when(objectiveMapper.selectActiveObjectives(1L, 2L, "WORK_RESOLVED"))
                .thenReturn(List.of(objective));

        dispatcher.dispatch(workEvent("FAIL"));

        GamePlayer player = player();
        when(gamePlayerMapper.selectById(2L)).thenReturn(player);
        when(mapCellMapper.selectById(9L)).thenReturn(cell("WORK"));
        dispatcher.dispatch(workEvent("SUCCESS"));

        verify(objectiveMapper, never()).incrementProgress(any(), any(), any(), any());
        verify(questTriggerService, never()).triggerQuest(any(), any(), any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    void 同一事件已消费时不重复推进() {
        GameEventLog event = workEvent("SUCCESS");
        QuestEventObjective objective = workObjective();
        when(objectiveMapper.selectActiveObjectives(1L, 2L, "WORK_RESOLVED"))
                .thenReturn(List.of(objective));
        when(gamePlayerMapper.selectById(2L)).thenReturn(player());
        when(mapCellMapper.selectById(9L)).thenReturn(cell("WEATHER_FACTORY"));
        when(objectiveMapper.insertConsumptionIgnore(100L, 20L, 30L)).thenReturn(0);

        dispatcher.dispatch(event);

        verify(objectiveMapper, never()).incrementProgress(any(), any(), any(), any());
        verify(questTriggerService, never()).triggerQuest(any(), any(), any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    void 车站食品提交事件满足对象和地点才推进() {
        GameEventLog event = workEvent("SUCCESS");
        event.setEventType("QUEST_ITEM_SUBMITTED");
        event.setObjectType("ITEM_CATEGORY");
        event.setObjectCode("FOOD");
        QuestEventObjective objective = workObjective();
        objective.setTriggerType("SUBMIT_ITEM");
        objective.setRequiredCellTag("STATION");
        objective.setRequiredObjectType("ITEM_CATEGORY");
        objective.setRequiredObjectCode("FOOD");
        when(objectiveMapper.selectActiveObjectives(1L, 2L, "QUEST_ITEM_SUBMITTED"))
                .thenReturn(List.of(objective));
        GamePlayer player = player();
        when(gamePlayerMapper.selectById(2L)).thenReturn(player);
        when(mapCellMapper.selectById(9L)).thenReturn(cell("STATION"));
        when(objectiveMapper.insertConsumptionIgnore(100L, 20L, 30L)).thenReturn(1);
        when(objectiveMapper.selectCompletedCount(20L, 30L)).thenReturn(1);
        when(questTriggerService.triggerQuest(any(), any(), any(), any(), any(), any(), any(), any(), nullable(com.ariaplume.es.quest.service.result.QuestRewardContext.class)))
                .thenReturn(new QuestTriggerResult(2, 3, Collections.emptyList(), Collections.emptyList()));

        dispatcher.dispatch(event);

        verify(questTriggerService).triggerQuest(eq(1L), eq(player), eq(50L),
                eq("SUBMIT_ITEM"), eq(2), eq(3), eq(1), eq(7L), nullable(com.ariaplume.es.quest.service.result.QuestRewardContext.class));
    }

    @Test
    void 试点任务进行中但目标配置缺失时明确失败() {
        GameEventLog event = workEvent("SUCCESS");
        when(objectiveMapper.countActiveQuestByCode(1L, 2L, "OFFICIAL_QUEST_050")).thenReturn(1);
        when(objectiveMapper.countExactEnabledConfig(
                "OFFICIAL_QUEST_050", 1, "WORK_RESOLVED", "SUCCESS",
                "WEATHER_FACTORY", null, null, 1)).thenReturn(0);

        assertThrows(com.ariaplume.es.common.exception.BusinessException.class,
                () -> dispatcher.dispatch(event));

        verify(objectiveMapper, never()).selectActiveObjectives(any(), any(), any());
    }

    @Test
    void 水晶集市累计消费五金币完成且重复事件不重复推进() {
        GameEventLog first = shopSpendEvent(101L, -2);
        GameEventLog second = shopSpendEvent(102L, -3);
        QuestEventObjective objective = shopSpendObjective();
        GamePlayer player = player();
        when(objectiveMapper.countActiveQuestByCode(1L, 2L, "OFFICIAL_QUEST_052")).thenReturn(1);
        when(objectiveMapper.countExactEnabledConfig(
                "OFFICIAL_QUEST_052", 1, "COINS_SPENT", "SUCCESS",
                "CRYSTAL_MARKET", "SHOP_ITEM", null, 5)).thenReturn(1);
        when(objectiveMapper.selectActiveObjectives(1L, 2L, "COINS_SPENT"))
                .thenReturn(List.of(objective));
        when(gamePlayerMapper.selectById(2L)).thenReturn(player);
        when(mapCellMapper.selectById(9L)).thenReturn(cell("SHOP,CRYSTAL_MARKET"));
        when(objectiveMapper.insertConsumptionIgnore(101L, 20L, 30L)).thenReturn(1);
        when(objectiveMapper.insertConsumptionIgnore(102L, 20L, 30L)).thenReturn(1, 0);
        when(questTriggerService.triggerQuest(any(), any(), any(), any(), any(), any(), any(), any(), any()))
                .thenReturn(new QuestTriggerResult(2, 3, Collections.emptyList(), Collections.emptyList()));

        dispatcher.dispatch(first);
        dispatcher.dispatch(second);
        dispatcher.dispatch(second);

        verify(objectiveMapper).incrementProgress(20L, 30L, 5, 2);
        verify(objectiveMapper).incrementProgress(20L, 30L, 5, 3);
        verify(questTriggerService, org.mockito.Mockito.times(2))
                .triggerQuest(any(), any(), any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    void 任务052目标量错误时明确失败() {
        GameEventLog event = shopSpendEvent(101L, -2);
        when(objectiveMapper.countActiveQuestByCode(1L, 2L, "OFFICIAL_QUEST_052")).thenReturn(1);
        when(objectiveMapper.countExactEnabledConfig(
                "OFFICIAL_QUEST_052", 1, "COINS_SPENT", "SUCCESS",
                "CRYSTAL_MARKET", "SHOP_ITEM", null, 5)).thenReturn(0);

        assertThrows(com.ariaplume.es.common.exception.BusinessException.class,
                () -> dispatcher.dispatch(event));

        verify(objectiveMapper, never()).selectActiveObjectives(any(), any(), any());
    }

    private GameEventLog workEvent(String result) {
        GameEventLog event = new GameEventLog();
        event.setId(100L);
        event.setGameId(1L);
        event.setPlayerId(2L);
        event.setEventType("WORK_RESOLVED");
        event.setResultType(result);
        event.setStateVersion(7L);
        return event;
    }

    private GameEventLog shopSpendEvent(Long eventId, int amount) {
        GameEventLog event = workEvent("SUCCESS");
        event.setId(eventId);
        event.setEventType("COINS_SPENT");
        event.setObjectType("SHOP_ITEM");
        event.setChangeAmount(amount);
        return event;
    }

    private QuestEventObjective workObjective() {
        QuestEventObjective objective = new QuestEventObjective();
        objective.setObjectiveId(30L);
        objective.setPlayerQuestId(20L);
        objective.setQuestId(50L);
        objective.setTriggerType("WORK");
        objective.setRequiredResultType("SUCCESS");
        objective.setRequiredCellTag("WEATHER_FACTORY");
        objective.setTargetCount(1);
        return objective;
    }

    private QuestEventObjective shopSpendObjective() {
        QuestEventObjective objective = workObjective();
        objective.setTriggerType("SHOP_SPEND_COINS");
        objective.setRequiredCellTag("CRYSTAL_MARKET");
        objective.setRequiredObjectType("SHOP_ITEM");
        objective.setTargetCount(5);
        return objective;
    }

    private GamePlayer player() {
        GamePlayer player = new GamePlayer();
        player.setId(2L);
        player.setCurrentCellId(9L);
        player.setCoins(2);
        player.setPrestige(3);
        player.setCurrentSocialPoints(1);
        return player;
    }

    private MapCell cell(String tags) {
        MapCell cell = new MapCell();
        cell.setInteractionTags(tags);
        return cell;
    }
}
