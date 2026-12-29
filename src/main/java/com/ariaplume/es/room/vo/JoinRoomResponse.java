package com.ariaplume.es.room.vo;

public class JoinRoomResponse {

    private Long playerId;
    private Long roomId;
    private Long userId;
    private String nickname;
    private Boolean ready;
    private Long selectedCharacterId;

    public JoinRoomResponse() {
    }

    public JoinRoomResponse(Long playerId,
                            Long roomId,
                            Long userId,
                            String nickname,
                            Boolean ready,
                            Long selectedCharacterId) {
        this.playerId = playerId;
        this.roomId = roomId;
        this.userId = userId;
        this.nickname = nickname;
        this.ready = ready;
        this.selectedCharacterId = selectedCharacterId;
    }

    public Long getPlayerId() {
        return playerId;
    }

    public Long getRoomId() {
        return roomId;
    }

    public Long getUserId() {
        return userId;
    }

    public String getNickname() {
        return nickname;
    }

    public Boolean getReady() {
        return ready;
    }

    public Long getSelectedCharacterId() {
        return selectedCharacterId;
    }
}