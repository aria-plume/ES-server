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
    private static final org.slf4j.Logger LOG=org.slf4j.LoggerFactory.getLogger(EngineHttpBoundary.class);
    private static final String START=EngineHttpBoundary.class.getName()+".start";
    private final EngineQueries queries;
    public EngineHttpBoundary(EngineQueries queries){this.queries=queries;}
    @Override public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new HandlerInterceptor() {
            @Override public boolean preHandle(HttpServletRequest request,HttpServletResponse response,Object handler) {
                request.setAttribute(START,System.nanoTime());
                // 使用路由解析后的参数，所有当前引擎路由仍先核对登录及同局身份。
                var variables=request.getAttribute(HandlerMapping.URI_TEMPLATE_VARIABLES_ATTRIBUTE);
                if(!(variables instanceof Map<?,?> path) || !path.containsKey("gameId"))return true;
                long gameId;
                try{gameId=Long.parseLong(String.valueOf(path.get("gameId")));}
                catch(NumberFormatException invalid){throw new BusinessException(ErrorCode.PARAM_INVALID,"对局编号无效");}
                queries.authorize(gameId,request.getHeader("Authorization"));
                return true;
            }
            @Override public void afterCompletion(HttpServletRequest request,HttpServletResponse response,Object handler,Exception ex){
                if(!(request.getAttribute(START) instanceof Long start))return;
                long millis=(System.nanoTime()-start)/1_000_000;
                if(millis<1000 && response.getStatus()<500)return;
                // 只记服务端方法名，不记录请求路径、参数、身份、凭据或异常内容。
                String name=handler instanceof org.springframework.web.method.HandlerMethod method?method.getMethod().getName():"unknown";
                LOG.warn("game-api handler={} status={} elapsedMs={}",name,response.getStatus(),millis);
            }
        }).addPathPatterns("/api/v1/games/**");
    }
}
