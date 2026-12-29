package com.ariaplume.es.history.service;

import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.game.entity.GameSession;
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
                    GameOperationEventScope.recordEvent(game,player,draft("child"));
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
        assertThrows(IllegalStateException.class, () -> GameOperationEventScope.recordEvent(game,player,draft("missing")));
        try (var scope = GameOperationEventScope.open(1L, "zero", "ACCEPT_QUEST", "PLAYER", 3L)) {
            new com.ariaplume.es.game.engine.EngineFacts(null,null,null,null)
                    .resource(1L,2L,"COINS",0,"QUEST_REWARD",java.util.Map.of());
            assertFalse(scope.hasDeferredEvents());
        }
    }
    private StructuredGameEventService.EventDraft draft(String operation){return new StructuredGameEventService.EventDraft(operation,"ACCEPT_QUEST","QUEST_ACCEPTED","PLAYER",1,"PLAYER_QUEST",4L,null,null,"QUEST",5L,"QUEST","SUCCESS","QUEST_STATUS",null,"{}",1L);}
}
