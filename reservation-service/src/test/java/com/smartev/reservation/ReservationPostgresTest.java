package com.smartev.reservation;

import com.smartev.reservation.domain.Reservation;
import com.smartev.reservation.domain.ReservationStatus;
import com.smartev.reservation.repository.ReservationRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.dao.DataAccessException;
import org.springframework.test.context.ActiveProfiles;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Runs the real migrations on PostgreSQL to prove the database itself refuses double bookings. */
@SpringBootTest
@ActiveProfiles("test")
@Testcontainers(disabledWithoutDocker = true)
class ReservationPostgresTest {

    @Container
    @ServiceConnection
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:17-alpine");

    @Autowired
    ReservationRepository repository;

    private final Instant start = Instant.now().plus(1, ChronoUnit.HOURS).truncatedTo(ChronoUnit.SECONDS);

    private Reservation reservation(Instant from, ReservationStatus status) {
        return new Reservation(UUID.randomUUID(), 1L, 1L, "S", "A1", "CCS", BigDecimal.TEN, BigDecimal.TEN,
                "TRY", from, from.plus(1, ChronoUnit.HOURS), status, Instant.now());
    }

    @Test
    void exclusionConstraintRejectsOverlapsButAllowsAdjacentAndCancelledSlots() {
        repository.saveAndFlush(reservation(start, ReservationStatus.CONFIRMED));
        repository.saveAndFlush(reservation(start.plus(1, ChronoUnit.HOURS), ReservationStatus.CONFIRMED));
        repository.saveAndFlush(reservation(start, ReservationStatus.CANCELLED));

        assertThatThrownBy(() -> repository.saveAndFlush(
                reservation(start.plus(30, ChronoUnit.MINUTES), ReservationStatus.PENDING)))
                .isInstanceOf(DataAccessException.class)
                .hasStackTraceContaining("ex_reservation_overlap");
        assertThat(repository.count()).isEqualTo(3);
    }
}
