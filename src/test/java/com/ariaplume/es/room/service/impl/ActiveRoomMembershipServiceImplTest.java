package com.ariaplume.es.room.service.impl;

import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.game.constant.GameConstants;
import com.ariaplume.es.room.constant.RoomConstants;
import com.ariaplume.es.room.mapper.RoomMapper;
import com.ariaplume.es.room.vo.ActiveRoomMembershipVO;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ActiveRoomMembershipServiceImplTest {

    private final RoomMapper roomMapper = mock(RoomMapper.class);
    private final ActiveRoomMembershipServiceImpl service =
            new ActiveRoomMembershipServiceImpl(roomMapper);

    @Test
    void 没有有效归属时返回空() {
        when(roomMapper.selectActiveMembershipsByUserId(1L)).thenReturn(List.of());

        assertNull(service.findUniqueActiveMembership(1L));
    }

    @Test
    void 等待和选角状态可以恢复() {
        ActiveRoomMembershipVO waiting = membership(RoomConstants.ROOM_STATUS_WAITING);
        when(roomMapper.selectActiveMembershipsByUserId(1L)).thenReturn(List.of(waiting));
        assertSame(waiting, service.findUniqueActiveMembership(1L));

        ActiveRoomMembershipVO selecting = membership(RoomConstants.ROOM_STATUS_CHARACTER_SELECTING);
        selecting.setCharacterSelectionDeadline(LocalDateTime.now().plusSeconds(10));
        when(roomMapper.selectActiveMembershipsByUserId(1L)).thenReturn(List.of(selecting));
        assertSame(selecting, service.findUniqueActiveMembership(1L));
    }

    @Test
    void 游戏中归属必须对应运行对局和玩家记录() {
        ActiveRoomMembershipVO invalid = membership(RoomConstants.ROOM_STATUS_IN_GAME);
        invalid.setGameId(10L);
        invalid.setGameStatus(GameConstants.GAME_STATUS_RUNNING);
        invalid.setGamePlayerExists(0);
        when(roomMapper.selectActiveMembershipsByUserId(1L)).thenReturn(List.of(invalid));

        BusinessException exception = assertThrows(
                BusinessException.class,
                () -> service.findUniqueActiveMembership(1L)
        );

        assertEquals(ErrorCode.ACTIVE_SESSION_DATA_CONFLICT, exception.getErrorCode());
    }

    @Test
    void 多个有效归属不会随意返回第一条() {
        when(roomMapper.selectActiveMembershipsByUserId(1L)).thenReturn(List.of(
                membership(RoomConstants.ROOM_STATUS_WAITING),
                membership(RoomConstants.ROOM_STATUS_WAITING)
        ));

        BusinessException exception = assertThrows(
                BusinessException.class,
                () -> service.findUniqueActiveMembership(1L)
        );

        assertEquals(ErrorCode.ACTIVE_SESSION_DATA_CONFLICT, exception.getErrorCode());
    }

    @Test
    void 等待房间异常保留当前对局ID时明确报错() {
        ActiveRoomMembershipVO invalid = membership(RoomConstants.ROOM_STATUS_WAITING);
        invalid.setGameId(20L);
        when(roomMapper.selectActiveMembershipsByUserId(1L)).thenReturn(List.of(invalid));

        BusinessException exception = assertThrows(
                BusinessException.class,
                () -> service.findUniqueActiveMembership(1L)
        );

        assertEquals(ErrorCode.ACTIVE_SESSION_DATA_CONFLICT, exception.getErrorCode());
    }

    private ActiveRoomMembershipVO membership(String status) {
        ActiveRoomMembershipVO membership = new ActiveRoomMembershipVO();
        membership.setRoomId(10L);
        membership.setRoomStatus(status);
        membership.setMemberRole(RoomConstants.MEMBER_ROLE_MEMBER);
        membership.setReadyStatus(RoomConstants.READY_STATUS_READY);
        return membership;
    }
}
