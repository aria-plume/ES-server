package com.ariaplume.es.user.service.impl;

import com.ariaplume.es.auth.support.CurrentUserProvider;
import com.ariaplume.es.auth.token.TokenProvider;
import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.user.entity.AppUser;
import com.ariaplume.es.user.mapper.AppUserMapper;
import com.ariaplume.es.user.service.UserService;
import com.ariaplume.es.user.vo.CurrentUserResponse;
import com.ariaplume.es.user.vo.ActiveSessionResponse;
import com.ariaplume.es.room.constant.RoomConstants;
import com.ariaplume.es.room.service.ActiveRoomMembershipService;
import com.ariaplume.es.room.vo.ActiveRoomMembershipVO;
import org.springframework.stereotype.Service;

@Service
public class UserServiceImpl implements UserService {

    private final AppUserMapper appUserMapper;
    private final TokenProvider tokenProvider;
    private final CurrentUserProvider currentUserProvider;
    private final ActiveRoomMembershipService activeRoomMembershipService;

    public UserServiceImpl(AppUserMapper appUserMapper,
                           TokenProvider tokenProvider,
                           CurrentUserProvider currentUserProvider,
                           ActiveRoomMembershipService activeRoomMembershipService) {
        this.appUserMapper = appUserMapper;
        this.tokenProvider = tokenProvider;
        this.currentUserProvider = currentUserProvider;
        this.activeRoomMembershipService = activeRoomMembershipService;
    }

    @Override
    public CurrentUserResponse getCurrentUser(String authorizationHeader) {

        Long userId = currentUserProvider.getCurrentUserId(authorizationHeader);

        AppUser appUser = appUserMapper.selectById(userId);

        if (appUser == null) {
            throw new BusinessException(ErrorCode.USER_NOT_FOUND);
        }

        return new CurrentUserResponse(
                appUser.getId(),
                appUser.getUsername(),
                appUser.getNickname(),
                appUser.getAvatarUrl(),
                appUser.getCreatedAt()
        );
    }

    @Override
    public ActiveSessionResponse getActiveSession(String authorizationHeader) {
        Long userId = currentUserProvider.getCurrentUserId(authorizationHeader);
        if (appUserMapper.selectById(userId) == null) {
            throw new BusinessException(ErrorCode.USER_NOT_FOUND);
        }

        ActiveRoomMembershipVO membership =
                activeRoomMembershipService.findUniqueActiveMembership(userId);
        if (membership == null) {
            return new ActiveSessionResponse("NONE", null, null, null, null, null, null);
        }

        String phase = membership.getRoomStatus();
        Long gameId = RoomConstants.ROOM_STATUS_IN_GAME.equals(phase)
                ? membership.getGameId()
                : null;
        return new ActiveSessionResponse(
                phase,
                membership.getRoomId(),
                gameId,
                membership.getMemberRole(),
                membership.getReadyStatus(),
                membership.getSelectedCharacterId(),
                RoomConstants.ROOM_STATUS_CHARACTER_SELECTING.equals(phase)
                        ? membership.getCharacterSelectionDeadline()
                        : null
        );
    }

}
