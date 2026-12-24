package com.smartev.station.dto;

import com.smartev.station.domain.ChargingPoint;
import com.smartev.station.domain.ConnectorType;
import com.smartev.station.domain.PointStatus;
import com.smartev.station.domain.Station;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.List;

public final class StationDtos {

    private StationDtos() {
    }

    public record PointResponse(Long id, String code, ConnectorType connectorType, BigDecimal powerKw,
                                BigDecimal pricePerKwh, String currency, PointStatus status) {

        public static PointResponse from(ChargingPoint p) {
            return new PointResponse(p.getId(), p.getCode(), p.getConnectorType(), p.getPowerKw(),
                    p.getPricePerKwh(), p.getCurrency(), p.getStatus());
        }
    }

    public record StationResponse(Long id, String name, String address, String city, double latitude,
                                  double longitude, Double distanceKm, int availablePoints,
                                  List<PointResponse> points) {

        public static StationResponse from(Station s, Double distanceKm) {
            List<PointResponse> points = s.getPoints().stream().map(PointResponse::from).toList();
            int available = (int) points.stream().filter(p -> p.status() == PointStatus.AVAILABLE).count();
            return new StationResponse(s.getId(), s.getName(), s.getAddress(), s.getCity(), s.getLatitude(),
                    s.getLongitude(), distanceKm, available, points);
        }
    }

    /** A single charging point together with the station data other services need. */
    public record PointDetailResponse(Long id, String code, ConnectorType connectorType, BigDecimal powerKw,
                                      BigDecimal pricePerKwh, String currency, PointStatus status,
                                      Long stationId, String stationName) {

        public static PointDetailResponse from(ChargingPoint p) {
            return new PointDetailResponse(p.getId(), p.getCode(), p.getConnectorType(), p.getPowerKw(),
                    p.getPricePerKwh(), p.getCurrency(), p.getStatus(),
                    p.getStation().getId(), p.getStation().getName());
        }
    }

    public record CreatePointRequest(
            @NotBlank @Size(max = 20) String code,
            @NotNull ConnectorType connectorType,
            @NotNull @DecimalMin("1") @DecimalMax("1000") BigDecimal powerKw,
            @NotNull @DecimalMin("0") @DecimalMax("1000") BigDecimal pricePerKwh) {
    }

    public record CreateStationRequest(
            @NotBlank @Size(max = 120) String name,
            @NotBlank @Size(max = 250) String address,
            @NotBlank @Size(max = 80) String city,
            @NotNull @DecimalMin("-90") @DecimalMax("90") Double latitude,
            @NotNull @DecimalMin("-180") @DecimalMax("180") Double longitude,
            @NotEmpty List<@Valid CreatePointRequest> points) {
    }

    public record UpdateStatusRequest(@NotNull PointStatus status) {
    }
}
