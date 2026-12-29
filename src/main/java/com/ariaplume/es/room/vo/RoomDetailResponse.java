package com.ariaplume.es.room.vo;

import java.time.LocalDateTime;
import java.util.List;

public class RoomDetailResponse {

    private Long roomId;
    private String roomName;
    private Long ownerUserId;
    private String ownerNickname;
    private String status;
    private Integer currentPlayers;
    private Integer maxPlayers;
    private Long currentGameId;
    private LocalDateTime characterSelectionDeadline;
    private LocalDateTime createdAt;
    private List<RoomMemberVO> members;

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

    public Long getOwnerUserId() {
        return ownerUserId;
    }

    public void setOwnerUserId(Long ownerUserId) {
        this.ownerUserId = ownerUserId;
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

    public Long getCurrentGameId() {
        return currentGameId;
    }

    public void setCurrentGameId(Long currentGameId) {
        this.currentGameId = currentGameId;
    }

    public LocalDateTime getCharacterSelectionDeadline() {
        return characterSelectionDeadline;
    }

    public void setCharacterSelectionDeadline(LocalDateTime characterSelectionDeadline) {
        this.characterSelectionDeadline = characterSelectionDeadline;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public List<RoomMemberVO> getMembers() {
        return members;
    }

    public void setMembers(List<RoomMemberVO> members) {
        this.members = members;
    }
}
