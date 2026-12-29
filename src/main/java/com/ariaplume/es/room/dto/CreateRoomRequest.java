package com.ariaplume.es.room.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class CreateRoomRequest {

    @NotBlank(message = "房间名称不能为空")
    @Size(max = 128, message = "房间名称不能超过 128 个字符")
    private String roomName;

    @Min(value = 2, message = "房间至少需要 2 名玩家")
    @Max(value = 6, message = "房间最多支持 6 名玩家")
    private Integer maxPlayers;

    public String getRoomName() {
        return roomName;
    }

    public void setRoomName(String roomName) {
        this.roomName = roomName;
    }

    public Integer getMaxPlayers() {
        return maxPlayers;
    }

    public void setMaxPlayers(Integer maxPlayers) {
        this.maxPlayers = maxPlayers;
    }
}