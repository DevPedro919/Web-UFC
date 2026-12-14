package com.ufc.analytics.api.v1.controller;

import com.ufc.analytics.api.v1.dto.AnalysisWeightsDto;
import com.ufc.analytics.api.v1.dto.ApiResponse;
import com.ufc.analytics.modules.cardcreator.service.CardAnalysisService;
import com.ufc.analytics.shared.service.FightAnalysisService;
import com.ufc.analytics.shared.service.LocationAnalysisService;
import com.ufc.analytics.shared.service.MatchmakingService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/analysis")
@Tag(name = "Análises e Matchmaking", description = "Serviços reutilizáveis de análise de luta, matchmaking, localização e nota de card (API-06, API-32)")
public class AnalysisController {
    private final FightAnalysisService fightAnalysisService;
    private final MatchmakingService matchmakingService;
    private final LocationAnalysisService locationAnalysisService;
    private final CardAnalysisService cardAnalysisService;

    public AnalysisController(FightAnalysisService fightAnalysisService,
                              MatchmakingService matchmakingService,
                              LocationAnalysisService locationAnalysisService,
                              CardAnalysisService cardAnalysisService) {
        this.fightAnalysisService = fightAnalysisService;
        this.matchmakingService = matchmakingService;
        this.locationAnalysisService = locationAnalysisService;
        this.cardAnalysisService = cardAnalysisService;
    }

    @GetMapping("/weights")
    @Operation(summary = "Pesos padrão de análise (Seção 4.2)")
    public ApiResponse<AnalysisWeightsDto> weights() {
        return ApiResponse.of(AnalysisWeightsDto.defaults());
    }

    @PostMapping("/fight")
    @Operation(summary = "Analisa uma luta (0 a 100)", description = "Retorna nota ponderada, critérios, vantagens técnicas, riscos e justificativa factual (RF-17, RF-18, RN-05).")
    public ApiResponse<FightAnalysisService.FightAnalysisResult> analyzeFight(@Valid @RequestBody FightAnalyzeRequest req) {
        return ApiResponse.of(fightAnalysisService.analyzeFight(
                req.fighterAPublicId(), req.fighterBPublicId(),
                Boolean.TRUE.equals(req.titleFight()), req.customWeights()));
    }

    @PostMapping("/matchmaking")
    @Operation(summary = "Avalia matchmaking e nível de realismo (RF-19)")
    public ApiResponse<MatchmakingService.MatchmakingEvaluation> evaluateMatchmaking(@Valid @RequestBody MatchupRequest req) {
        return ApiResponse.of(matchmakingService.evaluateMatchup(req.fighterAPublicId(), req.fighterBPublicId()));
    }

    @GetMapping("/matchmaking/suggestions")
    @Operation(summary = "Sugere adversários compatíveis para um lutador (RF-19)")
    public ApiResponse<List<MatchmakingService.MatchmakingSuggestion>> suggestOpponents(
            @RequestParam String athletePublicId,
            @RequestParam(defaultValue = "10") int limit) {
        return ApiResponse.of(matchmakingService.suggestOpponents(athletePublicId, limit));
    }

    @PostMapping("/location")
    @Operation(summary = "Avalia localização e arena do evento (RF-21)")
    public ApiResponse<LocationAnalysisService.LocationEvaluation> evaluateLocation(@RequestBody LocationAnalyzeRequest req) {
        return ApiResponse.of(locationAnalysisService.evaluate(
                req.arenaPublicId(), req.country(), req.city(), req.fighterPublicIds()));
    }

    @PostMapping("/event-cards/{cardPublicId}")
    @Operation(summary = "Avalia card completo (nota geral e nota esportiva separada — RF-25..27, RN-06)")
    public ApiResponse<CardAnalysisService.CardAnalysisReport> analyzeCard(@PathVariable String cardPublicId) {
        return ApiResponse.of(cardAnalysisService.analyzeCard(cardPublicId));
    }

    @GetMapping("/event-cards/{cardPublicId}/suggestions")
    @Operation(summary = "Sugere lutas para fortalecer o card (RF-20)")
    public ApiResponse<List<MatchmakingService.CardSuggestion>> suggestCardFights(
            @PathVariable String cardPublicId,
            @RequestParam(defaultValue = "5") int limit) {
        return ApiResponse.of(matchmakingService.suggestForCard(cardPublicId, limit));
    }

    public record FightAnalyzeRequest(
            @NotBlank String fighterAPublicId,
            @NotBlank String fighterBPublicId,
            Boolean titleFight,
            Map<String, Integer> customWeights
    ) {}

    public record MatchupRequest(
            @NotBlank String fighterAPublicId,
            @NotBlank String fighterBPublicId
    ) {}

    public record LocationAnalyzeRequest(
            String arenaPublicId,
            String country,
            String city,
            List<String> fighterPublicIds
    ) {}
}
