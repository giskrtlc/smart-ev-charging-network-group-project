package com.smartev.common.http;

import com.smartev.common.error.ApiException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.net.http.HttpClient;
import java.util.function.Supplier;

/**
 * Synchronous service-to-service calls with timeouts, bounded retry and uniform error mapping.
 * Only transient failures (I/O errors, timeouts, 502/503/504) are retried, so it must only be used
 * for idempotent operations.
 */
public class RemoteCaller {

    private static final Logger log = LoggerFactory.getLogger(RemoteCaller.class);

    private final RemoteCallProperties properties;

    public RemoteCaller(RemoteCallProperties properties) {
        this.properties = properties;
    }

    public RestClient client(String baseUrl) {
        HttpClient httpClient = HttpClient.newBuilder()
                .version(HttpClient.Version.HTTP_1_1)
                .connectTimeout(properties.connectTimeout())
                .build();
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(httpClient);
        factory.setReadTimeout(properties.readTimeout());
        return RestClient.builder().baseUrl(baseUrl).requestFactory(factory).build();
    }

    public <T> T execute(String serviceName, Supplier<T> call) {
        RestClientException lastFailure = null;
        for (int attempt = 1; attempt <= properties.maxAttempts(); attempt++) {
            try {
                return call.get();
            } catch (HttpClientErrorException ex) {
                throw translate(ex);
            } catch (HttpServerErrorException ex) {
                if (!isTransient(ex.getStatusCode())) {
                    throw new ApiException(HttpStatus.BAD_GATEWAY, "UPSTREAM_ERROR",
                            serviceName + " isteği işleyemedi.");
                }
                lastFailure = ex;
            } catch (ResourceAccessException ex) {
                lastFailure = ex;
            } catch (RestClientException ex) {
                log.error("Unreadable response from {}", serviceName, ex);
                throw new ApiException(HttpStatus.BAD_GATEWAY, "UPSTREAM_ERROR",
                        serviceName + " geçersiz bir yanıt döndürdü.");
            }
            log.warn("Call to {} failed (attempt {}/{}): {}", serviceName, attempt,
                    properties.maxAttempts(), lastFailure.getMessage());
            if (attempt < properties.maxAttempts()) {
                sleep(properties.backoff().toMillis() * attempt);
            }
        }
        throw ApiException.serviceUnavailable("SERVICE_UNAVAILABLE",
                serviceName + " şu anda ulaşılamıyor, lütfen daha sonra tekrar deneyin.");
    }

    private static boolean isTransient(HttpStatusCode status) {
        int value = status.value();
        return value == 502 || value == 503 || value == 504;
    }

    /** Passes the downstream 4xx status and message through to our caller. */
    private static ApiException translate(HttpClientErrorException ex) {
        HttpStatus status = HttpStatus.valueOf(ex.getStatusCode().value());
        String code = status.name();
        String detail = status.getReasonPhrase();
        try {
            ProblemDetail problem = ex.getResponseBodyAs(new ParameterizedTypeReference<ProblemDetail>() {
            });
            if (problem != null) {
                if (problem.getDetail() != null) {
                    detail = problem.getDetail();
                }
                if (problem.getProperties() != null && problem.getProperties().get("code") != null) {
                    code = problem.getProperties().get("code").toString();
                }
            }
        } catch (RuntimeException ignored) {
            // Body was not a problem document; keep the status based defaults.
        }
        return new ApiException(status, code, detail);
    }

    private static void sleep(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw ApiException.serviceUnavailable("INTERRUPTED", "İstek kesintiye uğradı.");
        }
    }
}
