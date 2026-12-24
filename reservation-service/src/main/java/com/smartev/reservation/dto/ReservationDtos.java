package com.smartev.reservation.dto;

import com.smartev.reservation.domain.Reservation;
import com.smartev.reservation.domain.ReservationStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public final class ReservationDtos {

    private ReservationDtos() {
    }

    /**
     * @param autoConfirm when false the reservation stays PENDING (slot held) until confirmed; default true
     */
    public record CreateReservationRequest(
            @NotNull @Positive Long chargingPointId,
            @NotNull Instant startTime,
            @NotNull Instant endTime,
            Boolean autoConfirm) {
    }

    public record ReservationResponse(UUID id, UUID userId, Long chargingPointId, Long stationId,
                                      String stationName, String pointCode, String connectorType,
                                      BigDecimal powerKw, BigDecimal pricePerKwh, String currency,
                                      Instant startTime, Instant endTime, ReservationStatus status,
                                      Instant chargingStartedAt, Instant createdAt) {

        public static ReservationResponse from(Reservation r) {
            return new ReservationResponse(r.getId(), r.getUserId(), r.getChargingPointId(), r.getStationId(),
                    r.getStationName(), r.getPointCode(), r.getConnectorType(), r.getPowerKw(),
                    r.getPricePerKwh(), r.getCurrency(), r.getStartTime(), r.getEndTime(), r.getStatus(),
                    r.getChargingStartedAt(), r.getCreatedAt());
        }
    }

    /** A taken time slot, without any information about who booked it. */
    public record BusySlot(Instant startTime, Instant endTime) {
    }
}
