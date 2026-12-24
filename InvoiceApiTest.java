package com.smartev.billing;

import com.smartev.billing.domain.Invoice;
import com.smartev.billing.repository.InvoiceRepository;
import com.smartev.billing.service.InvoiceService;
import com.smartev.common.events.ChargingSessionCompletedEvent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class InvoiceApiTest {

    @Autowired
    MockMvc mvc;
    @Autowired
    InvoiceService service;
    @Autowired
    InvoiceRepository repository;

    private final UUID userId = UUID.randomUUID();
    private final UUID sessionId = UUID.randomUUID();

    private static RequestPostProcessor user(UUID id) {
        return jwt().jwt(j -> j.subject(id.toString()));
    }

    @BeforeEach
    void clean() {
        repository.deleteAll();
    }

    private Invoice invoice() {
        return service.createFrom(new ChargingSessionCompletedEvent(sessionId, UUID.randomUUID(), userId, 1L,
                "Test", Instant.now(), Instant.now(), 600, new BigDecimal("10.000"), new BigDecimal("8.50"), "TRY"));
    }

    @Test
    void listsOwnInvoicesAndStoresOnlyOnePerSession() throws Exception {
        Invoice first = invoice();
        assertThat(invoice().getId()).isEqualTo(first.getId());
        assertThat(repository.count()).isEqualTo(1);

        mvc.perform(get("/api/invoices").with(user(userId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].amount").value(85.0))
                .andExpect(jsonPath("$[0].status").value("PAID"));
        mvc.perform(get("/api/invoices/session/{id}", sessionId).with(user(userId))).andExpect(status().isOk());
    }

    @Test
    void hidesOtherUsersInvoicesAndRequiresAuthentication() throws Exception {
        Invoice invoice = invoice();

        mvc.perform(get("/api/invoices/{id}", invoice.getId()).with(user(UUID.randomUUID())))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/invoices/{id}", invoice.getId())).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/invoices/{id}", "abc").with(user(userId))).andExpect(status().isBadRequest());
    }
}
