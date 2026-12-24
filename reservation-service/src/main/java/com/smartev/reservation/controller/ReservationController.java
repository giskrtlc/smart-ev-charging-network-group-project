package com.smartev.reservation.controller;

import com.smartev.common.security.CurrentUser;
import com.smartev.reservation.dto.ReservationDtos.BusySlot;
import com.smartev.reservation.dto.ReservationDtos.CreateReservationRequest;
import com.smartev.reservation.dto.ReservationDtos.ReservationResponse;
import com.smartev.reservation.service.ReservationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Tag(name = "Reservations")
@RestController
@RequestMapping("/api/reservations")
public class ReservationController {

    private final ReservationService service;

    public ReservationController(ReservationService service) {
        this.service = service;
    }

    @Operation(summary = "Rezervasyon oluştur (201; aynı istek tekrarlanırsa 200)")
    @PostMapping
    ResponseEntity<ReservationResponse> create(@AuthenticationPrincipal Jwt jwt,
                                               @Valid @RequestBody CreateReservationRequest request) {
        var result = service.create(CurrentUser.id(jwt), request);
        if (!result.created()) {
            return ResponseEntity.ok(result.reservation());
        }
        return ResponseEntity.status(HttpStatus.CREATED)
                .location(URI.create("/api/reservations/" + result.reservation().id()))
                .body(result.reservation());
    }

    @Operation(summary = "Rezervasyonlarım")
    @GetMapping
    List<ReservationResponse> list(@AuthenticationPrincipal Jwt jwt) {
        return service.list(CurrentUser.id(jwt));
    }

    @Operation(summary = "Rezervasyon detayı")
    @GetMapping("/{id}")
    ReservationResponse get(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        return service.get(CurrentUser.id(jwt), id);
    }

    @Operation(summary = "Beklemedeki rezervasyonu onayla")
    @PostMapping("/{id}/confirm")
    ReservationResponse confirm(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        return service.confirm(CurrentUser.id(jwt), id);
    }

    @Operation(summary = "Rezervasyonu iptal et")
    @PostMapping("/{id}/cancel")
    ReservationResponse cancel(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        return service.cancel(CurrentUser.id(jwt), id);
    }

    @Operation(summary = "Bir şarj noktasının dolu zaman aralıkları")
    @GetMapping("/points/{pointId}/busy")
    List<BusySlot> busy(@PathVariable Long pointId,
                        @RequestParam(required = false) Instant from,
                        @RequestParam(required = false) Instant to) {
        return service.busySlots(pointId, from, to);
    }
}
