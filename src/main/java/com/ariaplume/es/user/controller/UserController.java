package com.ariaplume.es.user.controller;

import com.ariaplume.es.common.result.Result;
import com.ariaplume.es.user.service.UserService;
import com.ariaplume.es.user.vo.CurrentUserResponse;
import com.ariaplume.es.user.vo.ActiveSessionResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class UserController {

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping("/api/v1/users/me")
    public Result<CurrentUserResponse> getCurrentUser(
            @RequestHeader(value = "Authorization", required = false) String authorizationHeader
    ) {
        return Result.success(userService.getCurrentUser(authorizationHeader));
    }

    @GetMapping("/api/v1/me/active-session")
    public Result<ActiveSessionResponse> getActiveSession(
            @RequestHeader(value = "Authorization", required = false) String authorizationHeader
    ) {
        return Result.success(userService.getActiveSession(authorizationHeader));
    }
}
