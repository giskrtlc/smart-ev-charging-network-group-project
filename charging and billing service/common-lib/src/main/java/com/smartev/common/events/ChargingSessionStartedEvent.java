package com.smartev.common.events;

import java.time.Instant;
import java.util.UUID;

public record ChargingSessionStartedEvent(
        UUID sessionId,
        UUID reservationId,
        UUID userId,
        Long chargingPointId,
        Instant startedAt) {
}
