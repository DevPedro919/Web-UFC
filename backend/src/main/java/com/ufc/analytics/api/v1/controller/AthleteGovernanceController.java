package com.ufc.analytics.api.v1.controller;

import com.ufc.analytics.api.v1.dto.ApiResponse;
import com.ufc.analytics.api.v1.dto.AthleteDto;
import com.ufc.analytics.api.v1.dto.AuditEntryDto;
import com.ufc.analytics.api.v1.dto.ManualCorrectionRequest;
import com.ufc.analytics.shared.service.AthleteService;
import com.ufc.analytics.shared.service.AuditService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/athletes")
@Tag(name = "Atletas", description = "Consulta e governança de atletas do UFC")
public class AthleteGovernanceController {
    private final AthleteService athleteService;
    private final AuditService auditService;

    public AthleteGovernanceController(AthleteService athleteService, AuditService auditService) {
        this.athleteService = athleteService;
        this.auditService = auditService;
    }

    @PostMapping("/{publicId}/corrections")
    @Operation(summary = "Correção manual de campo (com auditoria)", description = "Registra trilha de auditoria e marca override para impedir sobrescrita por ingestão automática.")
    public ApiResponse<AthleteDto> correct(@PathVariable String publicId, @Valid @RequestBody ManualCorrectionRequest request) {
        return ApiResponse.of(athleteService.applyManualCorrection(publicId, request));
    }

    @GetMapping("/{publicId}/audit")
    @Operation(summary = "Histórico de auditoria do atleta")
    public ApiResponse<List<AuditEntryDto>> audit(@PathVariable String publicId) {
        athleteService.getByPublicId(publicId); // valida existência
        return ApiResponse.of(auditService.history("Athlete", publicId).stream().map(AuditEntryDto::from).toList());
    }
}
