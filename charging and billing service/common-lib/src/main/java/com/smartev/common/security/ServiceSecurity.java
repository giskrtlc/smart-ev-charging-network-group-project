package com.smartev.common.security;

import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.annotation.web.configurers.AuthorizeHttpRequestsConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.SecurityFilterChain;

import java.util.function.Consumer;

/** Stateless JWT resource-server setup shared by all backend services. */
public class ServiceSecurity {

    private final JwtAuthenticationConverter jwtAuthenticationConverter;
    private final SecurityProblemHandler problemHandler;

    public ServiceSecurity(JwtAuthenticationConverter jwtAuthenticationConverter,
                           SecurityProblemHandler problemHandler) {
        this.jwtAuthenticationConverter = jwtAuthenticationConverter;
        this.problemHandler = problemHandler;
    }

    /**
     * @param rules service specific public/role rules; everything not matched requires authentication
     */
    public SecurityFilterChain build(
            HttpSecurity http,
            Consumer<AuthorizeHttpRequestsConfigurer<HttpSecurity>.AuthorizationManagerRequestMatcherRegistry> rules)
            throws Exception {
        http.csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> {
                    auth.requestMatchers("/actuator/health", "/actuator/health/**",
                            "/v3/api-docs", "/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html",
                            "/error").permitAll();
                    rules.accept(auth);
                    auth.anyRequest().authenticated();
                })
                .oauth2ResourceServer(oauth -> oauth
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(jwtAuthenticationConverter))
                        .authenticationEntryPoint(problemHandler)
                        .accessDeniedHandler(problemHandler))
                .exceptionHandling(e -> e
                        .authenticationEntryPoint(problemHandler)
                        .accessDeniedHandler(problemHandler));
        return http.build();
    }
}
