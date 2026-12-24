package com.smartev.station.config;

import com.smartev.station.domain.ChargingPoint;
import com.smartev.station.domain.ConnectorType;
import com.smartev.station.domain.PointStatus;
import com.smartev.station.domain.Station;
import com.smartev.station.repository.StationRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.List;

/** Inserts fictional demo stations when the database is empty. */
@Component
@ConditionalOnProperty(name = "app.seed.enabled", havingValue = "true", matchIfMissing = true)
public class DataSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DataSeeder.class);

    private final StationRepository stations;

    public DataSeeder(StationRepository stations) {
        this.stations = stations;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (stations.count() > 0) {
            return;
        }
        List<Station> demo = List.of(
                station("Kadıköy Sahil Şarj Noktası", "Caferağa Mah. Sahil Yolu No:12, Kadıköy", "İstanbul",
                        40.9903, 29.0205,
                        type2("A1", "22", "7.90", PointStatus.AVAILABLE),
                        ccs("A2", "120", "11.50", PointStatus.AVAILABLE),
                        chademo("A3", "50", "10.20", PointStatus.AVAILABLE)),
                station("Ataşehir Kampüs Otoparkı", "Kayışdağı Cad. No:90, Ataşehir", "İstanbul",
                        40.9719, 29.1521,
                        type2("B1", "11", "6.90", PointStatus.AVAILABLE),
                        type2("B2", "22", "7.40", PointStatus.AVAILABLE),
                        ccs("B3", "60", "9.80", PointStatus.OUT_OF_SERVICE)),
                station("Levent Plaza Hızlı Şarj", "Büyükdere Cad. No:185, Şişli", "İstanbul",
                        41.0766, 29.0138,
                        ccs("C1", "180", "12.90", PointStatus.AVAILABLE),
                        ccs("C2", "180", "12.90", PointStatus.AVAILABLE)),
                station("Çankaya Meydan İstasyonu", "Atatürk Bulvarı No:210, Çankaya", "Ankara",
                        39.9043, 32.8597,
                        type2("D1", "22", "7.20", PointStatus.AVAILABLE),
                        ccs("D2", "90", "10.40", PointStatus.AVAILABLE)),
                station("Alsancak Kordon Şarj", "Atatürk Cad. No:148, Konak", "İzmir",
                        38.4382, 27.1428,
                        type2("E1", "22", "7.10", PointStatus.AVAILABLE),
                        chademo("E2", "50", "9.90", PointStatus.AVAILABLE),
                        ccs("E3", "150", "11.90", PointStatus.AVAILABLE)));
        stations.saveAll(demo);
        log.info("Seeded {} demo stations", demo.size());
    }

    private static Station station(String name, String address, String city, double lat, double lng,
                                   ChargingPoint... points) {
        Station station = new Station(name, address, city, lat, lng);
        for (ChargingPoint point : points) {
            station.addPoint(point);
        }
        return station;
    }

    private static ChargingPoint type2(String code, String kw, String price, PointStatus status) {
        return point(code, ConnectorType.TYPE2, kw, price, status);
    }

    private static ChargingPoint ccs(String code, String kw, String price, PointStatus status) {
        return point(code, ConnectorType.CCS, kw, price, status);
    }

    private static ChargingPoint chademo(String code, String kw, String price, PointStatus status) {
        return point(code, ConnectorType.CHADEMO, kw, price, status);
    }

    private static ChargingPoint point(String code, ConnectorType type, String kw, String price,
                                       PointStatus status) {
        return new ChargingPoint(code, type, new BigDecimal(kw), new BigDecimal(price), "TRY", status);
    }
}
