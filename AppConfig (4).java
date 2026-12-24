package com.smartev.charging.config;

import com.smartev.common.events.EventTopology;
import com.smartev.common.security.ServiceSecurity;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;

import java.time.Clock;

@Configuration
public class AppConfig {

    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }

    @Bean
    SecurityFilterChain filterChain(HttpSecurity http, ServiceSecurity security) throws Exception {
        return security.build(http, auth -> {
        });
    }

    @Bean
    TopicExchange chargingExchange() {
        return new TopicExchange(EventTopology.EXCHANGE, true, false);
    }
}
