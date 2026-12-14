package com.ufc.analytics.api.v1.controller;

import com.ufc.analytics.api.v1.dto.ApiResponse;
import com.ufc.analytics.api.v1.dto.EventCardDto;
import com.ufc.analytics.modules.cardcreator.service.CardVersioningService;
import com.ufc.analytics.modules.cardcreator.service.EventCardService;
import com.ufc.analytics.shared.domain.enums.FightType;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/event-cards")
@Tag(name = "Cards de eventos (usuário)", description = "Domínio do Módulo 01: cards criados pelo usuário (separado dos eventos reais do UFC)")
public class EventCardController {
    private final EventCardService service;
    private final CardVersioningService versioningService;

    public EventCardController(EventCardService service, CardVersioningService versioningService) {
        this.service = service;
        this.versioningService = versioningService;
    }

    @GetMapping
    @Operation(summary = "Lista/busca cards do usuário", description = "Filtra por nome/local e tipo de evento com paginação e ordenação padronizada (API-31, API-34).")
    public ApiResponse<List<EventCardDto>> list(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) FightType type,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "updatedAt") String sort,
            @RequestParam(defaultValue = "desc") String dir) {
        Page<EventCardDto> result = service.search(q, type, page, size, sort, dir);
        return ApiResponse.of(result.getContent(),
                new ApiResponse.Meta(result.getNumber(), result.getSize(), result.getTotalElements(), result.getTotalPages()));
    }

    @GetMapping("/{publicId}")
    @Operation(summary = "Detalhe do card")
    public ApiResponse<EventCardDto> get(@PathVariable String publicId) {
        return ApiResponse.of(service.get(publicId));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Cria um card de evento")
    public ApiResponse<EventCardDto> create(@Valid @RequestBody EventCardDto.UpsertRequest request) {
        return ApiResponse.of(service.create(request));
    }

    @PutMapping("/{publicId}")
    @Operation(summary = "Atualiza um card de evento (incrementa versão)")
    public ApiResponse<EventCardDto> update(@PathVariable String publicId,
                                            @Valid @RequestBody EventCardDto.UpsertRequest request) {
        return ApiResponse.of(service.update(publicId, request));
    }

    @DeleteMapping("/{publicId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Remove um card de evento")
    public void delete(@PathVariable String publicId) {
        service.delete(publicId);
    }

    @GetMapping("/{publicId}/versions")
    @Operation(summary = "Lista histórico de versões salvas do card (API-31, RF-31)")
    public ApiResponse<List<CardVersioningService.VersionSummaryDto>> versions(@PathVariable String publicId) {
        service.get(publicId); // valida existência
        return ApiResponse.of(versioningService.listVersions(publicId));
    }

    @GetMapping("/{publicId}/versions/{version}")
    @Operation(summary = "Detalha snapshot e avaliação de uma versão específica do card")
    public ApiResponse<CardVersioningService.VersionDetailDto> getVersion(@PathVariable String publicId,
                                                                          @PathVariable int version) {
        return ApiResponse.of(versioningService.getVersion(publicId, version));
    }

    @GetMapping("/{publicId}/versions/compare")
    @Operation(summary = "Compara duas versões anteriores do card (RF-31)")
    public ApiResponse<CardVersioningService.VersionDiffDto> compareVersions(@PathVariable String publicId,
                                                                             @RequestParam int from,
                                                                             @RequestParam int to) {
        return ApiResponse.of(versioningService.compareVersions(publicId, from, to));
    }
}
