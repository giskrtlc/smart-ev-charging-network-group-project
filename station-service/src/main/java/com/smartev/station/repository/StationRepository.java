package com.smartev.station.repository;

import com.smartev.station.domain.Station;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface StationRepository extends JpaRepository<Station, Long> {

    @EntityGraph(attributePaths = "points")
    List<Station> findAllByOrderByCityAscNameAsc();

    @EntityGraph(attributePaths = "points")
    Optional<Station> findWithPointsById(Long id);

    boolean existsByName(String name);
}
