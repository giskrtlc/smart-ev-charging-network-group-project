package com.smartev.reservation.domain;

import com.smartev.common.error.ApiException;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

/** Station data is copied at booking time so the agreed price does not change afterwards. */
@Entity
@Table(name = "reservations")
public class Reservation {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "user_id")
    private UUID userId;

    @Column(name = "charging_point_id")
    private Long chargingPointId;

    @Column(name = "station_id")
    private Long stationId;

    @Column(name = "station_name")
    private String stationName;

    @Column(name = "point_code")
    private String pointCode;

    @Column(name = "connector_type")
    private String connectorType;

    @Column(name = "power_kw")
    private BigDecimal powerKw;

    @Column(name = "price_per_kwh")
    private BigDecimal pricePerKwh;

    private String currency;

    @Column(name = "start_time")
    private Instant startTime;

    @Column(name = "end_time")
    private Instant endTime;

    @Enumerated(EnumType.STRING)
    private ReservationStatus status;

    @Column(name = "charging_started_at")
    private Instant chargingStartedAt;

    @Column(name = "created_at")
    private Instant createdAt;

    @Version
    private Long version;

    protected Reservation() {
    }

    public Reservation(UUID userId, Long chargingPointId, Long stationId, String stationName, String pointCode,
                       String connectorType, BigDecimal powerKw, BigDecimal pricePerKwh, String currency,
                       Instant startTime, Instant endTime, ReservationStatus status, Instant createdAt) {
        this.userId = userId;
        this.chargingPointId = chargingPointId;
        this.stationId = stationId;
        this.stationName = stationName;
        this.pointCode = pointCode;
        this.connectorType = connectorType;
        this.powerKw = powerKw;
        this.pricePerKwh = pricePerKwh;
        this.currency = currency;
        this.startTime = startTime;
        this.endTime = endTime;
        this.status = status;
        this.createdAt = createdAt;
    }

    public void confirm() {
        if (status == ReservationStatus.CONFIRMED) {
            return;
        }
        if (status != ReservationStatus.PENDING) {
            throw ApiException.conflict("INVALID_STATE", "Yalnızca beklemedeki rezervasyon onaylanabilir.");
        }
        status = ReservationStatus.CONFIRMED;
    }

    public void cancel() {
        if (status == ReservationStatus.CANCELLED) {
            return;
        }
        if (status == ReservationStatus.COMPLETED) {
            throw ApiException.conflict("INVALID_STATE", "Tamamlanmış rezervasyon iptal edilemez.");
        }
        if (chargingStartedAt != null) {
            throw ApiException.conflict("CHARGING_IN_PROGRESS", "Şarj başlatılmış rezervasyon iptal edilemez.");
        }
        status = ReservationStatus.CANCELLED;
    }

    /** Reserves this booking for a charging session. Repeating the call has no further effect. */
    public void claimForCharging(Instant now, Duration earlyStart) {
        if (status != ReservationStatus.CONFIRMED) {
            throw ApiException.conflict("RESERVATION_NOT_CONFIRMED",
                    "Şarj yalnızca onaylı rezervasyonla başlatılabilir.");
        }
        if (chargingStartedAt != null) {
            return;
        }
        if (now.isBefore(startTime.minus(earlyStart)) || !now.isBefore(endTime)) {
            throw ApiException.conflict("OUTSIDE_RESERVATION_WINDOW",
                    "Şarj yalnızca rezervasyon zaman aralığında başlatılabilir.");
        }
        chargingStartedAt = now;
    }

    public void complete() {
        if (status != ReservationStatus.CANCELLED) {
            status = ReservationStatus.COMPLETED;
        }
    }

    public UUID getId() {
        return id;
    }

    public UUID getUserId() {
        return userId;
    }

    public Long getChargingPointId() {
        return chargingPointId;
    }

    public Long getStationId() {
        return stationId;
    }

    public String getStationName() {
        return stationName;
    }

    public String getPointCode() {
        return pointCode;
    }

    public String getConnectorType() {
        return connectorType;
    }

    public BigDecimal getPowerKw() {
        return powerKw;
    }

    public BigDecimal getPricePerKwh() {
        return pricePerKwh;
    }

    public String getCurrency() {
        return currency;
    }

    public Instant getStartTime() {
        return startTime;
    }

    public Instant getEndTime() {
        return endTime;
    }

    public ReservationStatus getStatus() {
        return status;
    }

    public Instant getChargingStartedAt() {
        return chargingStartedAt;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
