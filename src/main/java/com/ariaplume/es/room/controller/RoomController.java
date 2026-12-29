package com.ariaplume.es.room.controller;

import com.ariaplume.es.common.result.Result;
import com.ariaplume.es.room.dto.CreateRoomRequest;
import com.ariaplume.es.room.service.RoomService;
import com.ariaplume.es.room.vo.CreateRoomResponse;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;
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

@RestController
public class RoomController {

    private final RoomService roomService;

    public RoomController(RoomService roomService) {
        this.roomService = roomService;
    }

    @PostMapping("/api/v1/rooms")
    public Result<CreateRoomResponse> createRoom(
            @Valid @RequestBody CreateRoomRequest request,
            @RequestHeader(value = "Authorization", required = false) String authorizationHeader
    ) {
        return Result.success(roomService.createRoom(request, authorizationHeader));
    }

    @GetMapping("/api/v1/rooms")
    public Result<PageResponse<RoomListItemVO>> listRooms(
            @RequestParam(value = "status", required = false) String status,
            @RequestParam(value = "page", required = false) Integer page,
            @RequestParam(value = "pageSize", required = false) Integer pageSize
    ) {
        return Result.success(roomService.listRooms(status, page, pageSize));
    }

    @GetMapping("/api/v1/rooms/{roomId}")
    public Result<RoomDetailResponse> getRoomDetail(@PathVariable Long roomId) {
        return Result.success(roomService.getRoomDetail(roomId));
    }

    @PostMapping("/api/v1/rooms/{roomId}/join")
    public Result<JoinRoomResponse> joinRoom(
            @PathVariable Long roomId,
            @RequestHeader(value = "Authorization", required = false) String authorizationHeader
    ) {
        return Result.success(roomService.joinRoom(roomId, authorizationHeader));
    }

    @PostMapping("/api/v1/rooms/{roomId}/leave")
    public Result<LeaveRoomResponse> leaveRoom(
            @PathVariable Long roomId,
            @RequestHeader(value = "Authorization", required = false) String authorizationHeader
    ) {
        return Result.success(roomService.leaveRoom(roomId, authorizationHeader));
    }

    @PostMapping("/api/v1/rooms/{roomId}/finish-game")
    public Result<FinishRoomGameResponse> finishRoomGame(
            @PathVariable Long roomId,
            @RequestHeader(value = "Authorization", required = false) String authorizationHeader
    ) {
        return Result.success(roomService.finishRoomGame(roomId, authorizationHeader));
    }

    @PostMapping("/api/v1/rooms/{roomId}/ready")
    public Result<ReadyRoomResponse> readyRoom(
            @PathVariable Long roomId,
            @RequestHeader(value = "Authorization", required = false) String authorizationHeader
    ) {
        return Result.success(roomService.readyRoom(roomId, authorizationHeader));
    }

    @PostMapping("/api/v1/rooms/{roomId}/unready")
    public Result<UnreadyRoomResponse> unreadyRoom(
            @PathVariable Long roomId,
            @RequestHeader(value = "Authorization", required = false) String authorizationHeader
    ) {
        return Result.success(roomService.unreadyRoom(roomId, authorizationHeader));
    }

    @PostMapping("/api/v1/rooms/{roomId}/start-character-selection")
    public Result<StartCharacterSelectionResponse> startCharacterSelection(
            @PathVariable Long roomId,
            @RequestHeader(value = "Authorization", required = false) String authorizationHeader
    ) {
        return Result.success(roomService.startCharacterSelection(roomId, authorizationHeader));
    }

    @PostMapping("/api/v1/rooms/{roomId}/select-character")
    public Result<SelectCharacterResponse> selectCharacter(
            @PathVariable Long roomId,
            @Valid @RequestBody SelectCharacterRequest request,
            @RequestHeader(value = "Authorization", required = false) String authorizationHeader
    ) {
        return Result.success(roomService.selectCharacter(roomId, request, authorizationHeader));
    }

}
