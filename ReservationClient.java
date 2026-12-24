package com.smartev.charging.client;

import com.smartev.common.http.RemoteCaller;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.UUID;

/** Calls reservation-service with the end user's token, so ownership is enforced there. */
@Component
public class ReservationClient {

    private static final String SERVICE = "reservation-service";

    private final RemoteCaller remoteCaller;
    private final RestClient restClient;

    public ReservationClient(RemoteCaller remoteCaller, @Value("${app.reservation-service.url}") String baseUrl) {
        this.remoteCaller = remoteCaller;
        this.restClient = remoteCaller.client(baseUrl);
    }

    public ReservationInfo get(UUID reservationId, String token) {
        return remoteCaller.execute(SERVICE, () -> restClient.get()
                .uri("/internal/reservations/{id}", reservationId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .retrieve()
                .body(ReservationInfo.class));
    }

    /** Idempotent on the server side, therefore safe to retry. */
    public ReservationInfo claimForCharging(UUID reservationId, String token) {
        return remoteCaller.execute(SERVICE, () -> restClient.post()
                .uri("/internal/reservations/{id}/charging-claim", reservationId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .retrieve()
                .body(ReservationInfo.class));
    }
}
