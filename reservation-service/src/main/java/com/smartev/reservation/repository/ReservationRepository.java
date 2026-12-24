package com.smartev.reservation.repository;

import com.smartev.reservation.domain.Reservation;
import com.smartev.reservation.domain.ReservationStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ReservationRepository extends JpaRepository<Reservation, UUID> {

    /** Half open intervals: a booking ending at 11:00 does not collide with one starting at 11:00. */
    @Query("""
            select r from Reservation r
            where r.chargingPointId = :pointId and r.status in :statuses
              and r.startTime < :end and r.endTime > :start
            order by r.startTime
            """)
    List<Reservation> findOverlapping(@Param("pointId") Long pointId,
                                      @Param("start") Instant start,
                                      @Param("end") Instant end,
                                      @Param("statuses") Collection<ReservationStatus> statuses);

    Optional<Reservation> findFirstByUserIdAndChargingPointIdAndStartTimeAndEndTimeAndStatusIn(
            UUID userId, Long chargingPointId, Instant startTime, Instant endTime,
            Collection<ReservationStatus> statuses);

    List<Reservation> findByUserIdOrderByStartTimeDesc(UUID userId);

    Optional<Reservation> findByIdAndUserId(UUID id, UUID userId);
}
