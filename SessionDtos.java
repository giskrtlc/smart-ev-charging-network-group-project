package com.smartev.charging.dto;

import com.smartev.charging.domain.ChargingSession;
import com.smartev.charging.domain.SessionStatus;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public final class SessionDtos {

    private SessionDtos() {
    }

    public record StartSessionRequest(@NotNull UUID reservationId) {
    }

    public record SessionResponse(UUID id, UUID reservationId, Long chargingPointId, String stationName,
                                  String pointCode, BigDecimal powerKw, BigDecimal pricePerKwh, String currency,
                                  SessionStatus status, Instant startedAt, Instant stoppedAt,
                                  Long durationSeconds, BigDecimal energyKwh) {

        public static SessionResponse from(ChargingSession s) {
            return new SessionResponse(s.getId(), s.getReservationId(), s.getChargingPointId(),
                    s.getStationName(), s.getPointCode(), s.getPowerKw(), s.getPricePerKwh(), s.getCurrency(),
                    s.getStatus(), s.getStartedAt(), s.getStoppedAt(), s.getDurationSeconds(), s.getEnergyKwh());
        }
    }
}
