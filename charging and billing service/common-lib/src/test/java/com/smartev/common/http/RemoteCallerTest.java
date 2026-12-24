package com.smartev.common.http;

import com.smartev.common.error.ApiException;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.client.RestClient;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Verifies timeout, bounded retry and error mapping against a real local HTTP server. */
class RemoteCallerTest {

    private final RemoteCaller caller = new RemoteCaller(new RemoteCallProperties(
            Duration.ofMillis(500), Duration.ofMillis(300), 3, Duration.ofMillis(10)));
    private final AtomicInteger hits = new AtomicInteger();
    private HttpServer server;
    private RestClient client;

    @BeforeEach
    void startServer() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.setExecutor(Executors.newCachedThreadPool());
        server.createContext("/flaky", exchange -> {
            int status = hits.incrementAndGet() < 3 ? 503 : 200;
            byte[] body = "ok".getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(status, body.length);
            try (OutputStream out = exchange.getResponseBody()) {
                out.write(body);
            }
        });
        server.createContext("/missing", exchange -> {
            hits.incrementAndGet();
            byte[] body = "{\"status\":404,\"detail\":\"yok\",\"code\":\"POINT_NOT_FOUND\"}"
                    .getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/problem+json");
            exchange.sendResponseHeaders(404, body.length);
            try (OutputStream out = exchange.getResponseBody()) {
                out.write(body);
            }
        });
        server.createContext("/slow", exchange -> {
            hits.incrementAndGet();
            try {
                Thread.sleep(1500);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            exchange.close();
        });
        server.start();
        client = caller.client("http://127.0.0.1:" + server.getAddress().getPort());
    }

    @AfterEach
    void stopServer() {
        server.stop(0);
    }

    private String get(String path) {
        return client.get().uri(path).retrieve().body(String.class);
    }

    @Test
    void retriesTransientErrorsUntilSuccess() {
        assertThat(caller.execute("station-service", () -> get("/flaky"))).isEqualTo("ok");
        assertThat(hits).hasValue(3);
    }

    @Test
    void doesNotRetryClientErrorsAndKeepsDownstreamCode() {
        assertThatThrownBy(() -> caller.execute("station-service", () -> get("/missing")))
                .isInstanceOfSatisfying(ApiException.class, ex -> {
                    assertThat(ex.getStatus()).isEqualTo(HttpStatus.NOT_FOUND);
                    assertThat(ex.getCode()).isEqualTo("POINT_NOT_FOUND");
                });
        assertThat(hits).hasValue(1);
    }

    @Test
    void readTimeoutIsRetriedBoundedlyThenReportedAsUnavailable() {
        assertThatThrownBy(() -> caller.execute("station-service", () -> get("/slow")))
                .isInstanceOfSatisfying(ApiException.class,
                        ex -> assertThat(ex.getStatus()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE));
        assertThat(hits).hasValue(3);
    }

    @Test
    void unreachableServiceIsReportedAsUnavailable() {
        RestClient dead = caller.client("http://127.0.0.1:1");
        assertThatThrownBy(() -> caller.execute("station-service",
                () -> dead.get().uri("/x").retrieve().body(String.class)))
                .isInstanceOfSatisfying(ApiException.class,
                        ex -> assertThat(ex.getStatus()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE));
    }
}
