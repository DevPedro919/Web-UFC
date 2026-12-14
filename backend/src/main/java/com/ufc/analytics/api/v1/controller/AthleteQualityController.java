package com.ufc.analytics.api.v1.controller;

import com.ufc.analytics.api.v1.dto.ApiResponse;
import com.ufc.analytics.api.v1.dto.CompletenessDto;
import com.ufc.analytics.shared.service.IngestionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/athletes")
@Tag(name = "Atletas", description = "Consulta e governança de atletas do UFC")
public class AthleteQualityController {
    private final IngestionService ingestionService;

    public AthleteQualityController(IngestionService ingestionService) {
        this.ingestionService = ingestionService;
    }

    @GetMapping("/{publicId}/completeness")
    @Operation(summary = "Completude dos dados do atleta (API-26)")
    public ApiResponse<CompletenessDto> completeness(@PathVariable String publicId) {
        return ApiResponse.of(ingestionService.athleteCompleteness(publicId));
    }
}
