package com.ariaplume.es.room.autostart.impl;

import com.ariaplume.es.game.engine.EngineInitializer;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class RoomGameAutoStartServiceImplTest {
    @Test void 正式开局只委托新引擎且保留返回值(){var engine=mock(EngineInitializer.class);when(engine.expiredRoom(10L)).thenReturn(20L);assertEquals(20L,new RoomGameAutoStartServiceImpl(engine).processExpiredRoom(10L));verify(engine).expiredRoom(10L);}
    @Test void 已关闭或未到期房间不创建对局(){var engine=mock(EngineInitializer.class);when(engine.expiredRoom(10L)).thenReturn(null);assertNull(new RoomGameAutoStartServiceImpl(engine).processExpiredRoom(10L));verify(engine).expiredRoom(10L);}
    @Test void 开局失败传播原异常而不运行后备初始化(){var engine=mock(EngineInitializer.class);var error=new IllegalStateException("隔离故障");when(engine.expiredRoom(10L)).thenThrow(error);assertSame(error,assertThrows(IllegalStateException.class,()->new RoomGameAutoStartServiceImpl(engine).processExpiredRoom(10L)));verifyNoMoreInteractionsAfterFailure(engine);}
    private void verifyNoMoreInteractionsAfterFailure(EngineInitializer engine){verify(engine).expiredRoom(10L);verifyNoMoreInteractions(engine);}
}
