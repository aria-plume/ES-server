package com.ariaplume.es.history.service;

import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.game.entity.GameSession;
import com.ariaplume.es.quest.event.QuestOperationEvents;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class GameOperationEventScopeTest {
    @Test
    void 嵌套异常释放缓冲并恢复上层操作且不影响下一次请求() {
        var game = new GameSession(); game.setId(1L);
        var player = new GamePlayer(); player.setId(2L);
        try (var parent = GameOperationEventScope.open(1L, "parent", "ACCEPT_QUEST", "PLAYER", 3L)) {
            var child = GameOperationEventScope.open(1L, "child", "ACCEPT_QUEST", "PLAYER", 3L);
            assertThrows(IllegalStateException.class, () -> {
                try (child) {
                    QuestOperationEvents.lifecycle(game, player, 4L, 5L, "QUEST", "任务", 1L,
                            "QUEST_ACCEPTED", "SUCCESS", "PLAYER_ACCEPT");
                    assertTrue(child.hasDeferredEvents());
                    throw new IllegalStateException("模拟后续写入失败");
                }
            });
            assertFalse(child.hasDeferredEvents());
            assertSame(parent, GameOperationEventScope.current());
            assertFalse(parent.hasDeferredEvents());
            assertEquals(1, parent.nextSequence());
        }
        assertNull(GameOperationEventScope.current());
        try (var next = GameOperationEventScope.open(1L, "next", "ACCEPT_QUEST", "PLAYER", 3L)) {
            assertFalse(next.hasDeferredEvents()); assertEquals(1, next.nextSequence());
        }
        assertNull(GameOperationEventScope.current());
    }

    @Test
    void 道具奖励拒绝丢失原操作上下文且零变化不排队() {
        var game = new GameSession(); game.setId(1L);
        var player = new GamePlayer(); player.setId(2L);
        var change = new com.ariaplume.es.item.service.result.ItemCardChange(
                "ITEM_ACQUIRED", 3L, 4L, 5L, "道具", "DECK", "HAND", "QUEST_REWARD");
        assertThrows(IllegalStateException.class, () -> GameOperationEventScope.recordItemRewards(
                game, player, 6L, "QUEST", 1L, java.util.List.of(change)));
        try (var scope = GameOperationEventScope.open(1L, "zero", "ACCEPT_QUEST", "PLAYER", 3L)) {
            QuestOperationEvents.resource(game, player, 6L, 7L, "QUEST", "任务", 1L,
                    "COINS", 5, 5, "QUEST_COMPLETION_REWARD");
            assertFalse(scope.hasDeferredEvents());
        }
    }
}
