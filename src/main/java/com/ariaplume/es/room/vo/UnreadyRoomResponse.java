package com.ariaplume.es.room.vo;

public class UnreadyRoomResponse {

    private Long roomId;
    private Long userId;
    private Boolean ready;

    public UnreadyRoomResponse() {
    }

    public UnreadyRoomResponse(Long roomId, Long userId, Boolean ready) {
        this.roomId = roomId;
        this.userId = userId;
        this.ready = ready;
    }

    public Long getRoomId() {
        return roomId;
    }

    public Long getUserId() {
        return userId;
    }

    public Boolean getReady() {
        return ready;
    }
}
