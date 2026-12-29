package com.ariaplume.es.room.service;

import com.ariaplume.es.room.dto.CreateRoomRequest;
import com.ariaplume.es.room.vo.CreateRoomResponse;
import com.ariaplume.es.common.page.PageResponse;
import com.ariaplume.es.room.vo.RoomListItemVO;
import com.ariaplume.es.room.vo.RoomDetailResponse;
import com.ariaplume.es.room.vo.JoinRoomResponse;
import com.ariaplume.es.room.vo.LeaveRoomResponse;
import com.ariaplume.es.room.vo.FinishRoomGameResponse;
import com.ariaplume.es.room.dto.SelectCharacterRequest;
import com.ariaplume.es.room.vo.ReadyRoomResponse;
import com.ariaplume.es.room.vo.UnreadyRoomResponse;
import com.ariaplume.es.room.vo.StartCharacterSelectionResponse;
import com.ariaplume.es.room.vo.SelectCharacterResponse;

public interface RoomService {

    CreateRoomResponse createRoom(CreateRoomRequest request, String authorizationHeader);

    PageResponse<RoomListItemVO> listRooms(String status, Integer page, Integer pageSize);

    RoomDetailResponse getRoomDetail(Long roomId);

    JoinRoomResponse joinRoom(Long roomId, String authorizationHeader);

    LeaveRoomResponse leaveRoom(Long roomId, String authorizationHeader);

    FinishRoomGameResponse finishRoomGame(Long roomId, String authorizationHeader);

    ReadyRoomResponse readyRoom(Long roomId, String authorizationHeader);

    UnreadyRoomResponse unreadyRoom(Long roomId, String authorizationHeader);

    StartCharacterSelectionResponse startCharacterSelection(Long roomId, String authorizationHeader);

    SelectCharacterResponse selectCharacter(Long roomId,
                                            SelectCharacterRequest request,
                                            String authorizationHeader);

}
