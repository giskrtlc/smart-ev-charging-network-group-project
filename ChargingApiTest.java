package com.smartev.charging;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartev.charging.client.ReservationClient;
import com.smartev.charging.client.ReservationInfo;
import com.smartev.charging.domain.OutboxEvent;
import com.smartev.charging.repository.ChargingSessionRepository;
import com.smartev.charging.repository.OutboxEventRepository;
import com.smartev.common.error.ApiException;
import com.smartev.common.events.EventTopology;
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
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ChargingApiTest {

    @Autowired
    MockMvc mvc;
    @Autowired
    ObjectMapper objectMapper;
    @Autowired
    ChargingSessionRepository sessions;
    @Autowired
    OutboxEventRepository outbox;
    @MockitoBean
    ReservationClient reservationClient;

    private final RequestPostProcessor alice = user(UUID.randomUUID());

    private static RequestPostProcessor user(UUID id) {
        return jwt().jwt(j -> j.subject(id.toString()));
    }

    @BeforeEach
    void clean() {
        sessions.deleteAll();
        outbox.deleteAll();
    }

    private UUID reservation(long pointId) {
        UUID id = UUID.randomUUID();
        ReservationInfo info = new ReservationInfo(id, pointId, "Test", "A1", BigDecimal.valueOf(50),
                BigDecimal.TEN, "TRY", "CONFIRMED");
        when(reservationClient.get(eq(id), any())).thenReturn(info);
        when(reservationClient.claimForCharging(eq(id), any())).thenReturn(info);
        return id;
    }

    private ResultActions start(RequestPostProcessor who, UUID reservationId) throws Exception {
        return mvc.perform(post("/api/sessions").with(who).contentType(MediaType.APPLICATION_JSON)
                .content("{\"reservationId\":\"" + reservationId + "\"}"));
    }

    @Test
    void startAndStopRecordTheSessionAndQueueExactlyOneCompletedEvent() throws Exception {
        UUID reservationId = reservation(1);
        String json = start(alice, reservationId)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andReturn().getResponse().getContentAsString();
        String id = objectMapper.readTree(json).get("id").asText();
        start(alice, reservationId).andExpect(status().isOk()).andExpect(jsonPath("$.id").value(id));

        for (int i = 0; i < 2; i++) {
            mvc.perform(post("/api/sessions/{id}/stop", id).with(alice))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status").value("COMPLETED"))
                    .andExpect(jsonPath("$.energyKwh").isNumber())
                    .andExpect(jsonPath("$.stoppedAt").exists());
        }

        assertThat(outbox.findAll()).extracting(OutboxEvent::getRoutingKey)
                .containsExactly(EventTopology.SESSION_STARTED, EventTopology.SESSION_COMPLETED);
        start(alice, reservationId).andExpect(status().isConflict());
        mvc.perform(get("/api/sessions").with(alice)).andExpect(jsonPath("$[0].id").value(id));
    }

    @Test
    void onlyOneActiveSessionPerChargingPoint() throws Exception {
        start(alice, reservation(5)).andExpect(status().isCreated());
        start(alice, reservation(5))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("POINT_BUSY"));
    }

    @Test
    void reservationErrorsArePassedThrough() throws Exception {
        UUID unknown = UUID.randomUUID();
        when(reservationClient.get(eq(unknown), any()))
                .thenThrow(ApiException.notFound("RESERVATION_NOT_FOUND", "yok"));
        start(alice, unknown).andExpect(status().isNotFound());

        UUID down = UUID.randomUUID();
        when(reservationClient.get(eq(down), any()))
                .thenThrow(ApiException.serviceUnavailable("SERVICE_UNAVAILABLE", "down"));
        start(alice, down).andExpect(status().isServiceUnavailable());
        assertThat(sessions.count()).isZero();
    }

    @Test
    void rejectsInvalidAndUnauthenticatedRequests() throws Exception {
        mvc.perform(post("/api/sessions").with(alice).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/sessions/{id}/stop", "not-a-uuid").with(alice)).andExpect(status().isBadRequest());
        mvc.perform(get("/api/sessions")).andExpect(status().isUnauthorized());
    }

    @Test
    void anotherUserCannotStopTheSession() throws Exception {
        String json = start(alice, reservation(9)).andReturn().getResponse().getContentAsString();
        String id = objectMapper.readTree(json).get("id").asText();

        mvc.perform(post("/api/sessions/{id}/stop", id).with(user(UUID.randomUUID())))
                .andExpect(status().isNotFound());
    }
}
