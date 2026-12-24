package com.smartev.reservation.client;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.math.BigDecimal;

/** The part of station-service's point representation this service depends on. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record ChargingPointInfo(Long id, String code, String connectorType, BigDecimal powerKw,
                                BigDecimal pricePerKwh, String currency, String status,
                                Long stationId, String stationName) {
}
