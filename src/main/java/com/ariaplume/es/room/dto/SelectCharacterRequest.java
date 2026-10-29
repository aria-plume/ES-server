package com.ariaplume.es.room.dto;

import jakarta.validation.constraints.NotNull;

public class SelectCharacterRequest {

    @NotNull(message = "请选择初始角色")
    private Long selectedCharacterId;

    public Long getSelectedCharacterId() {
        return selectedCharacterId;
    }

    public void setSelectedCharacterId(Long selectedCharacterId) {
        this.selectedCharacterId = selectedCharacterId;
    }
}
