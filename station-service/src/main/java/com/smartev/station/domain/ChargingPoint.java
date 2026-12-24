package com.smartev.station.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.util.UUID;

@Entity
@Table(name = "charging_points")
public class ChargingPoint {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "station_id")
    private Station station;

    private String code;

    @Enumerated(EnumType.STRING)
    @Column(name = "connector_type")
    private ConnectorType connectorType;

    @Column(name = "power_kw")
    private BigDecimal powerKw;

    @Column(name = "price_per_kwh")
    private BigDecimal pricePerKwh;

    private String currency;

    @Enumerated(EnumType.STRING)
    private PointStatus status;

    @Column(name = "active_session_id")
    private UUID activeSessionId;

    protected ChargingPoint() {
    }

    public ChargingPoint(String code, ConnectorType connectorType, BigDecimal powerKw,
                         BigDecimal pricePerKwh, String currency, PointStatus status) {
        this.code = code;
        this.connectorType = connectorType;
        this.powerKw = powerKw;
        this.pricePerKwh = pricePerKwh;
        this.currency = currency;
        this.status = status;
    }

    void assignTo(Station station) {
        this.station = station;
    }

    public void occupy(UUID sessionId) {
        this.activeSessionId = sessionId;
        this.status = PointStatus.OCCUPIED;
    }

    /** Releases the point only if the given session is the one occupying it. */
    public void release(UUID sessionId) {
        if (sessionId.equals(activeSessionId)) {
            this.activeSessionId = null;
            if (status == PointStatus.OCCUPIED) {
                this.status = PointStatus.AVAILABLE;
            }
        }
    }

    public void changeStatus(PointStatus newStatus) {
        this.status = newStatus;
        if (newStatus == PointStatus.AVAILABLE) {
            this.activeSessionId = null;
        }
    }

    public Long getId() {
        return id;
    }

    public Station getStation() {
        return station;
    }

    public String getCode() {
        return code;
    }

    public ConnectorType getConnectorType() {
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

    public PointStatus getStatus() {
        return status;
    }
}
