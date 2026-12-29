package com.ariaplume.es.auth.support;

import com.ariaplume.es.auth.token.TokenProvider;
import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import org.springframework.stereotype.Component;

@Component
public class CurrentUserProvider {

    private final TokenProvider tokenProvider;

    public CurrentUserProvider(TokenProvider tokenProvider) {
        this.tokenProvider = tokenProvider;
    }

    public Long getCurrentUserId(String authorizationHeader) {
        String token = requireAccessToken(authorizationHeader);
        return tokenProvider.parseAccessToken(token);
    }

    public String requireAccessToken(String authorizationHeader) {
        if (authorizationHeader == null || authorizationHeader.isBlank()) {
            throw new BusinessException(ErrorCode.AUTH_REQUIRED);
        }

        if (!authorizationHeader.startsWith("Bearer ")) {
            throw new BusinessException(ErrorCode.AUTH_REQUIRED);
        }

        return authorizationHeader.substring(7).trim();
    }
}
