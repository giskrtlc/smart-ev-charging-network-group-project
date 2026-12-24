package com.smartev.gateway;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.reactive.server.WebTestClient;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.nio.charset.StandardCharsets;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ApiGatewayTest {

    private static final HttpServer STATION = fakeStationService();

    @Autowired
    WebTestClient client;

    private static HttpServer fakeStationService() {
        try {
            HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            server.createContext("/", exchange -> {
                String auth = exchange.getRequestHeaders().getFirst("Authorization");
                byte[] body = (exchange.getRequestURI().getPath() + "|" + auth).getBytes(StandardCharsets.UTF_8);
                exchange.sendResponseHeaders(200, body.length);
                try (OutputStream out = exchange.getResponseBody()) {
                    out.write(body);
                }
            });
            server.start();
            return server;
        } catch (IOException ex) {
            throw new IllegalStateException(ex);
        }
    }

    private static int unusedPort() {
        try (ServerSocket socket = new ServerSocket(0)) {
            return socket.getLocalPort();
        } catch (IOException ex) {
            throw new IllegalStateException(ex);
        }
    }

    @DynamicPropertySource
    static void routes(DynamicPropertyRegistry registry) {
        String station = "http://127.0.0.1:" + STATION.getAddress().getPort();
        registry.add("STATION_SERVICE_URL", () -> station);
        // Nothing listens on this port: simulates a service that is down.
        String down = "http://127.0.0.1:" + unusedPort();
        registry.add("BILLING_SERVICE_URL", () -> down);
    }

    @AfterAll
    static void stop() {
        STATION.stop(0);
    }

    @Test
    void forwardsPathAndAuthorizationHeader() {
        client.get().uri("/api/stations/5").header("Authorization", "Bearer abc").exchange()
                .expectStatus().isOk()
                .expectBody(String.class).isEqualTo("/api/stations/5|Bearer abc");
        client.get().uri("/docs/station").exchange()
                .expectBody(String.class).isEqualTo("/v3/api-docs|null");
    }

    @Test
    void unavailableServiceYields503Problem() {
        client.get().uri("/api/invoices").exchange()
                .expectStatus().isEqualTo(503)
                .expectHeader().contentType("application/problem+json")
                .expectBody().jsonPath("$.code").isEqualTo("SERVICE_UNAVAILABLE");
    }

    @Test
    void internalEndpointsAreNotRouted() {
        client.post().uri("/internal/reservations/x/charging-claim").exchange()
                .expectStatus().isNotFound();
    }

    @Test
    void allowsConfiguredCorsOriginOnly() {
        client.options().uri("/api/stations")
                .header("Origin", "http://localhost:3000")
                .header("Access-Control-Request-Method", "GET")
                .exchange()
                .expectStatus().isOk()
                .expectHeader().valueEquals("Access-Control-Allow-Origin", "http://localhost:3000");
        client.options().uri("/api/stations")
                .header("Origin", "http://evil.example")
                .header("Access-Control-Request-Method", "GET")
                .exchange()
                .expectStatus().isForbidden();
    }
}
