package com.ariaplume.es.room.service.impl;

import com.ariaplume.es.auth.support.CurrentUserProvider;
import com.ariaplume.es.character.constant.CharacterConstants;
import com.ariaplume.es.character.entity.CharacterConfig;
import com.ariaplume.es.character.mapper.CharacterConfigMapper;
import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.game.mapper.GameSessionMapper;
import com.ariaplume.es.room.constant.RoomConstants;
import com.ariaplume.es.room.dto.SelectCharacterRequest;
import com.ariaplume.es.room.entity.Room;
import com.ariaplume.es.room.entity.RoomMember;
import com.ariaplume.es.room.lifecycle.RoomGameLifecycleService;
import com.ariaplume.es.room.service.ActiveRoomMembershipService;
import com.ariaplume.es.room.mapper.RoomMapper;
import com.ariaplume.es.room.mapper.RoomMemberMapper;
import com.ariaplume.es.room.vo.LeaveRoomResponse;
import com.ariaplume.es.room.vo.SelectCharacterResponse;
import com.ariaplume.es.room.vo.StartCharacterSelectionResponse;
import com.ariaplume.es.room.vo.ActiveRoomMembershipVO;
import com.ariaplume.es.user.entity.AppUser;
import com.ariaplume.es.user.mapper.AppUserMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DuplicateKeyException;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RoomServiceImplRoomFlowTest {

    private static final long ROOM_ID = 10L;
    private static final long OWNER_ID = 1L;
    private static final long MEMBER_ID = 2L;
    private static final String TOKEN = "Bearer test";

    @Mock private RoomMapper roomMapper;
    @Mock private RoomMemberMapper roomMemberMapper;
    @Mock private CurrentUserProvider currentUserProvider;
    @Mock private AppUserMapper appUserMapper;
    @Mock private CharacterConfigMapper characterConfigMapper;
    @Mock private GameSessionMapper gameSessionMapper;
    @Mock private RoomGameLifecycleService roomGameLifecycleService;
    @Mock private ActiveRoomMembershipService activeRoomMembershipService;

    @Mock private com.ariaplume.es.game.engine.turn.EngineSettlement engineSettlement;
    private RoomServiceImpl roomService;

    @BeforeEach
    void setUp() {
        roomService = new RoomServiceImpl(
                roomMapper,
                roomMemberMapper,
                currentUserProvider,
                appUserMapper,
                characterConfigMapper,
                gameSessionMapper,
                roomGameLifecycleService,
                activeRoomMembershipService,
                engineSettlement
        );
    }

    @Test
    void 全部普通成员准备后房主开启带截止时间的角色选择() {
        when(currentUserProvider.getCurrentUserId(TOKEN)).thenReturn(OWNER_ID);
        when(roomMapper.selectByIdForUpdate(ROOM_ID)).thenReturn(room(RoomConstants.ROOM_STATUS_WAITING, null));
        when(roomMemberMapper.selectActiveRoomMembersByRoomId(ROOM_ID)).thenReturn(List.of(
                member(OWNER_ID, false, null),
                member(MEMBER_ID, true, null)
        ));
        when(characterConfigMapper.selectEnabledInitial()).thenReturn(List.of(
                character(101L, "INITIAL_HONG_FANG"),
                character(102L, "INITIAL_YE_LING")
        ));
        when(roomMapper.updateWaitingToCharacterSelecting(ROOM_ID)).thenReturn(1);
        LocalDateTime deadline = LocalDateTime.now().plusSeconds(30);
        when(roomMapper.selectById(ROOM_ID)).thenReturn(room(
                RoomConstants.ROOM_STATUS_CHARACTER_SELECTING,
                deadline
        ));

        StartCharacterSelectionResponse response = roomService.startCharacterSelection(ROOM_ID, TOKEN);

        assertEquals(RoomConstants.ROOM_STATUS_CHARACTER_SELECTING, response.getStatus());
        assertEquals(deadline, response.getCharacterSelectionDeadline());
    }

    @Test
    void 可用初始角色不足时不能进入角色选择() {
        when(currentUserProvider.getCurrentUserId(TOKEN)).thenReturn(OWNER_ID);
        when(roomMapper.selectByIdForUpdate(ROOM_ID)).thenReturn(room(RoomConstants.ROOM_STATUS_WAITING, null));
        when(roomMemberMapper.selectActiveRoomMembersByRoomId(ROOM_ID)).thenReturn(List.of(
                member(OWNER_ID, false, null),
                member(MEMBER_ID, true, null)
        ));
        when(characterConfigMapper.selectEnabledInitial()).thenReturn(List.of(character(101L, "INITIAL_HONG_FANG")));

        BusinessException exception = assertThrows(
                BusinessException.class,
                () -> roomService.startCharacterSelection(ROOM_ID, TOKEN)
        );

        assertEquals(ErrorCode.ROOM_INITIAL_CHARACTERS_NOT_ENOUGH, exception.getErrorCode());
        verify(roomMapper, never()).updateWaitingToCharacterSelecting(ROOM_ID);
    }

    @Test
    void 选角截止后服务端拒绝继续确认角色() {
        when(currentUserProvider.getCurrentUserId(TOKEN)).thenReturn(MEMBER_ID);
        when(roomMapper.selectByIdForUpdate(ROOM_ID)).thenReturn(room(
                RoomConstants.ROOM_STATUS_CHARACTER_SELECTING,
                LocalDateTime.now().minusSeconds(1)
        ));

        SelectCharacterRequest request = new SelectCharacterRequest();
        request.setSelectedCharacterId(101L);
        BusinessException exception = assertThrows(
                BusinessException.class,
                () -> roomService.selectCharacter(ROOM_ID, request, TOKEN)
        );

        assertEquals(ErrorCode.ROOM_CHARACTER_SELECTION_EXPIRED, exception.getErrorCode());
        verify(roomMemberMapper, never()).updateSelectedCharacter(any(), any(), any());
    }

    @Test
    void 数据库唯一约束拦截并发选择同一角色() {
        when(currentUserProvider.getCurrentUserId(TOKEN)).thenReturn(MEMBER_ID);
        when(roomMapper.selectByIdForUpdate(ROOM_ID)).thenReturn(room(
                RoomConstants.ROOM_STATUS_CHARACTER_SELECTING,
                LocalDateTime.now().plusSeconds(20)
        ));
        when(roomMemberMapper.selectByRoomIdAndUserId(ROOM_ID, MEMBER_ID))
                .thenReturn(member(MEMBER_ID, true, null));
        when(characterConfigMapper.selectById(101L)).thenReturn(character(101L, "INITIAL_HONG_FANG"));
        when(roomMemberMapper.countByRoomIdAndSelectedCharacterId(ROOM_ID, 101L, MEMBER_ID))
                .thenReturn(0);
        when(roomMemberMapper.updateSelectedCharacter(ROOM_ID, MEMBER_ID, 101L))
                .thenThrow(new DuplicateKeyException("uk_room_member_character"));

        SelectCharacterRequest request = new SelectCharacterRequest();
        request.setSelectedCharacterId(101L);
        BusinessException exception = assertThrows(
                BusinessException.class,
                () -> roomService.selectCharacter(ROOM_ID, request, TOKEN)
        );

        assertEquals(ErrorCode.ROOM_CHARACTER_DUPLICATED, exception.getErrorCode());
    }

    @Test
    void 选角期普通成员离开导致不足两人时房间回到等待状态() {
        when(currentUserProvider.getCurrentUserId(TOKEN)).thenReturn(MEMBER_ID);
        when(roomMapper.selectByIdForUpdate(ROOM_ID)).thenReturn(room(
                RoomConstants.ROOM_STATUS_CHARACTER_SELECTING,
                LocalDateTime.now().plusSeconds(20)
        ));
        when(roomMemberMapper.selectByRoomIdAndUserId(ROOM_ID, MEMBER_ID))
                .thenReturn(member(MEMBER_ID, true, null));
        when(roomMemberMapper.deleteByRoomIdAndUserId(ROOM_ID, MEMBER_ID)).thenReturn(1);
        when(roomMemberMapper.countActiveMembersByRoomId(ROOM_ID)).thenReturn(1);
        when(roomMapper.resetCharacterSelectingToWaiting(ROOM_ID)).thenReturn(1);

        LeaveRoomResponse response = roomService.leaveRoom(ROOM_ID, TOKEN);

        assertFalse(response.getRoomDeleted());
        verify(roomMapper).resetCharacterSelectingToWaiting(ROOM_ID);
        verify(roomMemberMapper).resetActiveMembersForNextGame(ROOM_ID);
    }

    @Test
    void 房主离开角色选择房间会先删除全部成员再删除房间() {
        when(currentUserProvider.getCurrentUserId(TOKEN)).thenReturn(OWNER_ID);
        when(roomMapper.selectByIdForUpdate(ROOM_ID)).thenReturn(room(
                RoomConstants.ROOM_STATUS_CHARACTER_SELECTING,
                LocalDateTime.now().plusSeconds(20)
        ));
        when(roomMemberMapper.selectByRoomIdAndUserId(ROOM_ID, OWNER_ID))
                .thenReturn(member(OWNER_ID, false, null));
        when(roomMemberMapper.deleteByRoomId(ROOM_ID)).thenReturn(2);
        when(roomMapper.deleteById(ROOM_ID)).thenReturn(1);

        LeaveRoomResponse response = roomService.leaveRoom(ROOM_ID, TOKEN);

        assertTrue(response.getRoomDeleted());
        InOrder order = inOrder(roomMemberMapper, roomMapper);
        order.verify(roomMemberMapper).deleteByRoomId(ROOM_ID);
        order.verify(roomMapper).deleteById(ROOM_ID);
    }

    @Test
    void 已在其他有效房间时不能加入新房间() {
        when(currentUserProvider.getCurrentUserId(TOKEN)).thenReturn(MEMBER_ID);
        AppUser user = new AppUser();
        user.setId(MEMBER_ID);
        when(appUserMapper.selectByIdForUpdate(MEMBER_ID)).thenReturn(user);
        ActiveRoomMembershipVO membership = new ActiveRoomMembershipVO();
        membership.setRoomId(99L);
        membership.setRoomStatus(RoomConstants.ROOM_STATUS_WAITING);
        when(activeRoomMembershipService.findUniqueActiveMembership(MEMBER_ID))
                .thenReturn(membership);
        when(roomMapper.selectByIdForUpdate(ROOM_ID))
                .thenReturn(room(RoomConstants.ROOM_STATUS_WAITING, null));

        BusinessException exception = assertThrows(
                BusinessException.class,
                () -> roomService.joinRoom(ROOM_ID, TOKEN)
        );

        assertEquals(ErrorCode.USER_ALREADY_IN_ACTIVE_ROOM, exception.getErrorCode());
        verify(roomMemberMapper, never()).insert(any());
    }

    @Test
    void 重复加入自己所在的等待房间保持幂等() {
        when(currentUserProvider.getCurrentUserId(TOKEN)).thenReturn(MEMBER_ID);
        AppUser user = new AppUser();
        user.setId(MEMBER_ID);
        user.setNickname("成员");
        when(appUserMapper.selectByIdForUpdate(MEMBER_ID)).thenReturn(user);
        ActiveRoomMembershipVO membership = new ActiveRoomMembershipVO();
        membership.setRoomId(ROOM_ID);
        membership.setRoomStatus(RoomConstants.ROOM_STATUS_WAITING);
        when(activeRoomMembershipService.findUniqueActiveMembership(MEMBER_ID))
                .thenReturn(membership);
        when(roomMapper.selectByIdForUpdate(ROOM_ID))
                .thenReturn(room(RoomConstants.ROOM_STATUS_WAITING, null));
        when(roomMemberMapper.selectByRoomIdAndUserId(ROOM_ID, MEMBER_ID))
                .thenReturn(member(MEMBER_ID, true, 101L));

        var response = roomService.joinRoom(ROOM_ID, TOKEN);

        assertEquals(ROOM_ID, response.getRoomId());
        assertEquals(MEMBER_ID, response.getUserId());
        assertTrue(response.getReady());
        verify(roomMemberMapper, never()).insert(any());
    }

    private Room room(String status, LocalDateTime deadline) {
        Room room = new Room();
        room.setId(ROOM_ID);
        room.setOwnerUserId(OWNER_ID);
        room.setStatus(status);
        room.setMaxPlayers(4);
        room.setCharacterSelectionDeadline(deadline);
        return room;
    }

    private RoomMember member(long userId, boolean ready, Long characterId) {
        RoomMember member = new RoomMember();
        member.setId(userId + 100L);
        member.setRoomId(ROOM_ID);
        member.setUserId(userId);
        member.setMemberRole(userId == OWNER_ID
                ? RoomConstants.MEMBER_ROLE_OWNER
                : RoomConstants.MEMBER_ROLE_MEMBER);
        member.setReadyStatus(ready
                ? RoomConstants.READY_STATUS_READY
                : RoomConstants.READY_STATUS_NOT_READY);
        member.setSelectedCharacterId(characterId);
        return member;
    }

    private CharacterConfig character(long id, String code) {
        CharacterConfig character = new CharacterConfig();
        character.setId(id);
        character.setCode(code);
        character.setName(code);
        character.setCharacterType(CharacterConstants.CHARACTER_TYPE_INITIAL);
        character.setEnabled(CharacterConstants.ENABLED);
        character.setAttrSpeed(3);
        character.setAttrSocial(3);
        return character;
    }
}
