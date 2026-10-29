package com.ariaplume.es.game.engine;

import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.*;
import java.util.Map;
import org.springframework.web.servlet.HandlerMapping;

@Configuration
public class EngineHttpBoundary implements WebMvcConfigurer {
    private final EngineQueries queries;
    public EngineHttpBoundary(EngineQueries queries){this.queries=queries;}
    @Override public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new HandlerInterceptor() {
            @Override public boolean preHandle(HttpServletRequest request,HttpServletResponse response,Object handler) {
                // 使用路由解析后的参数，避免原始URL中的加号或编码形式绕过旧入口封锁。
                var variables=request.getAttribute(HandlerMapping.URI_TEMPLATE_VARIABLES_ATTRIBUTE);
                if(!(variables instanceof Map<?,?> path) || !path.containsKey("gameId"))return true;
                long gameId;
                try{gameId=Long.parseLong(String.valueOf(path.get("gameId")));}
                catch(NumberFormatException invalid){throw new BusinessException(ErrorCode.PARAM_INVALID,"对局编号无效");}
                queries.authorize(gameId,request.getHeader("Authorization"));
                if(String.valueOf(request.getAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE)).endsWith("/bosses"))throw new BusinessException(ErrorCode.GAME_RESOURCE_NOT_ADMITTED,"Boss 尚未迁入新引擎");
                return true;
            }
        }).addPathPatterns("/api/v1/games/**");
    }
}
