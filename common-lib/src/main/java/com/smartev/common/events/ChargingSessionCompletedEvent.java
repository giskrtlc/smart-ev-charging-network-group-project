package com.smartev.common.events;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** The {@code ChargingSessionCompleted} domain event. The price is the one agreed at reservation time. */
public record ChargingSessionCompletedEvent(
        UUID sessionId,
        UUID reservationId,
        UUID userId,
        Long chargingPointId,
        String stationName,
        Instant startedAt,
        Instant stoppedAt,
        long durationSeconds,
        BigDecimal energyKwh,
        BigDecimal pricePerKwh,
        String currency) {
}
