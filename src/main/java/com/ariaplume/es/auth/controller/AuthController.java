package com.ariaplume.es.auth.controller;

import com.ariaplume.es.auth.dto.LoginRequest;
import com.ariaplume.es.auth.dto.RegisterRequest;
import com.ariaplume.es.auth.service.AuthService;
import com.ariaplume.es.auth.vo.LoginResponse;
import com.ariaplume.es.auth.vo.RegisterResponse;
import com.ariaplume.es.common.result.Result;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/api/v1/auth/register")
    public Result<RegisterResponse> register(@Valid @RequestBody RegisterRequest request) {
        return Result.success(authService.register(request));
    }

    @PostMapping("/api/v1/auth/login")
    public Result<LoginResponse> login(@Valid @RequestBody LoginRequest request) {
        return Result.success(authService.login(request));
    }

    @PostMapping("/api/v1/auth/logout")
    public Result<Void> logout(
            @RequestHeader(value = "Authorization", required = false) String authorizationHeader
    ) {
        authService.logout(authorizationHeader);
        return Result.success();
    }
}
