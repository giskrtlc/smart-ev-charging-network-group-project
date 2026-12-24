package com.smartev.station.service;

import com.smartev.common.error.ApiException;
import com.smartev.station.domain.ChargingPoint;
import com.smartev.station.domain.PointStatus;
import com.smartev.station.domain.Station;
import com.smartev.station.dto.StationDtos.CreateStationRequest;
import com.smartev.station.dto.StationDtos.PointDetailResponse;
import com.smartev.station.dto.StationDtos.StationResponse;
import com.smartev.station.repository.ChargingPointRepository;
import com.smartev.station.repository.StationRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
public class StationService {

    private static final double EARTH_RADIUS_KM = 6371.0;

    private final StationRepository stations;
    private final ChargingPointRepository points;

    public StationService(StationRepository stations, ChargingPointRepository points) {
        this.stations = stations;
        this.points = points;
    }

    public List<StationResponse> search(StationFilter filter) {
        boolean byDistance = filter.latitude() != null || filter.longitude() != null || filter.radiusKm() != null;
        if (byDistance && (filter.latitude() == null || filter.longitude() == null)) {
            throw ApiException.badRequest("INVALID_LOCATION", "Konum filtresi için lat ve lng birlikte verilmeli.");
        }
        List<StationResponse> result = stations.findAllByOrderByCityAscNameAsc().stream()
                .filter(s -> filter.city() == null || filter.city().isBlank()
                        || s.getCity().equalsIgnoreCase(filter.city().trim()))
                // Point filters must all be satisfied by one and the same charging point.
                .filter(s -> s.getPoints().stream().anyMatch(p -> matches(p, filter)))
                .map(s -> StationResponse.from(s, byDistance ? distance(filter, s) : null))
                .filter(r -> filter.radiusKm() == null || r.distanceKm() <= filter.radiusKm())
                .toList();
        return byDistance
                ? result.stream().sorted(Comparator.comparing(StationResponse::distanceKm)).toList()
                : result;
    }

    public StationResponse get(Long id) {
        return stations.findWithPointsById(id)
                .map(s -> StationResponse.from(s, null))
                .orElseThrow(() -> ApiException.notFound("STATION_NOT_FOUND", "İstasyon bulunamadı."));
    }

    public PointDetailResponse getPoint(Long pointId) {
        return PointDetailResponse.from(findPoint(pointId));
    }

    @Transactional
    public StationResponse create(CreateStationRequest request) {
        if (stations.existsByName(request.name())) {
            throw ApiException.conflict("STATION_EXISTS", "Bu adda bir istasyon zaten var.");
        }
        long distinctCodes = request.points().stream().map(p -> p.code()).distinct().count();
        if (distinctCodes != request.points().size()) {
            throw ApiException.badRequest("DUPLICATE_POINT_CODE", "Şarj noktası kodları benzersiz olmalı.");
        }
        Station station = new Station(request.name(), request.address(), request.city(),
                request.latitude(), request.longitude());
        request.points().forEach(p -> station.addPoint(new ChargingPoint(p.code(), p.connectorType(),
                p.powerKw(), p.pricePerKwh(), "TRY", PointStatus.AVAILABLE)));
        return StationResponse.from(stations.save(station), null);
    }

    @Transactional
    public PointDetailResponse updateStatus(Long pointId, PointStatus status) {
        ChargingPoint point = findPoint(pointId);
        point.changeStatus(status);
        return PointDetailResponse.from(point);
    }

    @Transactional
    public void occupy(Long pointId, UUID sessionId) {
        points.findById(pointId).ifPresent(p -> p.occupy(sessionId));
    }

    @Transactional
    public void release(Long pointId, UUID sessionId) {
        points.findById(pointId).ifPresent(p -> p.release(sessionId));
    }

    private ChargingPoint findPoint(Long pointId) {
        return points.findWithStationById(pointId)
                .orElseThrow(() -> ApiException.notFound("POINT_NOT_FOUND", "Şarj noktası bulunamadı."));
    }

    private static boolean matches(ChargingPoint point, StationFilter filter) {
        return (filter.connectorType() == null || point.getConnectorType() == filter.connectorType())
                && (!filter.availableOnly() || point.getStatus() == PointStatus.AVAILABLE)
                && (filter.minPowerKw() == null || point.getPowerKw().compareTo(filter.minPowerKw()) >= 0);
    }

    /** Haversine distance, rounded to 100 m. */
    static double distance(StationFilter from, Station to) {
        double latDelta = Math.toRadians(to.getLatitude() - from.latitude());
        double lonDelta = Math.toRadians(to.getLongitude() - from.longitude());
        double a = Math.pow(Math.sin(latDelta / 2), 2)
                + Math.cos(Math.toRadians(from.latitude())) * Math.cos(Math.toRadians(to.getLatitude()))
                * Math.pow(Math.sin(lonDelta / 2), 2);
        double km = 2 * EARTH_RADIUS_KM * Math.asin(Math.sqrt(a));
        return Math.round(km * 10) / 10.0;
    }
}
