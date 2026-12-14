package com.ufc.analytics.api.v1.controller;

import com.ufc.analytics.api.v1.dto.ApiResponse;
import com.ufc.analytics.shared.domain.enums.RankingType;
import com.ufc.analytics.shared.service.RankingService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.springframework.data.domain.Page;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
@Tag(name = "Rankings e Categorias", description = "Rankings históricos por data e catálogo de categorias do UFC (API-13)")
public class RankingController {
    private final RankingService rankingService;

    public RankingController(RankingService rankingService) {
        this.rankingService = rankingService;
    }

    @GetMapping("/rankings")
    @Operation(summary = "Lista rankings oficiais do UFC", description = "Filtra por tipo (DIVISION, POUND_FOR_POUND), fonte (MEDIA, META), divisão e data de referência.")
    public ApiResponse<List<RankingService.RankingRowDto>> rankings(
            @RequestParam(required = false) RankingType type,
            @RequestParam(required = false) String source,
            @RequestParam(required = false) String division,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate asOfDate,
            @RequestParam(defaultValue = "true") boolean latestOnly,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "250") int size,
            @RequestParam(defaultValue = "position") String sort,
            @RequestParam(defaultValue = "asc") String dir) {
        Page<RankingService.RankingRowDto> result = rankingService.search(type, source, division, asOfDate, latestOnly, page, size, sort, dir);
        return ApiResponse.of(result.getContent(),
                new ApiResponse.Meta(result.getNumber(), result.getSize(), result.getTotalElements(), result.getTotalPages()));
    }

    @GetMapping("/divisions")
    @Operation(summary = "Lista categorias do UFC com contagem de atletas e campeões")
    public ApiResponse<List<RankingService.DivisionSummaryDto>> divisions() {
        return ApiResponse.of(rankingService.listDivisions());
    }

    @PostMapping("/rankings/sync")
    @Operation(summary = "Sincroniza rankings oficiais atuais do UFC.com (Top 15 + Meta P4P)")
    public ApiResponse<Map<String, Object>> syncOfficialRankings() {
        return ApiResponse.of(rankingService.syncOfficialRankings());
    }
}
