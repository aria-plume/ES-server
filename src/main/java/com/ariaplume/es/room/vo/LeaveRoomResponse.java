package com.ariaplume.es.room.vo;

public class LeaveRoomResponse {

    private Long roomId;
    private Long userId;
    private Boolean roomDeleted;

    public LeaveRoomResponse() {
    }

    public LeaveRoomResponse(Long roomId,
                             Long userId,
                             Boolean roomDeleted) {
        this.roomId = roomId;
        this.userId = userId;
        this.roomDeleted = roomDeleted;
    }

    public Long getRoomId() {
        return roomId;
    }

    public Long getUserId() {
        return userId;
    }

    public Boolean getRoomDeleted() {
        return roomDeleted;
    }
}
