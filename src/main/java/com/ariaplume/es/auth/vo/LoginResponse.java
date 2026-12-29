package com.ariaplume.es.auth.vo;

public class LoginResponse {

    private String accessToken;
    private String refreshToken;
    private Long expiresIn;
    private UserInfoVO user;
    private Integer gameRenewalVersion;

    public LoginResponse() {
    }

    public LoginResponse(String accessToken, String refreshToken, Long expiresIn, UserInfoVO user) {
        this.accessToken = accessToken;
        this.refreshToken = refreshToken;
        this.expiresIn = expiresIn;
        this.user = user;
    }

    public String getAccessToken() {
        return accessToken;
    }

    public LoginResponse(String accessToken,String refreshToken,Long expiresIn,UserInfoVO user,Integer gameRenewalVersion){
        this(accessToken,refreshToken,expiresIn,user);this.gameRenewalVersion=gameRenewalVersion;
    }

    @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL)
    public Integer getGameRenewalVersion(){return gameRenewalVersion;}

    public String getRefreshToken() {
        return refreshToken;
    }

    public Long getExpiresIn() {
        return expiresIn;
    }

    public UserInfoVO getUser() {
        return user;
    }
}
