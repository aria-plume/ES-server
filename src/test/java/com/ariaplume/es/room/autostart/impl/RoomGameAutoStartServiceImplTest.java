package com.ariaplume.es.room.autostart.impl;

import com.ariaplume.es.character.constant.CharacterConstants;
import com.ariaplume.es.character.entity.CharacterConfig;
import com.ariaplume.es.character.mapper.CharacterConfigMapper;
import com.ariaplume.es.character.service.CharacterSkillService;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.game.entity.GameSession;
import com.ariaplume.es.game.mapper.GamePlayerMapper;
import com.ariaplume.es.game.mapper.GameSessionMapper;
import com.ariaplume.es.investigation.service.InvestigationCardDeckService;
import com.ariaplume.es.map.entity.MapCell;
import com.ariaplume.es.map.mapper.MapCellMapper;
import com.ariaplume.es.room.constant.RoomConstants;
import com.ariaplume.es.room.entity.Room;
import com.ariaplume.es.room.entity.RoomMember;
import com.ariaplume.es.room.mapper.RoomMapper;
import com.ariaplume.es.room.mapper.RoomMemberMapper;
import com.ariaplume.es.shop.mapper.GameItemCardMapper;
import com.ariaplume.es.shop.mapper.ItemConfigMapper;
import com.ariaplume.es.shop.mapper.ShopShelfMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RoomGameAutoStartServiceImplTest {

    private static final long ROOM_ID = 10L;

    @Mock private RoomMapper roomMapper;
    @Mock private RoomMemberMapper roomMemberMapper;
    @Mock private CharacterConfigMapper characterConfigMapper;
    @Mock private GameSessionMapper gameSessionMapper;
    @Mock private GamePlayerMapper gamePlayerMapper;
    @Mock private GameItemCardMapper gameItemCardMapper;
    @Mock private ItemConfigMapper itemConfigMapper;
    @Mock private ShopShelfMapper shopShelfMapper;
    @Mock private MapCellMapper mapCellMapper;
    @Mock private InvestigationCardDeckService investigationCardDeckService;
    @Mock private CharacterSkillService characterSkillService;

    private RoomGameAutoStartServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new RoomGameAutoStartServiceImpl(
                roomMapper,
                roomMemberMapper,
                characterConfigMapper,
                gameSessionMapper,
                gamePlayerMapper,
                gameItemCardMapper,
                itemConfigMapper,
                shopShelfMapper,
                mapCellMapper,
                investigationCardDeckService,
                characterSkillService
        );
    }

    @Test
    void 到期后保留玩家已选角色并为未选玩家分配剩余角色() {
        RoomMember owner = member(1L, 101L);
        RoomMember member = member(2L, null);
        CharacterConfig twilight = character(101L);
        CharacterConfig rainbow = character(102L);
        when(roomMapper.selectByIdForUpdate(ROOM_ID)).thenReturn(expiredRoom());
        when(roomMemberMapper.selectActiveRoomMembersByRoomId(ROOM_ID))
                .thenReturn(List.of(owner, member));
        when(characterConfigMapper.selectEnabledInitial()).thenReturn(List.of(twilight, rainbow));
        when(roomMemberMapper.updateSelectedCharacter(ROOM_ID, 2L, 102L)).thenReturn(1);
        when(gameSessionMapper.insert(any(GameSession.class))).thenAnswer(invocation -> {
            invocation.<GameSession>getArgument(0).setId(500L);
            return 1;
        });
        MapCell startCell = new MapCell();
        startCell.setId(88L);
        when(mapCellMapper.selectFirstByMapAndTag(1L, "START")).thenReturn(startCell);
        when(mapCellMapper.selectByMapId(1L)).thenReturn(List.of());
        when(gamePlayerMapper.insert(any(GamePlayer.class))).thenReturn(1);
        when(roomMapper.updateCharacterSelectingToInGame(ROOM_ID, 500L)).thenReturn(1);

        Long gameId = service.processExpiredRoom(ROOM_ID);

        assertEquals(500L, gameId);
        assertEquals(102L, member.getSelectedCharacterId());
        verify(gamePlayerMapper, times(2)).insert(any(GamePlayer.class));
        ArgumentCaptor<GamePlayer> captor = ArgumentCaptor.forClass(GamePlayer.class);
        verify(gamePlayerMapper, times(2)).insert(captor.capture());
        assertEquals(2, captor.getAllValues().stream().map(GamePlayer::getUserId).distinct().count());
    }

    @Test
    void 重复扫描已经开始的房间不会创建第二局() {
        Room room = expiredRoom();
        room.setStatus(RoomConstants.ROOM_STATUS_IN_GAME);
        room.setCurrentGameId(500L);
        when(roomMapper.selectByIdForUpdate(ROOM_ID)).thenReturn(room);

        assertNull(service.processExpiredRoom(ROOM_ID));

        verify(gameSessionMapper, never()).insert(any());
        verify(gamePlayerMapper, never()).insert(any());
    }

    @Test
    void 到期时不足两人则回到等待状态并清理选角数据() {
        when(roomMapper.selectByIdForUpdate(ROOM_ID)).thenReturn(expiredRoom());
        when(roomMemberMapper.selectActiveRoomMembersByRoomId(ROOM_ID))
                .thenReturn(List.of(member(1L, 101L)));
        when(roomMapper.resetCharacterSelectingToWaiting(ROOM_ID)).thenReturn(1);

        assertNull(service.processExpiredRoom(ROOM_ID));

        verify(roomMapper).resetCharacterSelectingToWaiting(ROOM_ID);
        verify(roomMemberMapper).resetActiveMembersForNextGame(ROOM_ID);
        verify(gameSessionMapper, never()).insert(any());
    }

    @Test
    void 创建玩家失败时不会把房间更新为游戏中() {
        RoomMember owner = member(1L, 101L);
        RoomMember member = member(2L, 102L);
        when(roomMapper.selectByIdForUpdate(ROOM_ID)).thenReturn(expiredRoom());
        when(roomMemberMapper.selectActiveRoomMembersByRoomId(ROOM_ID))
                .thenReturn(List.of(owner, member));
        when(characterConfigMapper.selectEnabledInitial())
                .thenReturn(List.of(character(101L), character(102L)));
        when(gameSessionMapper.insert(any(GameSession.class))).thenAnswer(invocation -> {
            invocation.<GameSession>getArgument(0).setId(500L);
            return 1;
        });
        MapCell startCell = new MapCell();
        startCell.setId(88L);
        when(mapCellMapper.selectFirstByMapAndTag(1L, "START")).thenReturn(startCell);
        when(mapCellMapper.selectByMapId(1L)).thenReturn(List.of());
        when(gamePlayerMapper.insert(any(GamePlayer.class)))
                .thenThrow(new BusinessException(com.ariaplume.es.common.enums.ErrorCode.SYSTEM_ERROR));

        assertThrows(BusinessException.class, () -> service.processExpiredRoom(ROOM_ID));

        verify(roomMapper, never()).updateCharacterSelectingToInGame(any(), any());
    }

    private Room expiredRoom() {
        Room room = new Room();
        room.setId(ROOM_ID);
        room.setOwnerUserId(1L);
        room.setStatus(RoomConstants.ROOM_STATUS_CHARACTER_SELECTING);
        room.setCharacterSelectionDeadline(LocalDateTime.now().minusSeconds(1));
        return room;
    }

    private RoomMember member(long userId, Long characterId) {
        RoomMember member = new RoomMember();
        member.setRoomId(ROOM_ID);
        member.setUserId(userId);
        member.setSelectedCharacterId(characterId);
        return member;
    }

    private CharacterConfig character(long id) {
        CharacterConfig character = new CharacterConfig();
        character.setId(id);
        character.setCode("C" + id);
        character.setName("角色" + id);
        character.setCharacterType(CharacterConstants.CHARACTER_TYPE_INITIAL);
        character.setEnabled(CharacterConstants.ENABLED);
        character.setAttrSpeed(3);
        character.setAttrSocial(3);
        return character;
    }
}
