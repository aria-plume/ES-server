package com.ariaplume.es.room.autostart;

import com.ariaplume.es.room.mapper.RoomMapper;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class RoomGameAutoStartSchedulerTest {

    @Test
    void 一个异常房间不会阻塞同批次其他到期房间() {
        RoomMapper roomMapper = mock(RoomMapper.class);
        RoomGameAutoStartService service = mock(RoomGameAutoStartService.class);
        when(roomMapper.selectExpiredCharacterSelectingRoomIds(50))
                .thenReturn(List.of(10L, 11L));
        when(service.processExpiredRoom(10L)).thenThrow(new IllegalStateException("测试异常"));

        new RoomGameAutoStartScheduler(roomMapper, service).processExpiredRooms();

        verify(service).processExpiredRoom(10L);
        verify(service).processExpiredRoom(11L);
    }
}
