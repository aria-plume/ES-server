package com.ariaplume.es.user.service;

import com.ariaplume.es.user.vo.CurrentUserResponse;
import com.ariaplume.es.user.vo.ActiveSessionResponse;

public interface UserService {

    CurrentUserResponse getCurrentUser(String authorizationHeader);

    ActiveSessionResponse getActiveSession(String authorizationHeader);
}
