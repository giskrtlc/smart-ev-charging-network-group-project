package com.smartev.billing.service;

import com.smartev.billing.domain.Invoice;
import com.smartev.billing.repository.InvoiceRepository;
import com.smartev.common.events.ChargingSessionCompletedEvent;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class InvoiceServiceTest {

    @Mock
    InvoiceRepository repository;
    @InjectMocks
    InvoiceService service;

    private static ChargingSessionCompletedEvent event(String energy, String price) {
        return new ChargingSessionCompletedEvent(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), 1L,
                "S", Instant.now(), Instant.now(), 60,
                energy == null ? null : new BigDecimal(energy), new BigDecimal(price), "TRY");
    }

    @Test
    void amountIsEnergyTimesPriceRoundedHalfUp() {
        when(repository.saveAndFlush(any())).thenAnswer(i -> i.getArgument(0));

        Invoice invoice = service.createFrom(event("12.345", "9.90"));

        assertThat(invoice.getAmount()).isEqualByComparingTo("122.22");
        assertThat(invoice.getCurrency()).isEqualTo("TRY");
        assertThat(invoice.getPaymentReference()).startsWith("SIM-");
    }

    @Test
    void duplicateEventDoesNotCreateASecondInvoice() {
        var event = event("1", "1");
        Invoice existing = mock(Invoice.class);
        when(repository.findBySessionId(event.sessionId())).thenReturn(Optional.of(existing));

        assertThat(service.createFrom(event)).isSameAs(existing);
        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    void concurrentDuplicateIsResolvedByTheUniqueConstraint() {
        var event = event("1", "1");
        Invoice winner = mock(Invoice.class);
        when(repository.findBySessionId(event.sessionId())).thenReturn(Optional.empty(), Optional.of(winner));
        when(repository.saveAndFlush(any())).thenThrow(new DataIntegrityViolationException("uk_invoice_session"));

        assertThat(service.createFrom(event)).isSameAs(winner);
    }

    @Test
    void incompleteEventIsRejected() {
        assertThatThrownBy(() -> service.createFrom(event(null, "1")))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
