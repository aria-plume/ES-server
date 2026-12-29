package com.ariaplume.es.room.vo;

import java.time.LocalDateTime;

public class CreateRoomResponse {

    private Long roomId;
    private String roomName;
    private Long ownerUserId;
    private String status;
    private Integer maxPlayers;
    private Integer currentPlayers;
    private LocalDateTime createdAt;

    public CreateRoomResponse() {
    }

    public CreateRoomResponse(Long roomId,
                              String roomName,
                              Long ownerUserId,
                              String status,
                              Integer maxPlayers,
                              Integer currentPlayers,
                              LocalDateTime createdAt) {
        this.roomId = roomId;
        this.roomName = roomName;
        this.ownerUserId = ownerUserId;
        this.status = status;
        this.maxPlayers = maxPlayers;
        this.currentPlayers = currentPlayers;
        this.createdAt = createdAt;
    }

    public Long getRoomId() {
        return roomId;
    }

    public String getRoomName() {
        return roomName;
    }

    public Long getOwnerUserId() {
        return ownerUserId;
    }

    public String getStatus() {
        return status;
    }

    public Integer getMaxPlayers() {
        return maxPlayers;
    }

    public Integer getCurrentPlayers() {
        return currentPlayers;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}