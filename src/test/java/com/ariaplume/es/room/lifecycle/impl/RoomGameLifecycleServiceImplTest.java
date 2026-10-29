package com.ariaplume.es.room.lifecycle.impl;

import com.ariaplume.es.room.constant.RoomConstants;
import com.ariaplume.es.room.entity.Room;
import com.ariaplume.es.room.mapper.RoomMapper;
import com.ariaplume.es.room.mapper.RoomMemberMapper;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class RoomGameLifecycleServiceImplTest {

    @Test
    void 结算后房间回到等待并重置全部活跃成员() {
        RoomMapper roomMapper = mock(RoomMapper.class);
        RoomMemberMapper memberMapper = mock(RoomMemberMapper.class);
        Room room = new Room();
        room.setId(10L);
        room.setStatus(RoomConstants.ROOM_STATUS_IN_GAME);
        room.setCurrentGameId(20L);
        when(roomMapper.selectByCurrentGameId(20L)).thenReturn(room);
        when(roomMapper.resetInGameToWaiting(10L, 20L)).thenReturn(1);
        RoomGameLifecycleServiceImpl service = new RoomGameLifecycleServiceImpl(roomMapper, memberMapper);

        assertTrue(service.resetRoomAfterGame(20L));

        verify(roomMapper).resetInGameToWaiting(10L, 20L);
        verify(memberMapper).resetActiveMembersForNextGame(10L);
    }

    @Test
    void 旧对局迟到结算不会重置已经复用的房间() {
        RoomMapper roomMapper = mock(RoomMapper.class);
        RoomMemberMapper memberMapper = mock(RoomMemberMapper.class);
        when(roomMapper.selectByCurrentGameId(20L)).thenReturn(null);
        RoomGameLifecycleServiceImpl service = new RoomGameLifecycleServiceImpl(roomMapper, memberMapper);

        assertFalse(service.resetRoomAfterGame(20L));

        verify(memberMapper, never()).resetActiveMembersForNextGame(10L);
    }
}
