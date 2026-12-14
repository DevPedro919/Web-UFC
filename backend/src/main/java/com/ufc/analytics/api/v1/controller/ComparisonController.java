package com.ufc.analytics.api.v1.controller;

import com.ufc.analytics.api.v1.dto.ApiResponse;
import com.ufc.analytics.api.v1.dto.ComparisonDto;
import com.ufc.analytics.shared.service.AthleteService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/comparisons")
@Tag(name = "Comparações", description = "Comparação entre atletas")
public class ComparisonController {
    private final AthleteService athleteService;

    public ComparisonController(AthleteService athleteService) {
        this.athleteService = athleteService;
    }

    @GetMapping("/athletes")
    @Operation(summary = "Compara dois atletas", description = "Comparação lado a lado com vantagens calculadas a partir dos dados disponíveis.")
    public ApiResponse<ComparisonDto> compareAthletes(@RequestParam String a, @RequestParam String b) {
        return ApiResponse.of(athleteService.compare(a, b));
    }
}
