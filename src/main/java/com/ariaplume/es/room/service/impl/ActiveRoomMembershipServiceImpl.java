package com.ariaplume.es.room.service.impl;

import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.game.constant.GameConstants;
import com.ariaplume.es.room.constant.RoomConstants;
import com.ariaplume.es.room.mapper.RoomMapper;
import com.ariaplume.es.room.service.ActiveRoomMembershipService;
import com.ariaplume.es.room.vo.ActiveRoomMembershipVO;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class ActiveRoomMembershipServiceImpl implements ActiveRoomMembershipService {

    private static final Logger log = LoggerFactory.getLogger(ActiveRoomMembershipServiceImpl.class);

    private final RoomMapper roomMapper;

    public ActiveRoomMembershipServiceImpl(RoomMapper roomMapper) {
        this.roomMapper = roomMapper;
    }

    @Override
    public ActiveRoomMembershipVO findUniqueActiveMembership(Long userId) {
        List<ActiveRoomMembershipVO> memberships = roomMapper.selectActiveMembershipsByUserId(userId);
        if (memberships.isEmpty()) {
            return null;
        }
        if (memberships.size() > 1) {
            log.error("用户存在多个有效房间归属，userId={}, roomIds={}",
                    userId,
                    memberships.stream().map(ActiveRoomMembershipVO::getRoomId).toList());
            throw new BusinessException(ErrorCode.ACTIVE_SESSION_DATA_CONFLICT);
        }

        ActiveRoomMembershipVO membership = memberships.get(0);
        validateMembership(userId, membership);
        return membership;
    }

    private void validateMembership(Long userId, ActiveRoomMembershipVO membership) {
        String status = membership.getRoomStatus();
        if (RoomConstants.ROOM_STATUS_WAITING.equals(status)) {
            if (membership.getGameId() != null) {
                invalidMembership(userId, membership, "等待房间仍关联当前对局");
            }
            return;
        }
        if (RoomConstants.ROOM_STATUS_CHARACTER_SELECTING.equals(status)) {
            if (membership.getGameId() != null
                    || membership.getCharacterSelectionDeadline() == null) {
                invalidMembership(userId, membership, "选角房间关联了对局或缺少截止时间");
            }
            return;
        }
        if (RoomConstants.ROOM_STATUS_IN_GAME.equals(status)) {
            if (membership.getGameId() == null
                    || !GameConstants.GAME_STATUS_RUNNING.equals(membership.getGameStatus())
                    || !Integer.valueOf(1).equals(membership.getGamePlayerExists())) {
                invalidMembership(userId, membership, "游戏中房间缺少有效对局或玩家记录");
            }
            return;
        }
        invalidMembership(userId, membership, "未知房间状态");
    }

    private void invalidMembership(Long userId,
                                   ActiveRoomMembershipVO membership,
                                   String reason) {
        log.error("有效房间归属数据异常，userId={}, roomId={}, status={}, gameId={}, reason={}",
                userId,
                membership.getRoomId(),
                membership.getRoomStatus(),
                membership.getGameId(),
                reason);
        throw new BusinessException(ErrorCode.ACTIVE_SESSION_DATA_CONFLICT);
    }
}
