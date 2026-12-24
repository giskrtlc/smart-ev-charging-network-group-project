package com.smartev.billing.controller;

import com.smartev.billing.dto.InvoiceResponse;
import com.smartev.billing.service.InvoiceService;
import com.smartev.common.security.CurrentUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@Tag(name = "Invoices")
@RestController
@RequestMapping("/api/invoices")
public class InvoiceController {

    private final InvoiceService service;

    public InvoiceController(InvoiceService service) {
        this.service = service;
    }

    @Operation(summary = "Faturalarım")
    @GetMapping
    List<InvoiceResponse> list(@AuthenticationPrincipal Jwt jwt) {
        return service.list(CurrentUser.id(jwt)).stream().map(InvoiceResponse::from).toList();
    }

    @Operation(summary = "Fatura detayı")
    @GetMapping("/{id}")
    InvoiceResponse get(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        return InvoiceResponse.from(service.get(CurrentUser.id(jwt), id));
    }

    @Operation(summary = "Şarj oturumunun faturası")
    @GetMapping("/session/{sessionId}")
    InvoiceResponse bySession(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID sessionId) {
        return InvoiceResponse.from(service.getBySession(CurrentUser.id(jwt), sessionId));
    }
}
