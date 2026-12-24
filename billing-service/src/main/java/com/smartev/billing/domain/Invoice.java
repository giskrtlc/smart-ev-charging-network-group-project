package com.smartev.billing.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "invoices")
public class Invoice {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "session_id", unique = true)
    private UUID sessionId;

    @Column(name = "reservation_id")
    private UUID reservationId;

    @Column(name = "user_id")
    private UUID userId;

    @Column(name = "station_name")
    private String stationName;

    @Column(name = "energy_kwh")
    private BigDecimal energyKwh;

    @Column(name = "price_per_kwh")
    private BigDecimal pricePerKwh;

    private BigDecimal amount;

    private String currency;

    @Enumerated(EnumType.STRING)
    private InvoiceStatus status;

    @Column(name = "payment_reference")
    private String paymentReference;

    @Column(name = "session_started_at")
    private Instant sessionStartedAt;

    @Column(name = "session_ended_at")
    private Instant sessionEndedAt;

    @Column(name = "created_at")
    private Instant createdAt;

    protected Invoice() {
    }

    public Invoice(UUID sessionId, UUID reservationId, UUID userId, String stationName, BigDecimal energyKwh,
                   BigDecimal pricePerKwh, BigDecimal amount, String currency, String paymentReference,
                   Instant sessionStartedAt, Instant sessionEndedAt) {
        this.sessionId = sessionId;
        this.reservationId = reservationId;
        this.userId = userId;
        this.stationName = stationName;
        this.energyKwh = energyKwh;
        this.pricePerKwh = pricePerKwh;
        this.amount = amount;
        this.currency = currency;
        this.status = InvoiceStatus.PAID;
        this.paymentReference = paymentReference;
        this.sessionStartedAt = sessionStartedAt;
        this.sessionEndedAt = sessionEndedAt;
        this.createdAt = Instant.now();
    }

    public UUID getId() {
        return id;
    }

    public UUID getSessionId() {
        return sessionId;
    }

    public UUID getReservationId() {
        return reservationId;
    }

    public UUID getUserId() {
        return userId;
    }

    public String getStationName() {
        return stationName;
    }

    public BigDecimal getEnergyKwh() {
        return energyKwh;
    }

    public BigDecimal getPricePerKwh() {
        return pricePerKwh;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public String getCurrency() {
        return currency;
    }

    public InvoiceStatus getStatus() {
        return status;
    }

    public String getPaymentReference() {
        return paymentReference;
    }

    public Instant getSessionStartedAt() {
        return sessionStartedAt;
    }

    public Instant getSessionEndedAt() {
        return sessionEndedAt;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
