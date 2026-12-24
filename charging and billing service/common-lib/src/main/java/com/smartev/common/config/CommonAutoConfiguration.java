package com.smartev.common.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartev.common.error.GlobalExceptionHandler;
import com.smartev.common.http.RemoteCallProperties;
import com.smartev.common.http.RemoteCaller;
import com.smartev.common.security.JwtProperties;
import com.smartev.common.security.SecurityProblemHandler;
import com.smartev.common.security.ServiceSecurity;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.servers.Server;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.security.servlet.SecurityAutoConfiguration;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;

import java.util.List;

@AutoConfiguration(before = SecurityAutoConfiguration.class)
@EnableConfigurationProperties({JwtProperties.class, RemoteCallProperties.class})
@Import(GlobalExceptionHandler.class)
public class CommonAutoConfiguration {

    @Bean
    JwtDecoder jwtDecoder(JwtProperties properties) {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withSecretKey(properties.key())
                .macAlgorithm(MacAlgorithm.HS256)
                .build();
        decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(
                JwtValidators.createDefaultWithIssuer(properties.issuer())));
        return decoder;
    }

    @Bean
    JwtAuthenticationConverter jwtAuthenticationConverter() {
        JwtGrantedAuthoritiesConverter authorities = new JwtGrantedAuthoritiesConverter();
        authorities.setAuthoritiesClaimName("roles");
        authorities.setAuthorityPrefix("ROLE_");
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(authorities);
        return converter;
    }

    @Bean
    SecurityProblemHandler securityProblemHandler(ObjectMapper objectMapper) {
        return new SecurityProblemHandler(objectMapper);
    }

    @Bean
    ServiceSecurity serviceSecurity(JwtAuthenticationConverter converter, SecurityProblemHandler handler) {
        return new ServiceSecurity(converter, handler);
    }

    @Bean
    RemoteCaller remoteCaller(RemoteCallProperties properties) {
        return new RemoteCaller(properties);
    }

    @Bean
    OpenAPI openApi(@Value("${spring.application.name:service}") String name) {
        return new OpenAPI()
                .info(new Info().title(name + " API").version("1.0.0"))
                // Relative server URL so "Try it out" also works through the API gateway.
                .servers(List.of(new Server().url("/")))
                .components(new Components().addSecuritySchemes("bearerAuth",
                        new SecurityScheme().type(SecurityScheme.Type.HTTP).scheme("bearer").bearerFormat("JWT")))
                .addSecurityItem(new SecurityRequirement().addList("bearerAuth"));
    }
}
