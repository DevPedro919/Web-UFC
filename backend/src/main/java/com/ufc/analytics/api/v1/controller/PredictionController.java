package com.ufc.analytics.api.v1.controller;

import com.ufc.analytics.api.v1.dto.ApiResponse;
import com.ufc.analytics.api.v1.dto.UpcomingEventDto;
import com.ufc.analytics.shared.service.PredictionService;
import com.ufc.analytics.shared.service.UpcomingFightSyncService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/predictions")
@Tag(name = "Palpites", description = "Palpites para próximas lutas (cards futuros)")
public class PredictionController {
    private final PredictionService predictionService;
    private final UpcomingFightSyncService upcomingFightSyncService;

    public PredictionController(PredictionService predictionService, UpcomingFightSyncService upcomingFightSyncService) {
        this.predictionService = predictionService;
        this.upcomingFightSyncService = upcomingFightSyncService;
    }

    @GetMapping("/upcoming")
    @Operation(summary = "Lista cards futuros com lutas e palpites")
    public ApiResponse<List<UpcomingEventDto>> upcoming(@RequestParam(defaultValue = "false") boolean includePastDays) {
        return ApiResponse.of(predictionService.upcomingEvents(includePastDays));
    }

    @GetMapping("/stats")
    @Operation(summary = "Placar dos palpites: acertos, pontos, sequência e histórico")
    public ApiResponse<Map<String, Object>> stats() {
        return ApiResponse.of(predictionService.stats());
    }

    @PutMapping("/upcoming/{upcomingFightPublicId}")
    @Operation(summary = "Salva/atualiza palpite de uma luta futura (bloqueia a 1 dia do evento)")
    public ApiResponse<UpcomingEventDto.UpcomingFightDto> save(@PathVariable String upcomingFightPublicId,
                                                               @RequestBody UpcomingEventDto.SavePredictionRequest request) {
        return ApiResponse.of(predictionService.savePrediction(upcomingFightPublicId, request));
    }

    @PostMapping("/sync-upcoming")
    @Operation(summary = "Sincroniza lutas futuras (agenda UFC) e importa arquivo manual Tapology se existir")
    public ApiResponse<Map<String, Object>> syncUpcoming(@RequestParam(defaultValue = "120") int daysAhead) {
        return ApiResponse.of(upcomingFightSyncService.syncUpcoming(daysAhead));
    }
}
