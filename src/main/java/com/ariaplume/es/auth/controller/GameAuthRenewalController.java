package com.ariaplume.es.auth.controller;

import com.ariaplume.es.auth.service.GameAuthRenewalService;
import com.ariaplume.es.auth.token.TokenProvider;
import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.common.result.Result;
import java.util.Map;
import org.springframework.web.bind.annotation.*;

@RestController
public class GameAuthRenewalController {
    private final GameAuthRenewalService service;
    public GameAuthRenewalController(GameAuthRenewalService service){this.service=service;}
    @PostMapping("/api/v1/games/{gameId}/auth/renew")
    public org.springframework.http.ResponseEntity<Result<TokenProvider.AccessGrant>> renew(@PathVariable long gameId,
            @RequestHeader(value="Authorization",required=false) String authorization,
            @RequestBody Map<String,Object> body){
        if(body==null || !body.isEmpty())throw new BusinessException(ErrorCode.PARAM_INVALID);
        return org.springframework.http.ResponseEntity.ok().cacheControl(org.springframework.http.CacheControl.noStore()).body(Result.success(service.renew(gameId,authorization)));
    }
}
