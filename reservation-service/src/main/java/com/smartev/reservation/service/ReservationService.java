package com.smartev.reservation.service;

import com.smartev.common.error.ApiException;
import com.smartev.reservation.client.ChargingPointInfo;
import com.smartev.reservation.client.StationClient;
import com.smartev.reservation.domain.Reservation;
import com.smartev.reservation.domain.ReservationStatus;
import com.smartev.reservation.dto.ReservationDtos.BusySlot;
import com.smartev.reservation.dto.ReservationDtos.CreateReservationRequest;
import com.smartev.reservation.dto.ReservationDtos.ReservationResponse;
import com.smartev.reservation.repository.ReservationRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;

@Service
public class ReservationService {

    static final Set<ReservationStatus> BLOCKING = Set.of(ReservationStatus.PENDING, ReservationStatus.CONFIRMED);
    static final Duration MIN_DURATION = Duration.ofMinutes(15);
    static final Duration MAX_DURATION = Duration.ofHours(4);
    static final Duration MAX_ADVANCE = Duration.ofDays(30);
    static final Duration PAST_TOLERANCE = Duration.ofMinutes(5);

    public record CreateResult(ReservationResponse reservation, boolean created) {
    }

    private final ReservationRepository reservations;
    private final StationClient stationClient;
    private final TransactionTemplate transaction;
    private final Clock clock;
    private final Duration earlyStart;

    public ReservationService(ReservationRepository reservations, StationClient stationClient,
                              TransactionTemplate transaction, Clock clock,
                              @Value("${app.reservation.early-start:PT15M}") Duration earlyStart) {
        this.reservations = reservations;
        this.stationClient = stationClient;
        this.transaction = transaction;
        this.clock = clock;
        this.earlyStart = earlyStart;
    }

    /** The remote availability check deliberately happens outside the database transaction. */
    public CreateResult create(UUID userId, CreateReservationRequest request) {
        Instant start = request.startTime().truncatedTo(ChronoUnit.SECONDS);
        Instant end = request.endTime().truncatedTo(ChronoUnit.SECONDS);
        validateWindow(start, end);

        // Re-sending an identical request returns the reservation that already exists.
        Optional<Reservation> duplicate = findDuplicate(userId, request.chargingPointId(), start, end);
        if (duplicate.isPresent()) {
            return new CreateResult(ReservationResponse.from(duplicate.get()), false);
        }

        ChargingPointInfo point = stationClient.getPoint(request.chargingPointId());
        ensureBookable(point, start);
        ReservationStatus status = Boolean.FALSE.equals(request.autoConfirm())
                ? ReservationStatus.PENDING : ReservationStatus.CONFIRMED;
        try {
            Reservation saved = transaction.execute(tx -> {
                if (!reservations.findOverlapping(point.id(), start, end, BLOCKING).isEmpty()) {
                    throw slotTaken();
                }
                return reservations.saveAndFlush(new Reservation(userId, point.id(), point.stationId(),
                        point.stationName(), point.code(), point.connectorType(), point.powerKw(),
                        point.pricePerKwh(), point.currency(), start, end, status, clock.instant()));
            });
            return new CreateResult(ReservationResponse.from(saved), true);
        } catch (DataIntegrityViolationException ex) {
            // Lost the race against a concurrent booking (database exclusion constraint).
            return findDuplicate(userId, request.chargingPointId(), start, end)
                    .map(r -> new CreateResult(ReservationResponse.from(r), false))
                    .orElseThrow(ReservationService::slotTaken);
        }
    }

    public List<ReservationResponse> list(UUID userId) {
        return reservations.findByUserIdOrderByStartTimeDesc(userId).stream()
                .map(ReservationResponse::from)
                .toList();
    }

    public ReservationResponse get(UUID userId, UUID id) {
        return ReservationResponse.from(find(userId, id));
    }

    public ReservationResponse confirm(UUID userId, UUID id) {
        return change(userId, id, Reservation::confirm);
    }

    public ReservationResponse cancel(UUID userId, UUID id) {
        return change(userId, id, Reservation::cancel);
    }

    public ReservationResponse claimForCharging(UUID userId, UUID id) {
        return change(userId, id, r -> r.claimForCharging(clock.instant(), earlyStart));
    }

    public void complete(UUID id) {
        transaction.executeWithoutResult(tx -> reservations.findById(id).ifPresent(Reservation::complete));
    }

    public List<BusySlot> busySlots(Long pointId, Instant from, Instant to) {
        Instant start = from == null ? clock.instant() : from;
        Instant end = to == null ? start.plus(Duration.ofDays(2)) : to;
        if (!end.isAfter(start)) {
            throw ApiException.badRequest("INVALID_TIME_WINDOW", "'to' değeri 'from' değerinden sonra olmalı.");
        }
        return reservations.findOverlapping(pointId, start, end, BLOCKING).stream()
                .map(r -> new BusySlot(r.getStartTime(), r.getEndTime()))
                .toList();
    }

    private ReservationResponse change(UUID userId, UUID id, Consumer<Reservation> action) {
        return transaction.execute(tx -> {
            Reservation reservation = find(userId, id);
            action.accept(reservation);
            return ReservationResponse.from(reservation);
        });
    }

    /** Other users' reservations are reported as not found so their existence is not leaked. */
    private Reservation find(UUID userId, UUID id) {
        return reservations.findByIdAndUserId(id, userId)
                .orElseThrow(() -> ApiException.notFound("RESERVATION_NOT_FOUND", "Rezervasyon bulunamadı."));
    }

    private Optional<Reservation> findDuplicate(UUID userId, Long pointId, Instant start, Instant end) {
        return reservations.findFirstByUserIdAndChargingPointIdAndStartTimeAndEndTimeAndStatusIn(
                userId, pointId, start, end, BLOCKING);
    }

    private void validateWindow(Instant start, Instant end) {
        Instant now = clock.instant();
        Duration duration = Duration.between(start, end);
        if (duration.compareTo(MIN_DURATION) < 0 || duration.compareTo(MAX_DURATION) > 0) {
            throw ApiException.badRequest("INVALID_TIME_WINDOW", "Rezervasyon süresi 15 dakika ile 4 saat arasında olmalı.");
        }
        if (start.isBefore(now.minus(PAST_TOLERANCE))) {
            throw ApiException.badRequest("INVALID_TIME_WINDOW", "Geçmiş bir zaman için rezervasyon yapılamaz.");
        }
        if (start.isAfter(now.plus(MAX_ADVANCE))) {
            throw ApiException.badRequest("INVALID_TIME_WINDOW", "En fazla 30 gün sonrası için rezervasyon yapılabilir.");
        }
    }

    private void ensureBookable(ChargingPointInfo point, Instant start) {
        if ("OUT_OF_SERVICE".equals(point.status())) {
            throw ApiException.conflict("POINT_OUT_OF_SERVICE", "Şarj noktası servis dışı.");
        }
        if ("OCCUPIED".equals(point.status()) && start.isBefore(clock.instant().plus(earlyStart))) {
            throw ApiException.conflict("POINT_OCCUPIED", "Şarj noktası şu anda dolu.");
        }
    }

    private static ApiException slotTaken() {
        return ApiException.conflict("SLOT_TAKEN", "Bu şarj noktası seçilen zaman aralığında dolu.");
    }
}
