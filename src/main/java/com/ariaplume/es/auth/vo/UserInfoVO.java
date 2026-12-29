package com.ariaplume.es.auth.vo;

public class UserInfoVO {

    private Long userId;
    private String username;
    private String nickname;
    private String avatarUrl;

    public UserInfoVO() {
    }

    public UserInfoVO(Long userId, String username, String nickname, String avatarUrl) {
        this.userId = userId;
        this.username = username;
        this.nickname = nickname;
        this.avatarUrl = avatarUrl;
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
}