package com.ufc.analytics.api.v1.controller;

import com.ufc.analytics.api.v1.dto.ApiResponse;
import com.ufc.analytics.api.v1.dto.DataConflictDto;
import com.ufc.analytics.shared.service.DataConflictService;
import com.ufc.analytics.shared.service.DataConsistencyService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/quality")
@Tag(name = "Qualidade de dados", description = "Consistência, conflitos e auditoria de dados (API-20, API-23)")
public class DataQualityController {
    private final DataConsistencyService consistencyService;
    private final DataConflictService conflictService;

    public DataQualityController(DataConsistencyService consistencyService, DataConflictService conflictService) {
        this.consistencyService = consistencyService;
        this.conflictService = conflictService;
    }

    @GetMapping("/consistency")
    @Operation(summary = "Relatório de consistência (cartel/resultados espelhados/datas)")
    public ApiResponse<Map<String, Object>> consistency() {
        return ApiResponse.of(consistencyService.report());
    }

    @GetMapping("/conflicts")
    @Operation(summary = "Lista conflitos de precedência/dedup")
    public ApiResponse<List<DataConflictDto>> conflicts(@RequestParam(required = false) String status) {
        return ApiResponse.of(conflictService.list(status).stream().map(DataConflictDto::from).toList());
    }
}
