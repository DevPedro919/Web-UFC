package com.ufc.analytics.api.v1.controller;

import com.ufc.analytics.api.v1.dto.ApiResponse;
import com.ufc.analytics.api.v1.dto.ArenaCreateRequest;
import com.ufc.analytics.api.v1.dto.ArenaDto;
import com.ufc.analytics.api.v1.dto.RealEventDto;
import com.ufc.analytics.shared.service.ArenaService;
import com.ufc.analytics.shared.service.RealEventService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/arenas")
@Tag(name = "Arenas", description = "Consulta e cadastro de arenas")
public class ArenaController {
    private final ArenaService arenaService;
    private final RealEventService realEventService;

    public ArenaController(ArenaService arenaService, RealEventService realEventService) {
        this.arenaService = arenaService;
        this.realEventService = realEventService;
    }

    @GetMapping
    @Operation(summary = "Lista/busca arenas", description = "Busca por nome, cidade ou país com filtros e ordenação padronizada (API-30, API-34).")
    public ApiResponse<List<ArenaDto>> list(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String country,
            @RequestParam(required = false) String city,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "name") String sort,
            @RequestParam(defaultValue = "asc") String dir) {
        Page<ArenaDto> result = arenaService.search(q, country, city, page, size, sort, dir);
        return ApiResponse.of(result.getContent(),
                new ApiResponse.Meta(result.getNumber(), result.getSize(), result.getTotalElements(), result.getTotalPages()));
    }

    @GetMapping("/{publicId}")
    @Operation(summary = "Detalhe da arena")
    public ApiResponse<ArenaDto> get(@PathVariable String publicId) {
        return ApiResponse.of(arenaService.getByPublicId(publicId));
    }

    @GetMapping("/{publicId}/events")
    @Operation(summary = "Histórico de eventos do UFC vinculados à arena")
    public ApiResponse<List<RealEventDto>> events(@PathVariable String publicId) {
        // valida existência
        arenaService.getByPublicId(publicId);
        return ApiResponse.of(realEventService.byArena(publicId));
    }

    @GetMapping("/{publicId}/history")
    @Operation(summary = "Histórico completo da arena e da cidade", description = "Separa eventos vinculados diretamente à arena dos eventos históricos do UFC na mesma cidade (API-17, API-22).")
    public ApiResponse<java.util.Map<String, Object>> history(@PathVariable String publicId) {
        ArenaDto arena = arenaService.getByPublicId(publicId);
        List<RealEventDto> arenaEvents = realEventService.byArena(publicId);
        List<RealEventDto> cityEvents = realEventService.byCity(arena.city(), arena.country());
        java.util.Map<String, Object> body = new java.util.LinkedHashMap<>();
        body.put("arena", arena);
        body.put("arenaEventsCount", arenaEvents.size());
        body.put("arenaEvents", arenaEvents);
        body.put("cityEventsCount", cityEvents.size());
        body.put("cityEvents", cityEvents);
        return ApiResponse.of(body);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Cadastra uma nova arena")
    public ApiResponse<ArenaDto> create(@Valid @RequestBody ArenaCreateRequest request) {
        return ApiResponse.of(arenaService.create(request));
    }
}
