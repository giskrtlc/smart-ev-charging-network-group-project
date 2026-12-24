package com.smartev.station.service;

import com.smartev.station.domain.ConnectorType;

import java.math.BigDecimal;

public record StationFilter(String city, ConnectorType connectorType, boolean availableOnly,
                            BigDecimal minPowerKw, Double latitude, Double longitude, Double radiusKm) {
}
