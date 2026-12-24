package com.smartev.charging.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartev.charging.client.ReservationClient;
import com.smartev.charging.client.ReservationInfo;
import com.smartev.charging.domain.ChargingSession;
import com.smartev.charging.domain.OutboxEvent;
import com.smartev.charging.domain.SessionStatus;
import com.smartev.charging.dto.SessionDtos.SessionResponse;
import com.smartev.charging.repository.ChargingSessionRepository;
import com.smartev.charging.repository.OutboxEventRepository;
import com.smartev.common.error.ApiException;
import com.smartev.common.events.ChargingSessionCompletedEvent;
import com.smartev.common.events.ChargingSessionStartedEvent;
import com.smartev.common.events.EventTopology;
import org.springframework.dao.ConcurrencyFailureException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
public class ChargingService {

    public record StartResult(SessionResponse session, boolean created) {
    }

    private final ChargingSessionRepository sessions;
    private final OutboxEventRepository outbox;
    private final ReservationClient reservationClient;
    private final EnergyCalculator energyCalculator;
    private final TransactionTemplate transaction;
    private final ObjectMapper objectMapper;
    private final Clock clock;

    public ChargingService(ChargingSessionRepository sessions, OutboxEventRepository outbox,
                           ReservationClient reservationClient, EnergyCalculator energyCalculator,
                           TransactionTemplate transaction, ObjectMapper objectMapper, Clock clock) {
        this.sessions = sessions;
        this.outbox = outbox;
        this.reservationClient = reservationClient;
        this.energyCalculator = energyCalculator;
        this.transaction = transaction;
        this.objectMapper = objectMapper;
        this.clock = clock;
    }

    public StartResult start(UUID userId, String token, UUID reservationId) {
        Optional<StartResult> existing = existingSession(userId, reservationId);
        if (existing.isPresent()) {
            return existing.get();
        }
        ReservationInfo reservation = reservationClient.get(reservationId, token);
        if (sessions.existsByChargingPointIdAndStatus(reservation.chargingPointId(), SessionStatus.ACTIVE)) {
            throw pointBusy();
        }
        reservationClient.claimForCharging(reservationId, token);
        try {
            ChargingSession created = transaction.execute(tx -> {
                ChargingSession session = sessions.saveAndFlush(new ChargingSession(reservationId, userId,
                        reservation.chargingPointId(), reservation.stationName(), reservation.pointCode(),
                        reservation.powerKw(), reservation.pricePerKwh(), reservation.currency(), now()));
                enqueue(EventTopology.SESSION_STARTED, new ChargingSessionStartedEvent(session.getId(),
                        reservationId, userId, session.getChargingPointId(), session.getStartedAt()));
                return session;
            });
            return new StartResult(SessionResponse.from(created), true);
        } catch (DataIntegrityViolationException ex) {
            // A concurrent request created the session first, or the point just became busy.
            return existingSession(userId, reservationId).orElseThrow(ChargingService::pointBusy);
        }
    }

    /** Idempotent: stopping a finished session returns it unchanged and publishes nothing. */
    public SessionResponse stop(UUID userId, UUID sessionId) {
        try {
            return transaction.execute(tx -> {
                ChargingSession session = find(userId, sessionId);
                if (session.getStatus() == SessionStatus.COMPLETED) {
                    return SessionResponse.from(session);
                }
                Instant stoppedAt = now();
                Duration elapsed = Duration.between(session.getStartedAt(), stoppedAt);
                BigDecimal energy = energyCalculator.energyKwh(session.getPowerKw(), elapsed);
                session.complete(stoppedAt, energyCalculator.simulatedDuration(elapsed).toSeconds(), energy);
                enqueue(EventTopology.SESSION_COMPLETED, new ChargingSessionCompletedEvent(session.getId(),
                        session.getReservationId(), session.getUserId(), session.getChargingPointId(),
                        session.getStationName(), session.getStartedAt(), stoppedAt,
                        session.getDurationSeconds(), energy, session.getPricePerKwh(), session.getCurrency()));
                return SessionResponse.from(session);
            });
        } catch (ConcurrencyFailureException ex) {
            ChargingSession session = find(userId, sessionId);
            if (session.getStatus() == SessionStatus.COMPLETED) {
                return SessionResponse.from(session);
            }
            throw ex;
        }
    }

    public List<SessionResponse> list(UUID userId) {
        return sessions.findByUserIdOrderByStartedAtDesc(userId).stream().map(SessionResponse::from).toList();
    }

    public SessionResponse get(UUID userId, UUID sessionId) {
        return SessionResponse.from(find(userId, sessionId));
    }

    private Optional<StartResult> existingSession(UUID userId, UUID reservationId) {
        return sessions.findByReservationId(reservationId).map(session -> {
            if (!session.getUserId().equals(userId)) {
                throw ApiException.notFound("RESERVATION_NOT_FOUND", "Rezervasyon bulunamadı.");
            }
            if (session.getStatus() == SessionStatus.COMPLETED) {
                throw ApiException.conflict("SESSION_ALREADY_COMPLETED",
                        "Bu rezervasyon için şarj oturumu zaten tamamlandı.");
            }
            return new StartResult(SessionResponse.from(session), false);
        });
    }

    private ChargingSession find(UUID userId, UUID sessionId) {
        return sessions.findByIdAndUserId(sessionId, userId)
                .orElseThrow(() -> ApiException.notFound("SESSION_NOT_FOUND", "Şarj oturumu bulunamadı."));
    }

    private void enqueue(String routingKey, Object event) {
        try {
            outbox.save(new OutboxEvent(routingKey, objectMapper.writeValueAsString(event)));
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Event cannot be serialised", ex);
        }
    }

    private Instant now() {
        return clock.instant().truncatedTo(ChronoUnit.MILLIS);
    }

    private static ApiException pointBusy() {
        return ApiException.conflict("POINT_BUSY", "Bu şarj noktasında devam eden bir oturum var.");
    }
}
