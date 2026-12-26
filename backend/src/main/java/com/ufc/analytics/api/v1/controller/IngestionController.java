package com.ufc.analytics.api.v1.controller;

import com.ufc.analytics.api.v1.dto.ApiResponse;
import com.ufc.analytics.api.v1.dto.AthleteIngestRequest;
import com.ufc.analytics.api.v1.dto.IngestionRunDto;
import com.ufc.analytics.api.v1.dto.NationalityIngestRequest;
import com.ufc.analytics.api.v1.dto.PhotoIngestRequest;
import com.ufc.analytics.shared.service.FightDedupeService;
import com.ufc.analytics.shared.service.IngestionService;
import com.ufc.analytics.shared.service.NationalityIngestionService;
import com.ufc.analytics.shared.service.PhotoIngestionService;
import com.ufc.analytics.shared.service.RosterStatusService;
import com.ufc.analytics.shared.service.UfcLiveSyncService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/ingestion")
@Tag(name = "Ingestão e qualidade", description = "Importação de dados, auditoria de execuções e indicador de completude (API-18..26)")
public class IngestionController {
    private final IngestionService ingestionService;
    private final PhotoIngestionService photoIngestionService;
    private final NationalityIngestionService nationalityIngestionService;
    private final UfcLiveSyncService ufcLiveSyncService;
    private final FightDedupeService fightDedupeService;
    private final RosterStatusService rosterStatusService;

    public IngestionController(IngestionService ingestionService,
                               PhotoIngestionService photoIngestionService,
                               NationalityIngestionService nationalityIngestionService,
                               UfcLiveSyncService ufcLiveSyncService,
                               FightDedupeService fightDedupeService,
                               RosterStatusService rosterStatusService) {
        this.ingestionService = ingestionService;
        this.photoIngestionService = photoIngestionService;
        this.nationalityIngestionService = nationalityIngestionService;
        this.ufcLiveSyncService = ufcLiveSyncService;
        this.fightDedupeService = fightDedupeService;
        this.rosterStatusService = rosterStatusService;
    }

    @PostMapping("/nationalities")
    @Operation(summary = "Atualiza nacionalidades de atletas em lote", description = "Respeita correções manuais (API-24) e registra trilha de auditoria.")
    public ApiResponse<IngestionRunDto> ingestNationalities(@Valid @RequestBody NationalityIngestRequest request) {
        return ApiResponse.of(IngestionRunDto.from(
                nationalityIngestionService.ingestNationalities(request.source(), request.athletes())));
    }

    @PostMapping("/photos")
    @Operation(summary = "Importa fotos licenciadas de atletas em lote", description = "Exige photoUrl + photoLicense (API-25) e respeita correções manuais (API-24).")
    public ApiResponse<IngestionRunDto> ingestPhotos(@Valid @RequestBody PhotoIngestRequest request) {
        return ApiResponse.of(IngestionRunDto.from(photoIngestionService.ingestPhotos(request.source(), request.photos())));
    }

    @PostMapping("/photos/espn-backfill")
    @Operation(summary = "Preenche fotos faltantes com headshots ESPN", description = "Busca match exato de nome na ESPN para atletas sem foto utilizável, respeita correções manuais (API-24) e registra auditoria.")
    public ApiResponse<IngestionRunDto> backfillEspnPhotos(@RequestParam(defaultValue = "200") int limit) {
        return ApiResponse.of(IngestionRunDto.from(photoIngestionService.backfillMissingEspnPhotos(limit)));
    }

    @PostMapping("/fights/dedupe")
    @Operation(summary = "Remove lutas duplicadas do histórico", description = "Mescla cópias da mesma luta (variantes de nome/evento/data) no registro mais completo, preservando estatísticas por round. Use dryRun=true para simular.")
    public ApiResponse<IngestionRunDto> dedupeFights(@RequestParam(defaultValue = "false") boolean dryRun) {
        return ApiResponse.of(IngestionRunDto.from(fightDedupeService.dedupeAll(dryRun)));
    }

    @PostMapping("/roster-status")
    @Operation(summary = "Reclassifica status dos lutadores", description = "Ativo: campeão, ranqueado, luta futura ou lutou no UFC em até 2 anos. Demitido/não contratado: sem ranking/luta futura e última luta entre 2 e 3 anos. Inativo: mais de 3 anos sem lutar no UFC. Aposentados e correções manuais são preservados.")
    public ApiResponse<IngestionRunDto> refreshRosterStatus(@RequestParam(defaultValue = "false") boolean dryRun) {
        return ApiResponse.of(IngestionRunDto.from(rosterStatusService.refreshRosterStatus(dryRun)));
    }

    @PostMapping("/athletes")
    @Operation(summary = "Importa/atualiza atletas", description = "Upsert com dedupe por nome+nacionalidade, respeita correções manuais (override) e registra execução.")
    public ApiResponse<IngestionRunDto> ingestAthletes(@Valid @RequestBody AthleteIngestRequest request) {
        String source = request.source();
        List<IngestionService.AthleteIngestRow> rows = request.athletes() == null ? List.of()
                : request.athletes().stream()
                .map(r -> new IngestionService.AthleteIngestRow(r.name(), r.nickname(), r.nationality(), r.division(), r.stance(), r.status(), r.sourceUrl()))
                .toList();
        return ApiResponse.of(IngestionRunDto.from(ingestionService.ingestAthletes(source, rows)));
    }

    @GetMapping("/runs")
    @Operation(summary = "Últimas execuções de ingestão")
    public ApiResponse<List<IngestionRunDto>> runs() {
        return ApiResponse.of(ingestionService.recentRuns().stream().map(IngestionRunDto::from).toList());
    }

    @GetMapping("/quality/athletes")
    @Operation(summary = "Indicador de completude da base de atletas")
    public ApiResponse<Map<String, Object>> athleteQuality() {
        return ApiResponse.of(ingestionService.qualityReport());
    }

    @PostMapping("/sync-dwcs-2026")
    @Operation(summary = "Importa todos os lutadores e lutas das 10 semanas do DWCS 2026 (Season 10)")
    public ApiResponse<Map<String, Object>> syncDwcs2026() {
        return ApiResponse.of(ufcLiveSyncService.syncDwcs2026());
    }
}
