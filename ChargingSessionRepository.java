package com.smartev.charging.repository;

import com.smartev.charging.domain.ChargingSession;
import com.smartev.charging.domain.SessionStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ChargingSessionRepository extends JpaRepository<ChargingSession, UUID> {

    Optional<ChargingSession> findByReservationId(UUID reservationId);

    Optional<ChargingSession> findByIdAndUserId(UUID id, UUID userId);

    List<ChargingSession> findByUserIdOrderByStartedAtDesc(UUID userId);

    boolean existsByChargingPointIdAndStatus(Long chargingPointId, SessionStatus status);
}
