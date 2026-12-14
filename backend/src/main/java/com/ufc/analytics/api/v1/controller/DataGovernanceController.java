package com.ufc.analytics.api.v1.controller;

import com.ufc.analytics.api.v1.dto.ApiResponse;
import com.ufc.analytics.api.v1.dto.ConflictResolutionRequest;
import com.ufc.analytics.api.v1.dto.DataConflictDto;
import com.ufc.analytics.api.v1.dto.MergeAthletesRequest;
import com.ufc.analytics.shared.service.DataGovernanceService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.Map;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/quality")
@Tag(name = "Qualidade de dados", description = "Consistência, conflitos e governança (API-20,21,23,24)")
public class DataGovernanceController {
    private final DataGovernanceService governanceService;

    public DataGovernanceController(DataGovernanceService governanceService) {
        this.governanceService = governanceService;
    }

    @PostMapping("/conflicts/{id}/resolve")
    @Operation(summary = "Resolve conflito (aceitar incoming ou manter existente)")
    public ApiResponse<DataConflictDto> resolve(@PathVariable Long id, @RequestBody(required = false) ConflictResolutionRequest req) {
        String action = req == null ? "keep_existing" : req.action();
        String actor = req == null ? "admin" : req.actor();
        String note = req == null ? null : req.note();
        return ApiResponse.of(DataConflictDto.from(governanceService.resolveConflict(id, action, actor, note)));
    }

    @PostMapping("/athletes/merge")
    @Operation(summary = "Merge manual de atletas duplicados/homônimos (API-21)")
    public ApiResponse<Map<String, Object>> merge(@Valid @RequestBody MergeAthletesRequest req) {
        return ApiResponse.of(governanceService.mergeAthletes(req.targetPublicId(), req.sourcePublicId(), req.actor(), req.reason()));
    }
}
