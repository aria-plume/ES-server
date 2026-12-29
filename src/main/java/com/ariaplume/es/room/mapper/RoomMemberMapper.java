package com.ariaplume.es.room.mapper;

import com.ariaplume.es.room.entity.RoomMember;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.ariaplume.es.room.vo.RoomMemberVO;

import java.util.List;

@Mapper
public interface RoomMemberMapper {

    int insert(RoomMember roomMember);

    RoomMember selectByRoomIdAndUserId(@Param("roomId") Long roomId,
                                       @Param("userId") Long userId);

    int countActiveMembersByRoomId(@Param("roomId") Long roomId);

    List<RoomMemberVO> selectActiveMembersByRoomId(@Param("roomId") Long roomId);

    List<Integer> selectActiveSeatNosByRoomId(@Param("roomId") Long roomId);

    int deleteByRoomIdAndUserId(@Param("roomId") Long roomId,
                                @Param("userId") Long userId);

    int deleteByRoomId(@Param("roomId") Long roomId);

    int countByRoomIdAndSelectedCharacterId(@Param("roomId") Long roomId,
                                            @Param("selectedCharacterId") Long selectedCharacterId,
                                            @Param("excludeUserId") Long excludeUserId);

    int updateReadyStatus(@Param("roomId") Long roomId,
                          @Param("userId") Long userId,
                          @Param("readyStatus") String readyStatus);

    int updateSelectedCharacter(@Param("roomId") Long roomId,
                                @Param("userId") Long userId,
                                @Param("selectedCharacterId") Long selectedCharacterId);

    int resetActiveMembersForNextGame(@Param("roomId") Long roomId);

    List<RoomMember> selectActiveRoomMembersByRoomId(@Param("roomId") Long roomId);
}
