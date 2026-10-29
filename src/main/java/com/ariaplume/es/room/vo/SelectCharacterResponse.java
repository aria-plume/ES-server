package com.ariaplume.es.room.vo;

public class SelectCharacterResponse {

    private final Long roomId;
    private final Long userId;
    private final Long selectedCharacterId;
    private final String selectedCharacterCode;
    private final String selectedCharacterName;

    public SelectCharacterResponse(Long roomId,
                                   Long userId,
                                   Long selectedCharacterId,
                                   String selectedCharacterCode,
                                   String selectedCharacterName) {
        this.roomId = roomId;
        this.userId = userId;
        this.selectedCharacterId = selectedCharacterId;
        this.selectedCharacterCode = selectedCharacterCode;
        this.selectedCharacterName = selectedCharacterName;
    }

    public Long getRoomId() {
        return roomId;
    }

    public Long getUserId() {
        return userId;
    }

    public Long getSelectedCharacterId() {
        return selectedCharacterId;
    }

    public String getSelectedCharacterCode() {
        return selectedCharacterCode;
    }

    public String getSelectedCharacterName() {
        return selectedCharacterName;
    }
}
