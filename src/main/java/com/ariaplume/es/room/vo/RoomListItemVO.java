package com.ariaplume.es.room.vo;

import com.ariaplume.es.common.localization.ChineseTextMapper;

public class RoomListItemVO {

    private Long roomId;
    private String roomName;
    private String ownerNickname;
    private String status;
    private Integer currentPlayers;
    private Integer maxPlayers;

    public Long getRoomId() {
        return roomId;
    }

    public void setRoomId(Long roomId) {
        this.roomId = roomId;
    }

    public String getRoomName() {
        return roomName;
    }

    public void setRoomName(String roomName) {
        this.roomName = roomName;
    }

    public String getOwnerNickname() {
        return ownerNickname;
    }

    public void setOwnerNickname(String ownerNickname) {
        this.ownerNickname = ownerNickname;
    }

    public String getStatus() {
        return status;
    }

    public String getStatusText() {
        return ChineseTextMapper.statusText(status);
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public Integer getCurrentPlayers() {
        return currentPlayers;
    }

    public void setCurrentPlayers(Integer currentPlayers) {
        this.currentPlayers = currentPlayers;
    }

    public Integer getMaxPlayers() {
        return maxPlayers;
    }

    public void setMaxPlayers(Integer maxPlayers) {
        this.maxPlayers = maxPlayers;
    }
}
