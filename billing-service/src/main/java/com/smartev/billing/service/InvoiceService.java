package com.smartev.billing.service;

import com.smartev.billing.domain.Invoice;
import com.smartev.billing.repository.InvoiceRepository;
import com.smartev.common.error.ApiException;
import com.smartev.common.events.ChargingSessionCompletedEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
public class InvoiceService {

    private static final Logger log = LoggerFactory.getLogger(InvoiceService.class);

    private final InvoiceRepository invoices;

    public InvoiceService(InvoiceRepository invoices) {
        this.invoices = invoices;
    }

    /**
     * Idempotent: a redelivered event returns the invoice created the first time.
     *
     * @throws IllegalArgumentException if the event is incomplete (the message is then dead-lettered)
     */
    public Invoice createFrom(ChargingSessionCompletedEvent event) {
        validate(event);
        Optional<Invoice> existing = invoices.findBySessionId(event.sessionId());
        if (existing.isPresent()) {
            log.info("Duplicate event for session {} ignored", event.sessionId());
            return existing.get();
        }
        BigDecimal amount = event.energyKwh().multiply(event.pricePerKwh()).setScale(2, RoundingMode.HALF_UP);
        try {
            // The payment is simulated: every invoice is settled immediately.
            Invoice invoice = invoices.saveAndFlush(new Invoice(event.sessionId(), event.reservationId(),
                    event.userId(), event.stationName(), event.energyKwh(), event.pricePerKwh(), amount,
                    event.currency(), "SIM-" + UUID.randomUUID(), event.startedAt(), event.stoppedAt()));
            log.info("Invoice {} created for session {}", invoice.getId(), event.sessionId());
            return invoice;
        } catch (DataIntegrityViolationException ex) {
            // Two consumers processed the same event at once; the unique constraint kept one invoice.
            return invoices.findBySessionId(event.sessionId()).orElseThrow(() -> ex);
        }
    }

    public List<Invoice> list(UUID userId) {
        return invoices.findByUserIdOrderByCreatedAtDesc(userId);
    }

    public Invoice get(UUID userId, UUID id) {
        return invoices.findByIdAndUserId(id, userId).orElseThrow(InvoiceService::notFound);
    }

    public Invoice getBySession(UUID userId, UUID sessionId) {
        return invoices.findBySessionIdAndUserId(sessionId, userId).orElseThrow(InvoiceService::notFound);
    }

    private static ApiException notFound() {
        return ApiException.notFound("INVOICE_NOT_FOUND", "Fatura bulunamadı.");
    }

    private static void validate(ChargingSessionCompletedEvent event) {
        if (event.sessionId() == null || event.reservationId() == null || event.userId() == null
                || event.currency() == null || event.energyKwh() == null || event.pricePerKwh() == null
                || event.energyKwh().signum() < 0 || event.pricePerKwh().signum() < 0) {
            throw new IllegalArgumentException("Incomplete ChargingSessionCompleted event: " + event.sessionId());
        }
    }
}
