package com.ariaplume.es.user.service.impl;

import com.ariaplume.es.auth.support.CurrentUserProvider;
import com.ariaplume.es.auth.token.TokenProvider;
import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.game.constant.GameConstants;
import com.ariaplume.es.room.constant.RoomConstants;
import com.ariaplume.es.room.service.ActiveRoomMembershipService;
import com.ariaplume.es.room.vo.ActiveRoomMembershipVO;
import com.ariaplume.es.user.entity.AppUser;
import com.ariaplume.es.user.mapper.AppUserMapper;
import com.ariaplume.es.user.vo.ActiveSessionResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class UserServiceImplActiveSessionTest {

    private final AppUserMapper appUserMapper = mock(AppUserMapper.class);
    private final TokenProvider tokenProvider = mock(TokenProvider.class);
    private final CurrentUserProvider currentUserProvider = mock(CurrentUserProvider.class);
    private final ActiveRoomMembershipService membershipService =
            mock(ActiveRoomMembershipService.class);
    private UserServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new UserServiceImpl(
                appUserMapper,
                tokenProvider,
                currentUserProvider,
                membershipService
        );
    }

    @Test
    void 无归属正常返回NONE() {
        stubUser();
        when(membershipService.findUniqueActiveMembership(1L)).thenReturn(null);

        ActiveSessionResponse response = service.getActiveSession("Bearer token");

        assertEquals("NONE", response.getPhase());
        assertNull(response.getRoomId());
        assertNull(response.getGameId());
    }

    @Test
    void 选角阶段返回服务端截止时间() {
        stubUser();
        LocalDateTime deadline = LocalDateTime.now().plusSeconds(20);
        ActiveRoomMembershipVO membership = membership(RoomConstants.ROOM_STATUS_CHARACTER_SELECTING);
        membership.setCharacterSelectionDeadline(deadline);
        when(membershipService.findUniqueActiveMembership(1L)).thenReturn(membership);

        ActiveSessionResponse response = service.getActiveSession("Bearer token");

        assertEquals("CHARACTER_SELECTING", response.getPhase());
        assertEquals(10L, response.getRoomId());
        assertEquals(deadline, response.getCharacterSelectionDeadline());
        assertNull(response.getGameId());
    }

    @Test
    void 进行中返回当前对局ID() {
        stubUser();
        ActiveRoomMembershipVO membership = membership(RoomConstants.ROOM_STATUS_IN_GAME);
        membership.setGameId(20L);
        membership.setGameStatus(GameConstants.GAME_STATUS_RUNNING);
        membership.setGamePlayerExists(1);
        when(membershipService.findUniqueActiveMembership(1L)).thenReturn(membership);

        ActiveSessionResponse response = service.getActiveSession("Bearer token");

        assertEquals("IN_GAME", response.getPhase());
        assertEquals(10L, response.getRoomId());
        assertEquals(20L, response.getGameId());
    }

    @Test
    void 过期令牌错误不会伪装成NONE() {
        when(currentUserProvider.getCurrentUserId("Bearer expired"))
                .thenThrow(new BusinessException(ErrorCode.AUTH_TOKEN_EXPIRED));

        BusinessException exception = assertThrows(
                BusinessException.class,
                () -> service.getActiveSession("Bearer expired")
        );

        assertEquals(ErrorCode.AUTH_TOKEN_EXPIRED, exception.getErrorCode());
    }

    private void stubUser() {
        when(currentUserProvider.getCurrentUserId("Bearer token")).thenReturn(1L);
        AppUser user = new AppUser();
        user.setId(1L);
        when(appUserMapper.selectById(1L)).thenReturn(user);
    }

    private ActiveRoomMembershipVO membership(String phase) {
        ActiveRoomMembershipVO membership = new ActiveRoomMembershipVO();
        membership.setRoomId(10L);
        membership.setRoomStatus(phase);
        membership.setMemberRole(RoomConstants.MEMBER_ROLE_MEMBER);
        membership.setReadyStatus(RoomConstants.READY_STATUS_READY);
        membership.setSelectedCharacterId(101L);
        return membership;
    }
}
