package com.ariaplume.es.boss.controller;

import com.ariaplume.es.auth.support.CurrentUserProvider;
import com.ariaplume.es.boss.service.BossRuntimeService;
import com.ariaplume.es.boss.vo.GameBossListResponse;
import com.ariaplume.es.common.result.Result;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class BossController {

    private final BossRuntimeService bossRuntimeService;
    private final CurrentUserProvider currentUserProvider;

    public BossController(BossRuntimeService bossRuntimeService,
                          CurrentUserProvider currentUserProvider) {
        this.bossRuntimeService = bossRuntimeService;
        this.currentUserProvider = currentUserProvider;
    }

    @GetMapping("/api/v1/games/{gameId}/bosses")
    public Result<GameBossListResponse> getGameBosses(
            @PathVariable Long gameId,
            @RequestHeader(value = "Authorization", required = false) String authorizationHeader
    ) {
        Long currentUserId = currentUserProvider.getCurrentUserId(authorizationHeader);
        return Result.success(bossRuntimeService.getGameBosses(gameId, currentUserId));
    }
}
