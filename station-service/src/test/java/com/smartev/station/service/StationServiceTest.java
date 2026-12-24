package com.smartev.station.service;

import com.smartev.common.error.ApiException;
import com.smartev.station.domain.ChargingPoint;
import com.smartev.station.domain.ConnectorType;
import com.smartev.station.domain.PointStatus;
import com.smartev.station.domain.Station;
import com.smartev.station.dto.StationDtos.StationResponse;
import com.smartev.station.repository.ChargingPointRepository;
import com.smartev.station.repository.StationRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class StationServiceTest {

    @Mock
    StationRepository stations;
    @Mock
    ChargingPointRepository points;
    @InjectMocks
    StationService service;

    private static ChargingPoint point(ConnectorType type, String kw, PointStatus status) {
        return new ChargingPoint("P", type, new BigDecimal(kw), BigDecimal.TEN, "TRY", status);
    }

    private static Station station(String name, double lat, double lng, ChargingPoint... pts) {
        Station station = new Station(name, "adres", "İstanbul", lat, lng);
        for (ChargingPoint p : pts) {
            station.addPoint(p);
        }
        return station;
    }

    private static StationFilter filter(ConnectorType type, boolean available, Double lat, Double lng, Double radius) {
        return new StationFilter(null, type, available, null, lat, lng, radius);
    }

    @Test
    void connectorAndAvailabilityMustMatchTheSamePoint() {
        Station mixed = station("mixed", 41, 29,
                point(ConnectorType.CCS, "50", PointStatus.OCCUPIED),
                point(ConnectorType.TYPE2, "22", PointStatus.AVAILABLE));
        Station ready = station("ready", 41, 29, point(ConnectorType.CCS, "50", PointStatus.AVAILABLE));
        when(stations.findAllByOrderByCityAscNameAsc()).thenReturn(List.of(mixed, ready));

        List<StationResponse> result = service.search(filter(ConnectorType.CCS, true, null, null, null));

        assertThat(result).extracting(StationResponse::name).containsExactly("ready");
    }

    @Test
    void filtersByRadiusAndSortsByDistance() {
        ChargingPoint p = point(ConnectorType.CCS, "50", PointStatus.AVAILABLE);
        Station near = station("near", 41.001, 29.0, p);
        Station farther = station("farther", 41.05, 29.0, point(ConnectorType.CCS, "50", PointStatus.AVAILABLE));
        Station ankara = station("ankara", 39.9, 32.8, point(ConnectorType.CCS, "50", PointStatus.AVAILABLE));
        when(stations.findAllByOrderByCityAscNameAsc()).thenReturn(List.of(ankara, farther, near));

        List<StationResponse> result = service.search(filter(null, false, 41.0, 29.0, 20.0));

        assertThat(result).extracting(StationResponse::name).containsExactly("near", "farther");
        assertThat(result.get(0).distanceKm()).isLessThan(1.0);
    }

    @Test
    void latitudeWithoutLongitudeIsRejected() {
        assertThatThrownBy(() -> service.search(filter(null, false, 41.0, null, null)))
                .isInstanceOf(ApiException.class);
    }

    @Test
    void onlyTheOccupyingSessionCanReleaseAPoint() {
        ChargingPoint point = point(ConnectorType.CCS, "50", PointStatus.AVAILABLE);
        UUID session = UUID.randomUUID();
        point.occupy(session);

        point.release(UUID.randomUUID());
        assertThat(point.getStatus()).isEqualTo(PointStatus.OCCUPIED);

        point.release(session);
        assertThat(point.getStatus()).isEqualTo(PointStatus.AVAILABLE);
    }
}
