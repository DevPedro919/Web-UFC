package com.ufc.analytics.api.v1.controller;

import com.ufc.analytics.api.v1.dto.ApiResponse;
import com.ufc.analytics.api.v1.dto.AthleteDto;
import com.ufc.analytics.api.v1.dto.AthleteProfileDto;
import com.ufc.analytics.api.v1.dto.AthleteStatsDto;
import com.ufc.analytics.api.v1.dto.ComparisonDto;
import com.ufc.analytics.api.v1.dto.FightRecordDto;
import com.ufc.analytics.api.v1.dto.ValenceDto;
import com.ufc.analytics.shared.domain.enums.AthleteStatus;
import com.ufc.analytics.shared.service.AthleteEvolutionService;
import com.ufc.analytics.shared.service.AthleteService;
import com.ufc.analytics.shared.service.AthleteStatsService;
import com.ufc.analytics.shared.service.ValenceCalculationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import java.util.Map;
import org.springframework.data.domain.Page;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/athletes")
@Tag(name = "Atletas", description = "Consulta de atletas do UFC (dados compartilhados)")
public class AthleteController {
    private final AthleteService athleteService;
    private final AthleteStatsService statsService;
    private final ValenceCalculationService valenceService;
    private final AthleteEvolutionService evolutionService;

    public AthleteController(AthleteService athleteService,
                             AthleteStatsService statsService,
                             ValenceCalculationService valenceService,
                             AthleteEvolutionService evolutionService) {
        this.athleteService = athleteService;
        this.statsService = statsService;
        this.valenceService = valenceService;
        this.evolutionService = evolutionService;
    }

    @GetMapping
    @Operation(summary = "Lista/busca atletas", description = "Busca por nome, apelido ou nacionalidade com filtros por categoria, situacao, campeao/ex-campeao, nacionalidade e ordenacao padronizada.")
    public ApiResponse<List<AthleteDto>> list(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String division,
            @RequestParam(required = false) AthleteStatus status,
            @RequestParam(required = false) Boolean champion,
            @RequestParam(required = false) Boolean formerChampion,
            @RequestParam(required = false) String nationality,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "name") String sort,
            @RequestParam(defaultValue = "asc") String dir) {
        Page<AthleteDto> result = athleteService.search(q, division, status, champion, formerChampion, nationality, page, size, sort, dir);
        return ApiResponse.of(result.getContent(),
                new ApiResponse.Meta(result.getNumber(), result.getSize(), result.getTotalElements(), result.getTotalPages()));
    }

    @GetMapping("/nationalities")
    @Operation(summary = "Lista nacionalidades disponiveis", description = "Retorna as nacionalidades distintas cadastradas para uso em filtros do simulador/card builder.")
    public ApiResponse<List<String>> nationalities() {
        return ApiResponse.of(athleteService.listNationalities());
    }
    @GetMapping("/{publicId}")
    @Operation(summary = "Perfil do atleta")
    public ApiResponse<AthleteDto> get(@PathVariable String publicId) {
        return ApiResponse.of(athleteService.getByPublicId(publicId));
    }

    @GetMapping("/{publicId}/fights")
    @Operation(summary = "Histórico de lutas do atleta (carreira completa ou filtrado)", description = "Retorna até 200 lutas ordenadas da mais recente para a mais antiga. Use scope=ALL, UFC ou NON_UFC.")
    public ApiResponse<List<FightRecordDto>> fights(@PathVariable String publicId,
                                                    @RequestParam(defaultValue = "5") int limit,
                                                    @RequestParam(defaultValue = "ALL") String scope) {
        return ApiResponse.of(athleteService.fights(publicId, limit, scope));
    }

    @GetMapping("/{publicId}/profile")
    @Operation(summary = "Perfil completo do atleta", description = "Perfil + últimos resultados + valências (IA, rotuladas) + histórico de ranking.")
    public ApiResponse<AthleteProfileDto> profile(@PathVariable String publicId) {
        return ApiResponse.of(athleteService.getProfile(publicId));
    }

    @GetMapping("/{publicId}/stats")
    @Operation(summary = "Estatísticas agregadas do atleta", description = "Agregados calculados a partir de estatísticas por luta/round (API-14..16). Dados ausentes retornam null.")
    public ApiResponse<AthleteStatsDto> stats(@PathVariable String publicId) {
        return ApiResponse.of(statsService.getStats(publicId));
    }

    @GetMapping("/{publicId}/valences")
    @Operation(summary = "Valências de 0 a 100 do atleta", description = "Calculadas por percentis da divisão e rotuladas como geradas por modelo estatístico (RN-01..04).")
    public ApiResponse<ValenceDto> valences(@PathVariable String publicId) {
        return ApiResponse.of(valenceService.getOrCalculate(publicId));
    }

    @PostMapping("/{publicId}/valences/recalculate")
    @Operation(summary = "Recalcula as valências do atleta")
    public ApiResponse<ValenceDto> recalculateValences(@PathVariable String publicId) {
        return ApiResponse.of(valenceService.recalculate(publicId));
    }

    @PostMapping("/valences/recalculate-all")
    @Operation(summary = "Recalcula valências de toda a base por percentis da divisão")
    public ApiResponse<Map<String, Object>> recalculateAllValences() {
        return ApiResponse.of(valenceService.recalculateAll());
    }

    @GetMapping("/{publicId}/evolution")
    @Operation(summary = "Evolução temporal de estatísticas e valências do atleta (RF-15, RF-16)")
    public ApiResponse<AthleteEvolutionService.EvolutionReport> evolution(@PathVariable String publicId) {
        return ApiResponse.of(evolutionService.getEvolution(publicId));
    }

    @GetMapping("/compare")
    @Operation(summary = "Compara dois atletas (alias)", deprecated = true, description = "Alias mantido por compatibilidade em /v1. Prefira GET /api/v1/comparisons/athletes.")
    public ApiResponse<ComparisonDto> compare(@RequestParam String a, @RequestParam String b) {
        return ApiResponse.of(athleteService.compare(a, b));
    }
}
