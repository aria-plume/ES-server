package com.ariaplume.es.auth.service;

import com.ariaplume.es.auth.dto.LoginRequest;
import com.ariaplume.es.auth.dto.RegisterRequest;
import com.ariaplume.es.auth.vo.LoginResponse;
import com.ariaplume.es.auth.vo.RegisterResponse;

public interface AuthService {

    RegisterResponse register(RegisterRequest request);

    LoginResponse login(LoginRequest request);

    void logout(String authorizationHeader);
}
