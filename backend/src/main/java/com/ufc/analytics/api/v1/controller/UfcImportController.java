package com.ufc.analytics.api.v1.controller;

import com.ufc.analytics.api.v1.dto.ApiResponse;
import com.ufc.analytics.shared.service.UfcStatsImportService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.Map;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/ingestion")
@Tag(name = "Ingestão e qualidade")
public class UfcImportController {
    private final UfcStatsImportService importService;
    public UfcImportController(UfcStatsImportService importService) { this.importService = importService; }

    @PostMapping("/import-ufcstats")
    @Operation(summary = "Importa base histórica do UFCStats (dataset bundled)", description = "Importa lutadores e resultados históricos do UFC a partir do dataset empacotado (fonte: ufcstats.com / Greco1899).")
    public ApiResponse<Map<String, Object>> importUfcStats() {
        return ApiResponse.of(importService.importBundled());
    }
}
