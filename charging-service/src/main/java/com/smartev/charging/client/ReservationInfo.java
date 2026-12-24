package com.smartev.charging.client;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.math.BigDecimal;
import java.util.UUID;

/** The part of reservation-service's representation this service depends on. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record ReservationInfo(UUID id, Long chargingPointId, String stationName, String pointCode,
                              BigDecimal powerKw, BigDecimal pricePerKwh, String currency, String status) {
}
