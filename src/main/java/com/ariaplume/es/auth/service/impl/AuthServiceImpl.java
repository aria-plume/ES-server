package com.ariaplume.es.auth.service.impl;

import com.ariaplume.es.auth.dto.LoginRequest;
import com.ariaplume.es.auth.dto.RegisterRequest;
import com.ariaplume.es.auth.service.AuthService;
import com.ariaplume.es.auth.support.CurrentUserProvider;
import com.ariaplume.es.auth.token.TokenProvider;
import com.ariaplume.es.auth.vo.LoginResponse;
import com.ariaplume.es.auth.vo.RegisterResponse;
import com.ariaplume.es.auth.vo.UserInfoVO;
import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.user.entity.AppUser;
import com.ariaplume.es.user.mapper.AppUserMapper;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthServiceImpl implements AuthService {

    private final AppUserMapper appUserMapper;
    private final PasswordEncoder passwordEncoder;
    private final TokenProvider tokenProvider;
    private final CurrentUserProvider currentUserProvider;

    public AuthServiceImpl(AppUserMapper appUserMapper,
                           PasswordEncoder passwordEncoder,
                           TokenProvider tokenProvider,
                           CurrentUserProvider currentUserProvider) {
        this.appUserMapper = appUserMapper;
        this.passwordEncoder = passwordEncoder;
        this.tokenProvider = tokenProvider;
        this.currentUserProvider = currentUserProvider;
    }

    @Override
    @Transactional
    public RegisterResponse register(RegisterRequest request) {
        AppUser existingUser = appUserMapper.selectByUsername(request.getUsername());

        if (existingUser != null) {
            throw new BusinessException(ErrorCode.USERNAME_ALREADY_EXISTS);
        }

        AppUser appUser = new AppUser();
        appUser.setUsername(request.getUsername());
        appUser.setPasswordHash(passwordEncoder.encode(request.getPassword()));
        appUser.setNickname(request.getNickname());
        appUser.setAvatarUrl(null);

        appUserMapper.insert(appUser);

        return new RegisterResponse(
                appUser.getId(),
                appUser.getUsername(),
                appUser.getNickname()
        );
    }

    @Override
    public LoginResponse login(LoginRequest request) {
        AppUser appUser = appUserMapper.selectByUsername(request.getUsername());

        if (appUser == null) {
            throw new BusinessException(ErrorCode.USER_NOT_FOUND);
        }

        boolean passwordMatches = passwordEncoder.matches(
                request.getPassword(),
                appUser.getPasswordHash()
        );

        if (!passwordMatches) {
            throw new BusinessException(ErrorCode.PASSWORD_ERROR);
        }

        var access = tokenProvider.issueAccessToken(appUser.getId());
        String refreshToken = tokenProvider.generateRefreshToken(appUser.getId());

        UserInfoVO userInfo = new UserInfoVO(
                appUser.getId(),
                appUser.getUsername(),
                appUser.getNickname(),
                appUser.getAvatarUrl()
        );

        return new LoginResponse(
                access.accessToken(),
                refreshToken,
                access.expiresIn(),
                userInfo,
                1
        );
    }

    @Override
    public void logout(String authorizationHeader) {
        currentUserProvider.getCurrentUserId(authorizationHeader);
    }

}
