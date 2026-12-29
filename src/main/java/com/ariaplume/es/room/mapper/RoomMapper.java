package com.ariaplume.es.room.mapper;

import com.ariaplume.es.room.entity.Room;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import com.ariaplume.es.room.vo.RoomDetailResponse;

import com.ariaplume.es.room.vo.RoomListItemVO;
import com.ariaplume.es.room.vo.ActiveRoomMembershipVO;

import java.util.List;

@Mapper
public interface RoomMapper {

    int insert(Room room);

    Room selectById(@Param("id") Long id);

    Room selectByIdForUpdate(@Param("id") Long id);

    Room selectByCurrentGameId(@Param("gameId") Long gameId);

    List<RoomListItemVO> selectRoomList(@Param("status") String status,
                                        @Param("offset") Integer offset,
                                        @Param("pageSize") Integer pageSize);

    Long countRoomList(@Param("status") String status);

    RoomDetailResponse selectRoomDetailBase(@Param("roomId") Long roomId);

    int deleteById(@Param("roomId") Long roomId);

    int updateWaitingToCharacterSelecting(@Param("roomId") Long roomId);

    int updateCharacterSelectingToInGame(@Param("roomId") Long roomId,
                                         @Param("currentGameId") Long currentGameId);

    int resetCharacterSelectingToWaiting(@Param("roomId") Long roomId);

    List<Long> selectExpiredCharacterSelectingRoomIds(@Param("limit") Integer limit);

    int resetInGameToWaiting(@Param("roomId") Long roomId,
                             @Param("gameId") Long gameId);

    List<ActiveRoomMembershipVO> selectActiveMembershipsByUserId(@Param("userId") Long userId);
}
