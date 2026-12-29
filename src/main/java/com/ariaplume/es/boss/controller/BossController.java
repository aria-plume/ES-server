package com.ariaplume.es.boss.controller;

import com.ariaplume.es.boss.vo.GameBossListResponse;
import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.common.result.Result;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class BossController {
    private final com.ariaplume.es.game.engine.EngineQueries queries;
    private final com.ariaplume.es.game.engine.review.boss.BossReviewService bosses;
    public BossController(com.ariaplume.es.game.engine.EngineQueries queries,com.ariaplume.es.game.engine.review.boss.BossReviewService bosses){this.queries=queries;this.bosses=bosses;}

    @GetMapping("/api/v1/games/{gameId}/bosses")
    public Result<java.util.Map<String,Object>> getGameBosses(
            @PathVariable Long gameId,
            @RequestHeader(value = "Authorization", required = false) String authorizationHeader
    ) {
        // 与GameServiceImpl相同，先核对本人登录和同局身份；查询不初始化或暴露密选。
        long player=queries.authorize(gameId,authorizationHeader);
        return Result.success(bosses.view(gameId,player));
    }
}
