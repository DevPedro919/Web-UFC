package com.ufc.analytics.api.v1.controller;

import com.ufc.analytics.api.v1.dto.ApiResponse;
import com.ufc.analytics.api.v1.dto.RealEventDto;
import com.ufc.analytics.api.v1.dto.RecentEventDto;
import com.ufc.analytics.shared.service.RealEventService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.LocalDate;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/events")
@Tag(name = "Eventos reais", description = "Consulta de eventos reais do UFC (dados compartilhados)")
public class RealEventController {
    private final RealEventService service;

    public RealEventController(RealEventService service) {
        this.service = service;
    }

    @GetMapping
    @Operation(summary = "Lista/busca eventos reais", description = "Busca por nome, cidade ou país com filtros por período e ordenação padronizada (API-17, API-34).")
    public ApiResponse<List<RealEventDto>> list(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String country,
            @RequestParam(required = false) String city,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "eventDate") String sort,
            @RequestParam(defaultValue = "desc") String dir) {
        Page<RealEventDto> result = service.search(q, country, city, fromDate, toDate, page, size, sort, dir);
        return ApiResponse.of(result.getContent(),
                new ApiResponse.Meta(result.getNumber(), result.getSize(), result.getTotalElements(), result.getTotalPages()));
    }

    @GetMapping("/locations")
    @Operation(summary = "Resumo histórico de eventos reais por cidade/país", description = "Agrupa eventos oficiais do UFC por localização (API-17, RF-02).")
    public ApiResponse<List<RealEventService.LocationHistoryDto>> locations() {
        return ApiResponse.of(service.locationSummary());
    }

    @GetMapping("/recent")
    @Operation(summary = "Últimos eventos concluídos com resultados", description = "Retorna os N eventos mais recentes (por data) com as lutas, vencedor, método e tempo. Usado pela aba 'Eventos anteriores'.")
    public ApiResponse<List<RecentEventDto>> recent(@RequestParam(defaultValue = "10") int limit) {
        return ApiResponse.of(service.recentCompletedEvents(limit));
    }

    @GetMapping("/{publicId}")
    @Operation(summary = "Detalhe do evento real")
    public ApiResponse<RealEventDto> get(@PathVariable String publicId) {
        return ApiResponse.of(service.getByPublicId(publicId));
    }
}

