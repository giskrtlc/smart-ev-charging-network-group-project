package com.smartev.reservation.service;

import com.smartev.common.error.ApiException;
import com.smartev.reservation.client.ChargingPointInfo;
import com.smartev.reservation.client.StationClient;
import com.smartev.reservation.domain.Reservation;
import com.smartev.reservation.domain.ReservationStatus;
import com.smartev.reservation.dto.ReservationDtos.CreateReservationRequest;
import com.smartev.reservation.repository.ReservationRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.transaction.support.TransactionCallback;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ReservationServiceTest {

    private static final Instant NOW = Instant.parse("2026-01-01T10:00:00Z");

    @Mock
    ReservationRepository repository;
    @Mock
    StationClient stationClient;
    @Mock
    TransactionTemplate transaction;

    private ReservationService service;

    @BeforeEach
    void setUp() {
        service = new ReservationService(repository, stationClient, transaction,
                Clock.fixed(NOW, ZoneOffset.UTC), Duration.ofMinutes(15));
        when(transaction.execute(any())).thenAnswer(
                i -> i.<TransactionCallback<Object>>getArgument(0).doInTransaction(null));
    }

    private static CreateReservationRequest request(Instant start, Duration length) {
        return new CreateReservationRequest(1L, start, start.plus(length), null);
    }

    private static ChargingPointInfo point(String status) {
        return new ChargingPointInfo(1L, "A1", "CCS", BigDecimal.valueOf(50), BigDecimal.TEN, "TRY", status, 7L, "S");
    }

    private void assertCode(Runnable call, String code) {
        assertThatThrownBy(call::run)
                .isInstanceOfSatisfying(ApiException.class, ex -> assertThat(ex.getCode()).isEqualTo(code));
    }

    @Test
    void createsAConfirmedReservationWithAPriceSnapshot() {
        when(stationClient.getPoint(1L)).thenReturn(point("AVAILABLE"));
        when(repository.saveAndFlush(any())).thenAnswer(i -> i.getArgument(0));

        var result = service.create(UUID.randomUUID(), request(NOW.plusSeconds(60), Duration.ofHours(1)));

        assertThat(result.created()).isTrue();
        assertThat(result.reservation().status()).isEqualTo(ReservationStatus.CONFIRMED);
        assertThat(result.reservation().pricePerKwh()).isEqualByComparingTo("10");
    }

    @Test
    void rejectsOverlappingBooking() {
        when(stationClient.getPoint(1L)).thenReturn(point("AVAILABLE"));
        when(repository.findOverlapping(any(), any(), any(), any()))
                .thenReturn(List.of(org.mockito.Mockito.mock(Reservation.class)));

        assertCode(() -> service.create(UUID.randomUUID(), request(NOW.plusSeconds(60), Duration.ofHours(1))),
                "SLOT_TAKEN");
        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    void rejectsOutOfServiceAndCurrentlyOccupiedPoints() {
        when(stationClient.getPoint(1L)).thenReturn(point("OUT_OF_SERVICE"), point("OCCUPIED"));

        assertCode(() -> service.create(UUID.randomUUID(), request(NOW.plusSeconds(60), Duration.ofHours(1))),
                "POINT_OUT_OF_SERVICE");
        assertCode(() -> service.create(UUID.randomUUID(), request(NOW.plusSeconds(60), Duration.ofHours(1))),
                "POINT_OCCUPIED");
    }

    @Test
    void doesNotBookWhenStationServiceIsDown() {
        when(stationClient.getPoint(1L))
                .thenThrow(ApiException.serviceUnavailable("SERVICE_UNAVAILABLE", "down"));

        assertCode(() -> service.create(UUID.randomUUID(), request(NOW.plusSeconds(60), Duration.ofHours(1))),
                "SERVICE_UNAVAILABLE");
        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    void validatesTheTimeWindow() {
        assertCode(() -> service.create(UUID.randomUUID(), request(NOW.minus(Duration.ofHours(1)), Duration.ofHours(1))),
                "INVALID_TIME_WINDOW");
        assertCode(() -> service.create(UUID.randomUUID(), request(NOW.plusSeconds(60), Duration.ofMinutes(5))),
                "INVALID_TIME_WINDOW");
        assertCode(() -> service.create(UUID.randomUUID(), request(NOW.plusSeconds(60), Duration.ofHours(9))),
                "INVALID_TIME_WINDOW");
    }

    @Test
    void chargingCanOnlyBeClaimedInsideTheWindowAndBlocksCancellation() {
        Reservation reservation = new Reservation(UUID.randomUUID(), 1L, 7L, "S", "A1", "CCS",
                BigDecimal.TEN, BigDecimal.TEN, "TRY", NOW.plus(Duration.ofHours(1)),
                NOW.plus(Duration.ofHours(2)), ReservationStatus.CONFIRMED, NOW);

        assertCode(() -> reservation.claimForCharging(NOW, Duration.ofMinutes(15)), "OUTSIDE_RESERVATION_WINDOW");

        reservation.claimForCharging(NOW.plus(Duration.ofMinutes(50)), Duration.ofMinutes(15));
        assertCode(reservation::cancel, "CHARGING_IN_PROGRESS");

        reservation.complete();
        assertThat(reservation.getStatus()).isEqualTo(ReservationStatus.COMPLETED);
    }
}
