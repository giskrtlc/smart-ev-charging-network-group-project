package com.smartev.billing.dto;

import com.smartev.billing.domain.Invoice;
import com.smartev.billing.domain.InvoiceStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record InvoiceResponse(UUID id, UUID sessionId, UUID reservationId, String stationName,
                              BigDecimal energyKwh, BigDecimal pricePerKwh, BigDecimal amount, String currency,
                              InvoiceStatus status, String paymentReference, Instant sessionStartedAt,
                              Instant sessionEndedAt, Instant createdAt) {

    public static InvoiceResponse from(Invoice i) {
        return new InvoiceResponse(i.getId(), i.getSessionId(), i.getReservationId(), i.getStationName(),
                i.getEnergyKwh(), i.getPricePerKwh(), i.getAmount(), i.getCurrency(), i.getStatus(),
                i.getPaymentReference(), i.getSessionStartedAt(), i.getSessionEndedAt(), i.getCreatedAt());
    }
}
