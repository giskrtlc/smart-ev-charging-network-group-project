package com.smartev.reservation.client;

import com.smartev.common.http.RemoteCaller;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component
public class StationClient {

    private final RemoteCaller remoteCaller;
    private final RestClient restClient;

    public StationClient(RemoteCaller remoteCaller, @Value("${app.station-service.url}") String baseUrl) {
        this.remoteCaller = remoteCaller;
        this.restClient = remoteCaller.client(baseUrl);
    }

    public ChargingPointInfo getPoint(Long pointId) {
        return remoteCaller.execute("station-service", () -> restClient.get()
                .uri("/api/stations/points/{id}", pointId)
                .retrieve()
                .body(ChargingPointInfo.class));
    }
}
