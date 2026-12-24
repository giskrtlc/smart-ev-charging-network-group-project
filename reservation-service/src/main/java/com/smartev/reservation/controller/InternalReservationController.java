package com.smartev.reservation.controller;

import com.smartev.common.security.CurrentUser;
import com.smartev.reservation.dto.ReservationDtos.ReservationResponse;
import com.smartev.reservation.service.ReservationService;
import io.swagger.v3.oas.annotations.Hidden;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/**
 * Used by charging-service with the end user's token. The API gateway does not route /internal,
 * so it is only reachable inside the service network.
 */
@Hidden
@RestController
@RequestMapping("/internal/reservations")
public class InternalReservationController {

    private final ReservationService service;

    public InternalReservationController(ReservationService service) {
        this.service = service;
    }

    @GetMapping("/{id}")
    ReservationResponse get(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        return service.get(CurrentUser.id(jwt), id);
    }

    @PostMapping("/{id}/charging-claim")
    ReservationResponse claim(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        return service.claimForCharging(CurrentUser.id(jwt), id);
    }
}
