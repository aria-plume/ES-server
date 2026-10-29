package com.ariaplume.es.room.vo;

import java.time.LocalDateTime;

public class StartCharacterSelectionResponse {

    private final Long roomId;
    private final String status;
    private final LocalDateTime characterSelectionDeadline;

    public StartCharacterSelectionResponse(Long roomId,
                                           String status,
                                           LocalDateTime characterSelectionDeadline) {
        this.roomId = roomId;
        this.status = status;
        this.characterSelectionDeadline = characterSelectionDeadline;
    }

    public Long getRoomId() {
        return roomId;
    }

    public String getStatus() {
        return status;
    }

    public LocalDateTime getCharacterSelectionDeadline() {
        return characterSelectionDeadline;
    }
}
