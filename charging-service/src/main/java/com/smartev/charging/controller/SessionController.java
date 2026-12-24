package com.smartev.charging.controller;

import com.smartev.charging.dto.SessionDtos.SessionResponse;
import com.smartev.charging.dto.SessionDtos.StartSessionRequest;
import com.smartev.charging.service.ChargingService;
import com.smartev.common.security.CurrentUser;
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
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.util.List;
import java.util.UUID;

@Tag(name = "Charging sessions")
@RestController
@RequestMapping("/api/sessions")
public class SessionController {

    private final ChargingService service;

    public SessionController(ChargingService service) {
        this.service = service;
    }

    @Operation(summary = "Rezervasyondan şarj oturumu başlat (201; zaten aktifse 200)")
    @PostMapping
    ResponseEntity<SessionResponse> start(@AuthenticationPrincipal Jwt jwt,
                                          @Valid @RequestBody StartSessionRequest request) {
        var result = service.start(CurrentUser.id(jwt), jwt.getTokenValue(), request.reservationId());
        if (!result.created()) {
            return ResponseEntity.ok(result.session());
        }
        return ResponseEntity.status(HttpStatus.CREATED)
                .location(URI.create("/api/sessions/" + result.session().id()))
                .body(result.session());
    }

    @Operation(summary = "Şarj oturumunu durdur")
    @PostMapping("/{id}/stop")
    SessionResponse stop(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        return service.stop(CurrentUser.id(jwt), id);
    }

    @Operation(summary = "Şarj oturumu geçmişim")
    @GetMapping
    List<SessionResponse> list(@AuthenticationPrincipal Jwt jwt) {
        return service.list(CurrentUser.id(jwt));
    }

    @Operation(summary = "Oturum detayı")
    @GetMapping("/{id}")
    SessionResponse get(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        return service.get(CurrentUser.id(jwt), id);
    }
}
