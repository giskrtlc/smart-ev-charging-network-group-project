package com.smartev.reservation;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartev.common.error.ApiException;
import com.smartev.reservation.client.ChargingPointInfo;
import com.smartev.reservation.client.StationClient;
import com.smartev.reservation.repository.ReservationRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

import static org.hamcrest.Matchers.hasSize;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ReservationApiTest {

    @Autowired
    MockMvc mvc;
    @Autowired
    ReservationRepository repository;
    @Autowired
    ObjectMapper objectMapper;
    @MockitoBean
    StationClient stationClient;

    private final RequestPostProcessor alice = user(UUID.randomUUID());
    private final RequestPostProcessor bob = user(UUID.randomUUID());

    private static RequestPostProcessor user(UUID id) {
        return jwt().jwt(j -> j.subject(id.toString()));
    }

    @BeforeEach
    void setUp() {
        repository.deleteAll();
        when(stationClient.getPoint(1L)).thenReturn(new ChargingPointInfo(1L, "A1", "CCS",
                BigDecimal.valueOf(50), new BigDecimal("9.50"), "TRY", "AVAILABLE", 1L, "Test"));
    }

    private static String body(long pointId, int startInMinutes) {
        Instant start = Instant.now().plus(startInMinutes, ChronoUnit.MINUTES).truncatedTo(ChronoUnit.SECONDS);
        return """
                {"chargingPointId":%d,"startTime":"%s","endTime":"%s"}"""
                .formatted(pointId, start, start.plus(1, ChronoUnit.HOURS));
    }

    private ResultActions create(RequestPostProcessor who, String body) throws Exception {
        return mvc.perform(post("/api/reservations").with(who)
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private String createdId(RequestPostProcessor who, String body) throws Exception {
        String json = create(who, body).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(json).get("id").asText();
    }

    @Test
    void createListAndCancel() throws Exception {
        String id = createdId(alice, body(1, 1));

        mvc.perform(get("/api/reservations").with(alice))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].status").value("CONFIRMED"));
        mvc.perform(post("/api/reservations/{id}/cancel", id).with(alice))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));
        // A cancelled booking frees the slot.
        create(bob, body(1, 1)).andExpect(status().isCreated());
    }

    @Test
    void identicalRequestIsIdempotentAndOverlapIsAConflict() throws Exception {
        String request = body(1, 10);
        createdId(alice, request);

        create(alice, request).andExpect(status().isOk());
        create(bob, body(1, 30))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("SLOT_TAKEN"));
        mvc.perform(get("/api/reservations/points/1/busy").with(bob))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].userId").doesNotExist());
    }

    @Test
    void invalidInputReturns400() throws Exception {
        create(alice, "{}").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.chargingPointId").exists());
        create(alice, "{not-json").andExpect(status().isBadRequest());
        create(alice, body(1, -120)).andExpect(status().isBadRequest());
    }

    @Test
    void unauthenticatedRequestsReturn401() throws Exception {
        mvc.perform(get("/api/reservations")).andExpect(status().isUnauthorized());
        mvc.perform(post("/internal/reservations/{id}/charging-claim", UUID.randomUUID()))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void anotherUsersReservationLooksMissing() throws Exception {
        String id = createdId(alice, body(1, 1));

        mvc.perform(get("/api/reservations/{id}", id).with(bob)).andExpect(status().isNotFound());
        mvc.perform(post("/api/reservations/{id}/cancel", id).with(bob)).andExpect(status().isNotFound());
    }

    @Test
    void claimingForChargingPreventsCancellation() throws Exception {
        String id = createdId(alice, body(1, 1));

        mvc.perform(post("/internal/reservations/{id}/charging-claim", id).with(alice)).andExpect(status().isOk());
        mvc.perform(post("/internal/reservations/{id}/charging-claim", id).with(alice)).andExpect(status().isOk());
        mvc.perform(post("/api/reservations/{id}/cancel", id).with(alice))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CHARGING_IN_PROGRESS"));
    }

    @Test
    void stationServiceOutageReturns503() throws Exception {
        when(stationClient.getPoint(2L))
                .thenThrow(ApiException.serviceUnavailable("SERVICE_UNAVAILABLE", "station-service down"));

        create(alice, body(2, 1))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.code").value("SERVICE_UNAVAILABLE"));
    }
}
