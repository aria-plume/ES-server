package com.ariaplume.es.auth.vo;

public class RegisterResponse {

    private Long userId;
    private String username;
    private String nickname;

    public RegisterResponse() {
    }

    public RegisterResponse(Long userId, String username, String nickname) {
        this.userId = userId;
        this.username = username;
        this.nickname = nickname;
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
}