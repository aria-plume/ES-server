package com.ariaplume.es.common.health;

import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.common.result.Result;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class HealthController {

    @GetMapping("/api/v1/health")
    public Result<String> health() {
        return Result.success("EquestriaStar 后端启动成功");
    }

    @GetMapping("/api/v1/health/error")
    public Result<String> error() {
        throw new BusinessException(ErrorCode.GAME_NOT_CURRENT_PLAYER);
    }
}
