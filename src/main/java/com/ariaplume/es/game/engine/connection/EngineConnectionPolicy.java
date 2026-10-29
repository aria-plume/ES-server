package com.ariaplume.es.game.engine.connection;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import java.time.Clock;
import java.util.Map;

@Configuration
public class EngineConnectionPolicy {
    public final int heartbeatSeconds, timeoutSeconds, reconnectSeconds, initialGraceSeconds;
    public EngineConnectionPolicy(@Value("${es.engine.connection.heartbeat-seconds:5}") int heartbeat,
                                  @Value("${es.engine.connection.timeout-seconds:15}") int timeout,
                                  @Value("${es.engine.connection.reconnect-wait-seconds:10}") int reconnect,
                                  @Value("${es.engine.connection.initial-grace-seconds:45}") int initialGrace) {
        if(heartbeat<1 || heartbeat>300 || timeout<=heartbeat || timeout>3600 || reconnect<1 || reconnect>3600 || initialGrace<timeout || initialGrace>3600)
            throw new IllegalArgumentException("连接计时配置无效：心跳须短于超时，首次宽限不得短于超时，等待期须为正数");
        heartbeatSeconds=heartbeat;timeoutSeconds=timeout;reconnectSeconds=reconnect;initialGraceSeconds=initialGrace;
    }
    @Bean("engineClock") @ConditionalOnMissingBean(name="engineClock")
    public Clock engineClock(){return Clock.systemDefaultZone();}
    public Map<String,Object> view(){return Map.of("heartbeatSeconds",heartbeatSeconds,"timeoutSeconds",timeoutSeconds,
            "reconnectWaitSeconds",reconnectSeconds,"initialGraceSeconds",initialGraceSeconds);}
}
