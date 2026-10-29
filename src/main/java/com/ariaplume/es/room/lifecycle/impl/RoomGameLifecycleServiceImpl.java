package com.ariaplume.es.room.lifecycle.impl;

import com.ariaplume.es.room.entity.Room;
import com.ariaplume.es.room.lifecycle.RoomGameLifecycleService;
import com.ariaplume.es.room.mapper.RoomMapper;
import com.ariaplume.es.room.mapper.RoomMemberMapper;
import org.springframework.stereotype.Service;

@Service
public class RoomGameLifecycleServiceImpl implements RoomGameLifecycleService {

    private final RoomMapper roomMapper;
    private final RoomMemberMapper roomMemberMapper;

    public RoomGameLifecycleServiceImpl(RoomMapper roomMapper,
                                        RoomMemberMapper roomMemberMapper) {
        this.roomMapper = roomMapper;
        this.roomMemberMapper = roomMemberMapper;
    }

    @Override
    public boolean resetRoomAfterGame(Long gameId) {
        Room room = roomMapper.selectByCurrentGameId(gameId);
        if (room == null) {
            return false;
        }

        int updatedRows = roomMapper.resetInGameToWaiting(room.getId(), gameId);
        if (updatedRows != 1) {
            return false;
        }

        roomMemberMapper.resetActiveMembersForNextGame(room.getId());
        return true;
    }
}
