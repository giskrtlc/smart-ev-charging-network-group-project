package com.smartev.common.http;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

@ConfigurationProperties("app.http")
public record RemoteCallProperties(Duration connectTimeout, Duration readTimeout,
                                   int maxAttempts, Duration backoff) {

    public RemoteCallProperties {
        connectTimeout = connectTimeout == null ? Duration.ofSeconds(2) : connectTimeout;
        readTimeout = readTimeout == null ? Duration.ofSeconds(3) : readTimeout;
        maxAttempts = maxAttempts <= 0 ? 3 : maxAttempts;
        backoff = backoff == null ? Duration.ofMillis(200) : backoff;
    }
}
