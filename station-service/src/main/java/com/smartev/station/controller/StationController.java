package com.smartev.station.controller;

import com.smartev.station.domain.ConnectorType;
import com.smartev.station.dto.StationDtos.CreateStationRequest;
import com.smartev.station.dto.StationDtos.PointDetailResponse;
import com.smartev.station.dto.StationDtos.StationResponse;
import com.smartev.station.dto.StationDtos.UpdateStatusRequest;
import com.smartev.station.service.StationFilter;
import com.smartev.station.service.StationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.util.List;

@Tag(name = "Stations")
@RestController
@RequestMapping("/api/stations")
public class StationController {

    private final StationService stationService;

    public StationController(StationService stationService) {
        this.stationService = stationService;
    }

    @Operation(summary = "İstasyonları listele ve filtrele")
    @SecurityRequirements
    @GetMapping
    List<StationResponse> search(@RequestParam(required = false) String city,
                                 @RequestParam(required = false) ConnectorType connectorType,
                                 @RequestParam(defaultValue = "false") boolean availableOnly,
                                 @RequestParam(required = false) BigDecimal minPowerKw,
                                 @RequestParam(required = false) Double lat,
                                 @RequestParam(required = false) Double lng,
                                 @RequestParam(required = false) Double radiusKm) {
        return stationService.search(
                new StationFilter(city, connectorType, availableOnly, minPowerKw, lat, lng, radiusKm));
    }

    @Operation(summary = "İstasyon detayı")
    @SecurityRequirements
    @GetMapping("/{id}")
    StationResponse get(@PathVariable Long id) {
        return stationService.get(id);
    }

    @Operation(summary = "Şarj noktası detayı")
    @SecurityRequirements
    @GetMapping("/points/{pointId}")
    PointDetailResponse getPoint(@PathVariable Long pointId) {
        return stationService.getPoint(pointId);
    }

    @Operation(summary = "İstasyon ekle (ADMIN)")
    @PreAuthorize("hasRole('ADMIN')")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    StationResponse create(@Valid @RequestBody CreateStationRequest request) {
        return stationService.create(request);
    }

    @Operation(summary = "Şarj noktası durumunu değiştir (ADMIN)")
    @PreAuthorize("hasRole('ADMIN')")
    @PatchMapping("/points/{pointId}/status")
    PointDetailResponse updateStatus(@PathVariable Long pointId, @Valid @RequestBody UpdateStatusRequest request) {
        return stationService.updateStatus(pointId, request.status());
    }
}
