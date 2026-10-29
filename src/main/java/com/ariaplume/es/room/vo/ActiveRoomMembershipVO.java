package com.ariaplume.es.room.vo;

import java.time.LocalDateTime;

public class ActiveRoomMembershipVO {

    private Long roomId;
    private String roomStatus;
    private Long gameId;
    private String memberRole;
    private String readyStatus;
    private Long selectedCharacterId;
    private LocalDateTime characterSelectionDeadline;
    private String gameStatus;
    private Integer gamePlayerExists;

    public Long getRoomId() {
        return roomId;
    }

    public void setRoomId(Long roomId) {
        this.roomId = roomId;
    }

    public String getRoomStatus() {
        return roomStatus;
    }

    public void setRoomStatus(String roomStatus) {
        this.roomStatus = roomStatus;
    }

    public Long getGameId() {
        return gameId;
    }

    public void setGameId(Long gameId) {
        this.gameId = gameId;
    }

    public String getMemberRole() {
        return memberRole;
    }

    public void setMemberRole(String memberRole) {
        this.memberRole = memberRole;
    }

    public String getReadyStatus() {
        return readyStatus;
    }

    public void setReadyStatus(String readyStatus) {
        this.readyStatus = readyStatus;
    }

    public Long getSelectedCharacterId() {
        return selectedCharacterId;
    }

    public void setSelectedCharacterId(Long selectedCharacterId) {
        this.selectedCharacterId = selectedCharacterId;
    }

    public LocalDateTime getCharacterSelectionDeadline() {
        return characterSelectionDeadline;
    }

    public void setCharacterSelectionDeadline(LocalDateTime characterSelectionDeadline) {
        this.characterSelectionDeadline = characterSelectionDeadline;
    }

    public String getGameStatus() {
        return gameStatus;
    }

    public void setGameStatus(String gameStatus) {
        this.gameStatus = gameStatus;
    }

    public Integer getGamePlayerExists() {
        return gamePlayerExists;
    }

    public void setGamePlayerExists(Integer gamePlayerExists) {
        this.gamePlayerExists = gamePlayerExists;
    }
}
