package com.ariaplume.es.user.vo;

import java.time.LocalDateTime;

public class CurrentUserResponse {

    private Long userId;
    private String username;
    private String nickname;
    private String avatarUrl;
    private LocalDateTime createdAt;

    public CurrentUserResponse() {
    }

    public CurrentUserResponse(Long userId, String username, String nickname, String avatarUrl, LocalDateTime createdAt) {
        this.userId = userId;
        this.username = username;
        this.nickname = nickname;
        this.avatarUrl = avatarUrl;
        this.createdAt = createdAt;
    }

    public Long getUserId() {
        return userId;
    }

    public String getUsername() {
        return username;
    }

    public String getNickname() {
        return nickname;
    }

    public String getAvatarUrl() {
        return avatarUrl;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}