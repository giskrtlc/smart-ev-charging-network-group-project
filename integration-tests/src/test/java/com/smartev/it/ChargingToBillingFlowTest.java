package com.smartev.it;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import com.smartev.billing.BillingServiceApplication;
import com.smartev.charging.ChargingServiceApplication;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.testcontainers.containers.RabbitMQContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.io.IOException;
import java.io.OutputStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Date;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

/**
 * Boots the real charging-service and billing-service against a real RabbitMQ and verifies
 * REST call -> outbox -> ChargingSessionCompleted -> invoice. Only reservation-service is faked.
 */
@Testcontainers(disabledWithoutDocker = true)
class ChargingToBillingFlowTest {

    private static final String SECRET = "integration-test-secret-key-long-enough-123456";

    @Container
    static final RabbitMQContainer RABBIT = new RabbitMQContainer("rabbitmq:4.1-management-alpine");

    private static final HttpClient HTTP = HttpClient.newHttpClient();
    private static final ObjectMapper JSON = new ObjectMapper();

    private static HttpServer reservationStub;
    private static ConfigurableApplicationContext billing;
    private static ConfigurableApplicationContext charging;

    @BeforeAll
    static void start() throws IOException {
        reservationStub = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        reservationStub.createContext("/internal/reservations/", exchange -> {
            String id = exchange.getRequestURI().getPath().split("/")[3];
            byte[] body = ("""
                    {"id":"%s","chargingPointId":1,"stationName":"IT","pointCode":"A1","powerKw":50,
                     "pricePerKwh":9.50,"currency":"TRY","status":"CONFIRMED"}""").formatted(id)
                    .getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, body.length);
            try (OutputStream out = exchange.getResponseBody()) {
                out.write(body);
            }
        });
        reservationStub.start();

        // Billing first, so that its queue is bound before anything is published.
        billing = run(BillingServiceApplication.class, "it-billing.yml");
        charging = run(ChargingServiceApplication.class, "it-charging.yml",
                "--app.reservation-service.url=http://127.0.0.1:" + reservationStub.getAddress().getPort());
    }

    private static ConfigurableApplicationContext run(Class<?> application, String config, String... extra) {
        String[] common = {
                "--spring.config.location=classpath:/" + config,
                "--server.port=0",
                "--spring.rabbitmq.host=" + RABBIT.getHost(),
                "--spring.rabbitmq.port=" + RABBIT.getAmqpPort(),
                "--spring.rabbitmq.username=" + RABBIT.getAdminUsername(),
                "--spring.rabbitmq.password=" + RABBIT.getAdminPassword(),
                "--app.jwt.secret=" + SECRET,
                "--spring.jmx.enabled=false"};
        String[] args = java.util.stream.Stream.concat(java.util.Arrays.stream(common), java.util.Arrays.stream(extra))
                .toArray(String[]::new);
        return new SpringApplicationBuilder(application).run(args);
    }

    @AfterAll
    static void stop() {
        if (charging != null) {
            charging.close();
        }
        if (billing != null) {
            billing.close();
        }
        if (reservationStub != null) {
            reservationStub.stop(0);
        }
    }

    @Test
    void stoppingASessionProducesExactlyOneMatchingInvoice() throws Exception {
        String token = token(UUID.randomUUID());
        JsonNode session = post(charging, "/api/sessions", token,
                "{\"reservationId\":\"" + UUID.randomUUID() + "\"}", 201);
        String sessionId = session.get("id").asText();

        Thread.sleep(1000); // draw some simulated energy
        JsonNode stopped = post(charging, "/api/sessions/" + sessionId + "/stop", token, "", 200);
        BigDecimal energy = stopped.get("energyKwh").decimalValue();
        assertThat(energy).isPositive();

        await().atMost(Duration.ofSeconds(20)).untilAsserted(() ->
                assertThat(get(billing, "/api/invoices/session/" + sessionId, token).statusCode()).isEqualTo(200));

        JsonNode invoices = JSON.readTree(get(billing, "/api/invoices", token).body());
        assertThat(invoices).hasSize(1);
        assertThat(invoices.get(0).get("amount").decimalValue()).isEqualByComparingTo(
                energy.multiply(new BigDecimal("9.50")).setScale(2, RoundingMode.HALF_UP));
    }

    private static URI url(ConfigurableApplicationContext context, String path) {
        return URI.create("http://127.0.0.1:" + context.getEnvironment().getProperty("local.server.port") + path);
    }

    private static JsonNode post(ConfigurableApplicationContext context, String path, String token, String body,
                                 int expectedStatus) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(url(context, path))
                .header("Authorization", "Bearer " + token)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();
        HttpResponse<String> response = HTTP.send(request, HttpResponse.BodyHandlers.ofString());
        assertThat(response.statusCode()).as(response.body()).isEqualTo(expectedStatus);
        return JSON.readTree(response.body());
    }

    private static HttpResponse<String> get(ConfigurableApplicationContext context, String path, String token)
            throws Exception {
        HttpRequest request = HttpRequest.newBuilder(url(context, path))
                .header("Authorization", "Bearer " + token)
                .build();
        return HTTP.send(request, HttpResponse.BodyHandlers.ofString());
    }

    private static String token(UUID userId) throws JOSEException {
        SignedJWT jwt = new SignedJWT(new JWSHeader(JWSAlgorithm.HS256), new JWTClaimsSet.Builder()
                .issuer("smart-ev-auth")
                .subject(userId.toString())
                .claim("roles", java.util.List.of("USER"))
                .expirationTime(new Date(System.currentTimeMillis() + 60_000))
                .build());
        jwt.sign(new MACSigner(SECRET.getBytes(StandardCharsets.UTF_8)));
        return jwt.serialize();
    }
}
