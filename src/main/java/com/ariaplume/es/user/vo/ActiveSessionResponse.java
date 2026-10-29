package com.ariaplume.es.user.vo;

import java.time.LocalDateTime;

public class ActiveSessionResponse {

    private final String phase;
    private final Long roomId;
    private final Long gameId;
    private final String memberRole;
    private final String readyStatus;
    private final Long selectedCharacterId;
    private final LocalDateTime characterSelectionDeadline;

    public ActiveSessionResponse(String phase,
                                 Long roomId,
                                 Long gameId,
                                 String memberRole,
                                 String readyStatus,
                                 Long selectedCharacterId,
                                 LocalDateTime characterSelectionDeadline) {
        this.phase = phase;
        this.roomId = roomId;
        this.gameId = gameId;
        this.memberRole = memberRole;
        this.readyStatus = readyStatus;
        this.selectedCharacterId = selectedCharacterId;
        this.characterSelectionDeadline = characterSelectionDeadline;
    }

    public String getPhase() {
        return phase;
    }

    public Long getRoomId() {
        return roomId;
    }

    public Long getGameId() {
        return gameId;
    }

    public String getMemberRole() {
        return memberRole;
    }

    public String getReadyStatus() {
        return readyStatus;
    }

    public Long getSelectedCharacterId() {
        return selectedCharacterId;
    }

    public LocalDateTime getCharacterSelectionDeadline() {
        return characterSelectionDeadline;
    }
}
