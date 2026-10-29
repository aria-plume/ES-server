package com.ariaplume.es.room.service.impl;

import com.ariaplume.es.auth.support.CurrentUserProvider;
import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.game.constant.GameConstants;
import com.ariaplume.es.game.entity.GameSession;
import com.ariaplume.es.room.dto.CreateRoomRequest;
import com.ariaplume.es.room.dto.SelectCharacterRequest;
import com.ariaplume.es.room.lifecycle.RoomGameLifecycleService;
import com.ariaplume.es.room.mapper.RoomMapper;
import com.ariaplume.es.room.mapper.RoomMemberMapper;
import com.ariaplume.es.room.service.RoomService;
import com.ariaplume.es.room.service.ActiveRoomMembershipService;
import com.ariaplume.es.room.vo.ActiveRoomMembershipVO;
import com.ariaplume.es.room.vo.*;
import com.ariaplume.es.room.entity.RoomMember;
import com.ariaplume.es.user.entity.AppUser;
import com.ariaplume.es.user.mapper.AppUserMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.ariaplume.es.room.constant.RoomConstants;
import com.ariaplume.es.room.entity.Room;
import com.ariaplume.es.room.vo.LeaveRoomResponse;
import com.ariaplume.es.room.vo.ReadyRoomResponse;
import com.ariaplume.es.common.page.PageResponse;
import com.ariaplume.es.character.entity.CharacterConfig;
import com.ariaplume.es.character.mapper.CharacterConfigMapper;
import com.ariaplume.es.character.constant.CharacterConstants;
import com.ariaplume.es.game.mapper.GameSessionMapper;

import java.util.*;
import java.time.LocalDateTime;

@Service
public class RoomServiceImpl implements RoomService {
    @org.springframework.beans.factory.annotation.Autowired
    private com.ariaplume.es.game.engine.turn.EngineSettlement engineSettlement;

    private static final int DEFAULT_MAX_PLAYERS = 4;
    private static final int MIN_PLAYERS = 2;
    private static final int MAX_PLAYERS = 6;
    private static final int DEFAULT_PAGE = 1;
    private static final int DEFAULT_PAGE_SIZE = 20;
    private static final int MAX_PAGE_SIZE = 100;


    private final RoomMapper roomMapper;
    private final RoomMemberMapper roomMemberMapper;
    private final CurrentUserProvider currentUserProvider;
    private final AppUserMapper appUserMapper;
    private final CharacterConfigMapper characterConfigMapper;
    private final GameSessionMapper gameSessionMapper;
    private final RoomGameLifecycleService roomGameLifecycleService;
    private final ActiveRoomMembershipService activeRoomMembershipService;


    public RoomServiceImpl(RoomMapper roomMapper,
                           RoomMemberMapper roomMemberMapper,
                           CurrentUserProvider currentUserProvider,
                           AppUserMapper appUserMapper,
                           CharacterConfigMapper characterConfigMapper,
                           GameSessionMapper gameSessionMapper,
                           RoomGameLifecycleService roomGameLifecycleService,
                           ActiveRoomMembershipService activeRoomMembershipService) {
        this.roomMapper = roomMapper;
        this.roomMemberMapper = roomMemberMapper;
        this.currentUserProvider = currentUserProvider;
        this.appUserMapper = appUserMapper;
        this.characterConfigMapper = characterConfigMapper;
        this.gameSessionMapper = gameSessionMapper;
        this.roomGameLifecycleService = roomGameLifecycleService;
        this.activeRoomMembershipService = activeRoomMembershipService;
    }

    @Override
    @Transactional
    public CreateRoomResponse createRoom(CreateRoomRequest request, String authorizationHeader) {
        Long currentUserId = currentUserProvider.getCurrentUserId(authorizationHeader);
        if (appUserMapper.selectByIdForUpdate(currentUserId) == null) {
            throw new BusinessException(ErrorCode.USER_NOT_FOUND);
        }
        if (activeRoomMembershipService.findUniqueActiveMembership(currentUserId) != null) {
            throw new BusinessException(ErrorCode.USER_ALREADY_IN_ACTIVE_ROOM);
        }

        Integer maxPlayers = resolveMaxPlayers(request.getMaxPlayers());

        Room room = new Room();
        room.setRoomName(request.getRoomName());
        room.setOwnerUserId(currentUserId);
        room.setStatus(RoomConstants.ROOM_STATUS_WAITING);
        room.setMaxPlayers(maxPlayers);
        room.setCurrentGameId(null);

        roomMapper.insert(room);

        RoomMember ownerMember = new RoomMember();
        ownerMember.setRoomId(room.getId());
        ownerMember.setUserId(currentUserId);
        ownerMember.setSeatNo(1);
        ownerMember.setMemberRole(RoomConstants.MEMBER_ROLE_OWNER);
        ownerMember.setReadyStatus(RoomConstants.READY_STATUS_NOT_READY);
        ownerMember.setSelectedCharacterId(null);
        ownerMember.setLeftAt(null);

        roomMemberMapper.insert(ownerMember);

        Room savedRoom = roomMapper.selectById(room.getId());

        return new CreateRoomResponse(
                savedRoom.getId(),
                savedRoom.getRoomName(),
                savedRoom.getOwnerUserId(),
                savedRoom.getStatus(),
                savedRoom.getMaxPlayers(),
                1,
                savedRoom.getCreatedAt()
        );
    }

    @Override
    @Transactional
    public JoinRoomResponse joinRoom(Long roomId, String authorizationHeader) {
        Long currentUserId = currentUserProvider.getCurrentUserId(authorizationHeader);
        AppUser currentUser = appUserMapper.selectByIdForUpdate(currentUserId);
        if (currentUser == null) {
            throw new BusinessException(ErrorCode.USER_NOT_FOUND);
        }
        ActiveRoomMembershipVO activeMembership =
                activeRoomMembershipService.findUniqueActiveMembership(currentUserId);

        Room room = roomMapper.selectByIdForUpdate(roomId);

        if (room == null) {
            throw new BusinessException(ErrorCode.ROOM_NOT_FOUND);
        }

        if (!RoomConstants.ROOM_STATUS_WAITING.equals(room.getStatus())) {
            throw new BusinessException(ErrorCode.ROOM_NOT_WAITING);
        }

        RoomMember existingMember = roomMemberMapper.selectByRoomIdAndUserId(roomId, currentUserId);

        if (existingMember != null) {
            return new JoinRoomResponse(
                    existingMember.getId(),
                    existingMember.getRoomId(),
                    existingMember.getUserId(),
                    currentUser.getNickname(),
                    RoomConstants.READY_STATUS_READY.equals(existingMember.getReadyStatus()),
                    existingMember.getSelectedCharacterId()
            );
        }

        if (activeMembership != null) {
            throw new BusinessException(ErrorCode.USER_ALREADY_IN_ACTIVE_ROOM);
        }

        int currentPlayers = roomMemberMapper.countActiveMembersByRoomId(roomId);

        if (currentPlayers >= room.getMaxPlayers()) {
            throw new BusinessException(ErrorCode.ROOM_FULL);
        }

        Integer seatNo = findAvailableSeatNo(roomId, room.getMaxPlayers());

        RoomMember roomMember = new RoomMember();
        roomMember.setRoomId(roomId);
        roomMember.setUserId(currentUserId);
        roomMember.setSeatNo(seatNo);
        roomMember.setMemberRole(RoomConstants.MEMBER_ROLE_MEMBER);
        roomMember.setReadyStatus(RoomConstants.READY_STATUS_NOT_READY);
        roomMember.setSelectedCharacterId(null);
        roomMember.setLeftAt(null);

        roomMemberMapper.insert(roomMember);

        return new JoinRoomResponse(
                roomMember.getId(),
                roomMember.getRoomId(),
                roomMember.getUserId(),
                currentUser.getNickname(),
                false,
                roomMember.getSelectedCharacterId()
        );
    }

    private Integer resolveMaxPlayers(Integer maxPlayers) {
        if (maxPlayers == null) {
            return DEFAULT_MAX_PLAYERS;
        }

        if (maxPlayers < MIN_PLAYERS || maxPlayers > MAX_PLAYERS) {
            throw new BusinessException(
                    ErrorCode.PARAM_INVALID,
                    "房间人数必须在 2 到 6 之间"
            );
        }

        return maxPlayers;
    }

    private Integer resolvePage(Integer page) {
        if (page == null || page < 1) {
            return DEFAULT_PAGE;
        }
        return page;
    }

    private Integer resolvePageSize(Integer pageSize) {
        if (pageSize == null || pageSize < 1) {
            return DEFAULT_PAGE_SIZE;
        }

        if (pageSize > MAX_PAGE_SIZE) {
            return MAX_PAGE_SIZE;
        }

        return pageSize;
    }

    @Override
    public PageResponse<RoomListItemVO> listRooms(String status, Integer page, Integer pageSize) {
        Integer resolvedPage = resolvePage(page);
        Integer resolvedPageSize = resolvePageSize(pageSize);
        Integer offset = (resolvedPage - 1) * resolvedPageSize;

        List<RoomListItemVO> records = roomMapper.selectRoomList(
                status,
                offset,
                resolvedPageSize
        );

        Long total = roomMapper.countRoomList(status);

        return new PageResponse<>(
                records,
                resolvedPage,
                resolvedPageSize,
                total
        );
    }

    @Override
    public RoomDetailResponse getRoomDetail(Long roomId) {
        RoomDetailResponse roomDetail = roomMapper.selectRoomDetailBase(roomId);

        if (roomDetail == null) {
            throw new BusinessException(ErrorCode.ROOM_NOT_FOUND);
        }

        List<RoomMemberVO> members = roomMemberMapper.selectActiveMembersByRoomId(roomId);
        roomDetail.setMembers(members);

        return roomDetail;
    }

    private Integer findAvailableSeatNo(Long roomId, Integer maxPlayers) {
        List<Integer> occupiedSeatNos = roomMemberMapper.selectActiveSeatNosByRoomId(roomId);
        Set<Integer> occupiedSeatNoSet = new HashSet<>(occupiedSeatNos);

        for (int seatNo = 1; seatNo <= maxPlayers; seatNo++) {
            if (!occupiedSeatNoSet.contains(seatNo)) {
                return seatNo;
            }
        }

        throw new BusinessException(ErrorCode.ROOM_FULL);
    }


    //离开房间方法
    @Override
    @Transactional
    public LeaveRoomResponse leaveRoom(Long roomId, String authorizationHeader) {
        Long currentUserId = currentUserProvider.getCurrentUserId(authorizationHeader);

        Room room = roomMapper.selectByIdForUpdate(roomId);

        if (room == null) {
            throw new BusinessException(ErrorCode.ROOM_NOT_FOUND);
        }

        if (!RoomConstants.ROOM_STATUS_WAITING.equals(room.getStatus())
                && !RoomConstants.ROOM_STATUS_CHARACTER_SELECTING.equals(room.getStatus())) {
            throw new BusinessException(ErrorCode.ROOM_NOT_WAITING);
        }

        RoomMember currentMember = roomMemberMapper.selectByRoomIdAndUserId(roomId, currentUserId);

        if (currentMember == null) {
            throw new BusinessException(ErrorCode.ROOM_MEMBER_NOT_FOUND);
        }

        boolean isOwner = room.getOwnerUserId().equals(currentUserId);

        if (!isOwner) {
            int deletedRows = roomMemberMapper.deleteByRoomIdAndUserId(roomId, currentUserId);
            if (deletedRows != 1) {
                throw new BusinessException(ErrorCode.ROOM_MEMBER_NOT_FOUND);
            }
            if (RoomConstants.ROOM_STATUS_CHARACTER_SELECTING.equals(room.getStatus())
                    && roomMemberMapper.countActiveMembersByRoomId(roomId) < 2) {
                int resetRows = roomMapper.resetCharacterSelectingToWaiting(roomId);
                if (resetRows != 1) {
                    throw new BusinessException(ErrorCode.ROOM_STATE_CONFLICT);
                }
                roomMemberMapper.resetActiveMembersForNextGame(roomId);
            }
            return new LeaveRoomResponse(roomId, currentUserId, false);
        }

        if (room.getCurrentGameId() != null) {
            throw new BusinessException(ErrorCode.ROOM_STATE_CONFLICT);
        }

        deleteWaitingRoom(roomId);
        return new LeaveRoomResponse(roomId, currentUserId, true);
    }

    private void deleteWaitingRoom(Long roomId) {
        int deletedMemberRows = roomMemberMapper.deleteByRoomId(roomId);
        if (deletedMemberRows < 1) {
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "删除房间成员失败，房间未删除");
        }

        int deletedRoomRows = roomMapper.deleteById(roomId);
        if (deletedRoomRows != 1) {
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "删除房间失败");
        }
    }

    // 房主主动终止正在进行的对局，给真实测试兜底使用。
    @Override
    @Transactional
    public FinishRoomGameResponse finishRoomGame(Long roomId, String authorizationHeader) {
        Long currentUserId = currentUserProvider.getCurrentUserId(authorizationHeader);
        Long locatedGameId=null;
        if(engineSettlement!=null) {
            // 普通读取仅定位；真正写入按对局→房间锁定，和结算回房保持一致。
            Room locator=roomMapper.selectById(roomId);
            if(locator!=null && locator.getCurrentGameId()!=null){locatedGameId=locator.getCurrentGameId();gameSessionMapper.selectByIdForUpdate(locatedGameId);}
        }
        Room room = roomMapper.selectByIdForUpdate(roomId);
        if (room == null) {
            throw new BusinessException(ErrorCode.ROOM_NOT_FOUND);
        }
        if (!currentUserId.equals(room.getOwnerUserId())) {
            throw new BusinessException(ErrorCode.AUTH_PERMISSION_DENIED, "只有房主可以结束对局");
        }
        if (!RoomConstants.ROOM_STATUS_IN_GAME.equals(room.getStatus()) || room.getCurrentGameId() == null) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "当前房间没有正在进行的对局");
        }
        if(engineSettlement!=null && !java.util.Objects.equals(locatedGameId,room.getCurrentGameId()))throw new BusinessException(ErrorCode.ROOM_STATE_CONFLICT,"当前对局已变化，请刷新后重试");

        GameSession gameSession = gameSessionMapper.selectById(room.getCurrentGameId());
        if (gameSession == null) {
            throw new BusinessException(ErrorCode.GAME_NOT_FOUND);
        }

        if (GameConstants.GAME_STATUS_RUNNING.equals(gameSession.getStatus())) {
            if(engineSettlement!=null) {
                engineSettlement.abort(gameSession.getId(),currentUserId);
            } else {
            int finishedRows = gameSessionMapper.finishGame(gameSession.getId(), null);
            if (finishedRows != 1) {
                throw new BusinessException(ErrorCode.ROOM_STATE_CONFLICT);
            }
            }
        }
        roomGameLifecycleService.resetRoomAfterGame(gameSession.getId());

        return new FinishRoomGameResponse(
                roomId,
                gameSession.getId(),
                currentUserId,
                RoomConstants.ROOM_STATUS_WAITING,
                GameConstants.GAME_STATUS_FINISHED,
                "房主已结束本局游戏，房间已恢复为等待状态。"
        );
    }

    // 普通成员准备，房主不参与准备检查。
    @Override
    @Transactional
    public ReadyRoomResponse readyRoom(Long roomId, String authorizationHeader) {
        Long currentUserId = currentUserProvider.getCurrentUserId(authorizationHeader);

        Room room = roomMapper.selectById(roomId);

        if (room == null) {
            throw new BusinessException(ErrorCode.ROOM_NOT_FOUND);
        }

        if (!RoomConstants.ROOM_STATUS_WAITING.equals(room.getStatus())) {
            throw new BusinessException(ErrorCode.ROOM_NOT_WAITING);
        }

        RoomMember currentMember = roomMemberMapper.selectByRoomIdAndUserId(roomId, currentUserId);

        if (currentMember == null) {
            throw new BusinessException(ErrorCode.ROOM_MEMBER_NOT_FOUND);
        }

        if (room.getOwnerUserId().equals(currentUserId)) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "房主不需要准备");
        }

        int updatedRows = roomMemberMapper.updateReadyStatus(
                roomId,
                currentUserId,
                RoomConstants.READY_STATUS_READY
        );
        if (updatedRows != 1) {
            throw new BusinessException(ErrorCode.ROOM_MEMBER_NOT_FOUND);
        }

        return new ReadyRoomResponse(roomId, currentUserId, true);
    }

    //取消准备
    @Override
    @Transactional
    public UnreadyRoomResponse unreadyRoom(Long roomId, String authorizationHeader) {
        Long currentUserId = currentUserProvider.getCurrentUserId(authorizationHeader);

        Room room = roomMapper.selectById(roomId);

        if (room == null) {
            throw new BusinessException(ErrorCode.ROOM_NOT_FOUND);
        }

        if (!RoomConstants.ROOM_STATUS_WAITING.equals(room.getStatus())) {
            throw new BusinessException(ErrorCode.ROOM_NOT_WAITING);
        }

        RoomMember currentMember = roomMemberMapper.selectByRoomIdAndUserId(roomId, currentUserId);

        if (currentMember == null) {
            throw new BusinessException(ErrorCode.ROOM_MEMBER_NOT_FOUND);
        }

        if (room.getOwnerUserId().equals(currentUserId)) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "房主不需要取消准备");
        }

        int updatedRows = roomMemberMapper.updateReadyStatus(
                roomId,
                currentUserId,
                RoomConstants.READY_STATUS_NOT_READY
        );
        if (updatedRows != 1) {
            throw new BusinessException(ErrorCode.ROOM_MEMBER_NOT_FOUND);
        }

        return new UnreadyRoomResponse(roomId, currentUserId, false);
    }

    @Override
    @Transactional
    public StartCharacterSelectionResponse startCharacterSelection(Long roomId,
                                                                    String authorizationHeader) {
        Long currentUserId = currentUserProvider.getCurrentUserId(authorizationHeader);
        Room room = roomMapper.selectByIdForUpdate(roomId);
        if (room == null) {
            throw new BusinessException(ErrorCode.ROOM_NOT_FOUND);
        }
        if (!room.getOwnerUserId().equals(currentUserId)) {
            throw new BusinessException(ErrorCode.AUTH_PERMISSION_DENIED, "只有房主可以开启角色选择");
        }
        if (!RoomConstants.ROOM_STATUS_WAITING.equals(room.getStatus()) || room.getCurrentGameId() != null) {
            throw new BusinessException(ErrorCode.ROOM_STATE_CONFLICT);
        }

        List<RoomMember> members = roomMemberMapper.selectActiveRoomMembersByRoomId(roomId);
        if (members.size() < 2) {
            throw new BusinessException(ErrorCode.ROOM_PLAYERS_NOT_ENOUGH);
        }
        if (characterConfigMapper.selectEnabledInitial().stream().filter(c -> com.ariaplume.es.game.engine.EngineAdmission.CHARACTERS.contains(c.getCode())).count() < members.size()) {
            throw new BusinessException(ErrorCode.ROOM_INITIAL_CHARACTERS_NOT_ENOUGH);
        }
        for (RoomMember member : members) {
            if (!member.getUserId().equals(room.getOwnerUserId())
                    && !RoomConstants.READY_STATUS_READY.equals(member.getReadyStatus())) {
                throw new BusinessException(ErrorCode.ROOM_MEMBER_NOT_READY);
            }
        }

        int updatedRows = roomMapper.updateWaitingToCharacterSelecting(roomId);
        if (updatedRows != 1) {
            throw new BusinessException(ErrorCode.ROOM_STATE_CONFLICT);
        }
        Room selectingRoom = roomMapper.selectById(roomId);
        return new StartCharacterSelectionResponse(
                roomId,
                RoomConstants.ROOM_STATUS_CHARACTER_SELECTING,
                selectingRoom.getCharacterSelectionDeadline()
        );
    }

    @Override
    @Transactional
    public SelectCharacterResponse selectCharacter(Long roomId,
                                                   SelectCharacterRequest request,
                                                   String authorizationHeader) {
        Long currentUserId = currentUserProvider.getCurrentUserId(authorizationHeader);
        Room room = roomMapper.selectByIdForUpdate(roomId);
        if (room == null) {
            throw new BusinessException(ErrorCode.ROOM_NOT_FOUND);
        }
        if (!RoomConstants.ROOM_STATUS_CHARACTER_SELECTING.equals(room.getStatus())) {
            throw new BusinessException(ErrorCode.ROOM_STATE_CONFLICT);
        }
        if (room.getCharacterSelectionDeadline() == null
                || !room.getCharacterSelectionDeadline().isAfter(LocalDateTime.now())) {
            throw new BusinessException(ErrorCode.ROOM_CHARACTER_SELECTION_EXPIRED);
        }

        RoomMember currentMember = roomMemberMapper.selectByRoomIdAndUserId(roomId, currentUserId);
        if (currentMember == null) {
            throw new BusinessException(ErrorCode.ROOM_MEMBER_NOT_FOUND);
        }

        CharacterConfig characterConfig = getAvailableInitialCharacter(request.getSelectedCharacterId());
        int duplicatedCount = roomMemberMapper.countByRoomIdAndSelectedCharacterId(
                roomId,
                request.getSelectedCharacterId(),
                currentUserId
        );
        if (duplicatedCount > 0) {
            throw new BusinessException(ErrorCode.ROOM_CHARACTER_DUPLICATED);
        }

        try {
            int updatedRows = roomMemberMapper.updateSelectedCharacter(
                    roomId,
                    currentUserId,
                    request.getSelectedCharacterId()
            );
            if (updatedRows != 1) {
                throw new BusinessException(ErrorCode.ROOM_MEMBER_NOT_FOUND);
            }
        } catch (DuplicateKeyException exception) {
            throw new BusinessException(ErrorCode.ROOM_CHARACTER_DUPLICATED);
        }

        return new SelectCharacterResponse(
                roomId,
                currentUserId,
                characterConfig.getId(),
                characterConfig.getCode(),
                characterConfig.getName()
        );
    }

    private CharacterConfig getAvailableInitialCharacter(Long characterId) {
        CharacterConfig characterConfig = characterConfigMapper.selectById(characterId);
        if (characterConfig == null) {
            throw new BusinessException(ErrorCode.CHARACTER_NOT_FOUND);
        }
        if (!CharacterConstants.ENABLED.equals(characterConfig.getEnabled())) {
            throw new BusinessException(ErrorCode.CHARACTER_DISABLED);
        }
        if (!CharacterConstants.CHARACTER_TYPE_INITIAL.equals(characterConfig.getCharacterType())) {
            throw new BusinessException(ErrorCode.CHARACTER_NOT_INITIAL);
        }
        if(!com.ariaplume.es.game.engine.EngineAdmission.CHARACTERS.contains(characterConfig.getCode()))throw new BusinessException(ErrorCode.GAME_RESOURCE_NOT_ADMITTED,"角色尚未迁入本批引擎");
        return characterConfig;
    }
}
