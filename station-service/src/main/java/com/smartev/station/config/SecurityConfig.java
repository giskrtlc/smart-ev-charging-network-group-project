package com.smartev.station.config;

import com.smartev.common.security.ServiceSecurity;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
@EnableMethodSecurity
public class SecurityConfig {

    @Bean
    SecurityFilterChain filterChain(HttpSecurity http, ServiceSecurity security) throws Exception {
        // Station data is public to read; writes are restricted by @PreAuthorize.
        return security.build(http, auth -> auth
                .requestMatchers(HttpMethod.GET, "/api/stations", "/api/stations/**").permitAll());
    }
}
