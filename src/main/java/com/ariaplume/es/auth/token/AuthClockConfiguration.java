package com.ariaplume.es.auth.token;

import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;

@Configuration(proxyBeanMethods=false)
public class AuthClockConfiguration {
    @Bean("authClock")
    @ConditionalOnMissingBean(name="authClock")
    Clock authClock(){return Clock.systemUTC();}
}
