package com.ufc.analytics.api.v1.controller;

import com.ufc.analytics.api.v1.dto.ApiResponse;
import com.ufc.analytics.api.v1.dto.FightIngestRequest;
import com.ufc.analytics.api.v1.dto.IngestionRunDto;
import com.ufc.analytics.shared.service.AthleteEligibilityService;
import com.ufc.analytics.shared.service.FightIngestionService;
import com.ufc.analytics.shared.service.IngestionScheduler;
import com.ufc.analytics.shared.service.UfcLiveSyncService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/ingestion")
@Tag(name = "Ingestão e qualidade")
public class IngestionOpsController {
    private final IngestionScheduler scheduler;
    private final UfcLiveSyncService liveSyncService;
    private final FightIngestionService fightIngestionService;
    private final AthleteEligibilityService eligibilityService;

    public IngestionOpsController(IngestionScheduler scheduler,
                                  UfcLiveSyncService liveSyncService,
                                  FightIngestionService fightIngestionService,
                                  AthleteEligibilityService eligibilityService) {
        this.scheduler = scheduler;
        this.liveSyncService = liveSyncService;
        this.fightIngestionService = fightIngestionService;
        this.eligibilityService = eligibilityService;
    }

    @PostMapping("/sync")
    @Operation(summary = "Dispara sincronização externa (API-18)", description = "Usa conector configurado em app.ingestion.*; sem configuração retorna execução NOOP rastreável.")
    public ApiResponse<IngestionRunDto> sync() {
        return ApiResponse.of(IngestionRunDto.from(scheduler.sync()));
    }

    @GetMapping("/check-updates")
    @Operation(summary = "Verifica se há novos eventos/lutas no UFCStats", description = "Compara o calendário público do UFCStats com os eventos já salvos na API sem alterar o banco.")
    public ApiResponse<Map<String, Object>> checkUpdates() {
        return ApiResponse.of(liveSyncService.checkUpdates());
    }

    @PostMapping("/sync-live")
    @Operation(summary = "Atualiza a API com novos eventos/lutas do UFCStats", description = "Busca eventos concluídos ausentes na base, importa lutas e registra execução de ingestão (API-18, RNF-06).")
    public ApiResponse<IngestionRunDto> syncLive(@RequestParam(defaultValue = "5") int maxEvents) {
        return ApiResponse.of(IngestionRunDto.from(liveSyncService.syncNewEvents(maxEvents)));
    }

    @PostMapping("/fights")
    @Operation(summary = "Importa cartel completo de lutas (UFC, DWCS e outros eventos)", description = "Permite adicionar lutas fora do UFC ao histórico profissional do atleta com deduplicação (API-11).")
    public ApiResponse<IngestionRunDto> ingestFights(@Valid @RequestBody FightIngestRequest request) {
        return ApiResponse.of(IngestionRunDto.from(fightIngestionService.ingestFights(request.source(), request.fights())));
    }

    @PostMapping("/cleanup-non-ufc")
    @Operation(summary = "Remove atletas sem lutas no UFC ou Contender Series", description = "Mantém apenas lutadores com luta no UFC ou no DWCS (preserva atletas referenciados em cards do usuário).")
    public ApiResponse<Map<String, Object>> cleanupNonUfc(@RequestParam(defaultValue = "true") boolean dryRun) {
        return ApiResponse.of(eligibilityService.cleanupIneligibleAthletes(dryRun));
    }
}
