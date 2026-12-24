package com.smartev.charging.domain;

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
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "charging_sessions")
public class ChargingSession {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "reservation_id")
    private UUID reservationId;

    @Column(name = "user_id")
    private UUID userId;

    @Column(name = "charging_point_id")
    private Long chargingPointId;

    @Column(name = "station_name")
    private String stationName;

    @Column(name = "point_code")
    private String pointCode;

    @Column(name = "power_kw")
    private BigDecimal powerKw;

    @Column(name = "price_per_kwh")
    private BigDecimal pricePerKwh;

    private String currency;

    @Enumerated(EnumType.STRING)
    private SessionStatus status;

    @Column(name = "started_at")
    private Instant startedAt;

    @Column(name = "stopped_at")
    private Instant stoppedAt;

    /** Simulated charging time, consistent with {@link #energyKwh}. */
    @Column(name = "duration_seconds")
    private Long durationSeconds;

    @Column(name = "energy_kwh")
    private BigDecimal energyKwh;

    @Version
    private Long version;

    protected ChargingSession() {
    }

    public ChargingSession(UUID reservationId, UUID userId, Long chargingPointId, String stationName,
                           String pointCode, BigDecimal powerKw, BigDecimal pricePerKwh, String currency,
                           Instant startedAt) {
        this.reservationId = reservationId;
        this.userId = userId;
        this.chargingPointId = chargingPointId;
        this.stationName = stationName;
        this.pointCode = pointCode;
        this.powerKw = powerKw;
        this.pricePerKwh = pricePerKwh;
        this.currency = currency;
        this.startedAt = startedAt;
        this.status = SessionStatus.ACTIVE;
    }

    public void complete(Instant stoppedAt, long durationSeconds, BigDecimal energyKwh) {
        if (status != SessionStatus.ACTIVE) {
            throw new IllegalStateException("Session is not active");
        }
        this.status = SessionStatus.COMPLETED;
        this.stoppedAt = stoppedAt;
        this.durationSeconds = durationSeconds;
        this.energyKwh = energyKwh;
    }

    public UUID getId() {
        return id;
    }

    public UUID getReservationId() {
        return reservationId;
    }

    public UUID getUserId() {
        return userId;
    }

    public Long getChargingPointId() {
        return chargingPointId;
    }

    public String getStationName() {
        return stationName;
    }

    public String getPointCode() {
        return pointCode;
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

    public SessionStatus getStatus() {
        return status;
    }

    public Instant getStartedAt() {
        return startedAt;
    }

    public Instant getStoppedAt() {
        return stoppedAt;
    }

    public Long getDurationSeconds() {
        return durationSeconds;
    }

    public BigDecimal getEnergyKwh() {
        return energyKwh;
    }
}
