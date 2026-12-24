package com.smartev.station;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartev.common.events.ChargingSessionCompletedEvent;
import com.smartev.common.events.ChargingSessionStartedEvent;
import com.smartev.common.events.EventTopology;
import com.smartev.station.domain.PointStatus;
import com.smartev.station.messaging.SessionEventListener;
import com.smartev.station.repository.StationRepository;
import com.smartev.station.service.StationService;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class StationApiTest {

    private static final String NEW_STATION = """
            {"name":"Test İstasyonu","address":"Adres 1","city":"Bursa","latitude":40.19,"longitude":29.06,
             "points":[{"code":"Z1","connectorType":"CCS","powerKw":50,"pricePerKwh":9.5}]}""";

    @Autowired
    MockMvc mvc;
    @Autowired
    StationRepository repository;
    @Autowired
    StationService stationService;
    @Autowired
    SessionEventListener listener;
    @Autowired
    ObjectMapper objectMapper;

    @Test
    void seededStationsArePubliclyListed() throws Exception {
        assertThat(repository.count()).isGreaterThanOrEqualTo(5);
        mvc.perform(get("/api/stations"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].points[0].pricePerKwh").exists());
    }

    @Test
    void filtersByCityAndConnectorType() throws Exception {
        mvc.perform(get("/api/stations").param("city", "İzmir").param("connectorType", "CHADEMO"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].city").value("İzmir"));
    }

    @Test
    void invalidConnectorTypeReturns400() throws Exception {
        mvc.perform(get("/api/stations").param("connectorType", "USB"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void unknownStationReturns404Problem() throws Exception {
        mvc.perform(get("/api/stations/999999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("STATION_NOT_FOUND"));
    }

    @Test
    void creatingAStationRequiresTheAdminRole() throws Exception {
        mvc.perform(post("/api/stations").contentType(MediaType.APPLICATION_JSON).content(NEW_STATION))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/api/stations").contentType(MediaType.APPLICATION_JSON).content(NEW_STATION)
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_USER"))))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/stations").contentType(MediaType.APPLICATION_JSON).content(NEW_STATION)
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.points[0].status").value("AVAILABLE"));
    }

    @Test
    void sessionEventsToggleLiveAvailability() throws Exception {
        Long pointId = stationService.search(new com.smartev.station.service.StationFilter(
                "Ankara", null, true, null, null, null, null)).get(0).points().get(0).id();
        UUID session = UUID.randomUUID();

        listener.onSessionEvent(message(EventTopology.SESSION_STARTED, new ChargingSessionStartedEvent(
                session, UUID.randomUUID(), UUID.randomUUID(), pointId, Instant.now())));
        assertThat(stationService.getPoint(pointId).status()).isEqualTo(PointStatus.OCCUPIED);

        listener.onSessionEvent(message(EventTopology.SESSION_COMPLETED, new ChargingSessionCompletedEvent(
                session, UUID.randomUUID(), UUID.randomUUID(), pointId, "x", Instant.now(), Instant.now(),
                1, BigDecimal.ONE, BigDecimal.ONE, "TRY")));
        assertThat(stationService.getPoint(pointId).status()).isEqualTo(PointStatus.AVAILABLE);
    }

    private Message message(String type, Object event) throws Exception {
        MessageProperties properties = new MessageProperties();
        properties.setType(type);
        return new Message(objectMapper.writeValueAsBytes(event), properties);
    }
}
