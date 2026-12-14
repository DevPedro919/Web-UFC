package com.ufc.analytics.api.v1.controller;

import com.ufc.analytics.api.v1.dto.ApiResponse;
import com.ufc.analytics.modules.cardcreator.repository.UserEventCardRepository;
import com.ufc.analytics.shared.domain.IngestionRun;
import com.ufc.analytics.shared.repository.AthleteRepository;
import com.ufc.analytics.shared.repository.DataConflictRepository;
import com.ufc.analytics.shared.repository.FightRecordRepository;
import com.ufc.analytics.shared.repository.IngestionRunRepository;
import com.ufc.analytics.shared.repository.RealEventRepository;
import com.ufc.analytics.shared.service.DatabaseBackupService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.lang.management.ManagementFactory;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/ops")
@Tag(name = "Operação e Backup", description = "Observabilidade, métricas, alertas de coleta e backup/restauração (API-37, API-38)")
public class OpsController {
    private final AthleteRepository athleteRepository;
    private final FightRecordRepository fightRecordRepository;
    private final RealEventRepository realEventRepository;
    private final UserEventCardRepository cardRepository;
    private final IngestionRunRepository runRepository;
    private final DataConflictRepository conflictRepository;
    private final DatabaseBackupService backupService;

    public OpsController(AthleteRepository athleteRepository,
                         FightRecordRepository fightRecordRepository,
                         RealEventRepository realEventRepository,
                         UserEventCardRepository cardRepository,
                         IngestionRunRepository runRepository,
                         DataConflictRepository conflictRepository,
                         DatabaseBackupService backupService) {
        this.athleteRepository = athleteRepository;
        this.fightRecordRepository = fightRecordRepository;
        this.realEventRepository = realEventRepository;
        this.cardRepository = cardRepository;
        this.runRepository = runRepository;
        this.conflictRepository = conflictRepository;
        this.backupService = backupService;
    }

    @GetMapping("/health")
    @Operation(summary = "Saúde detalhada e métricas operacionais da API (API-37)")
    public ApiResponse<Map<String, Object>> health() {
        Runtime rt = Runtime.getRuntime();
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("status", "UP");
        out.put("timestamp", Instant.now().toString());
        out.put("uptimeSeconds", ManagementFactory.getRuntimeMXBean().getUptime() / 1000);
        out.put("memoryUsedMb", (rt.totalMemory() - rt.freeMemory()) / (1024 * 1024));
        out.put("athletes", athleteRepository.count());
        out.put("fightRecords", fightRecordRepository.count());
        out.put("realEvents", realEventRepository.count());
        out.put("userCards", cardRepository.count());
        out.put("openConflicts", conflictRepository.findByStatusOrderByCreatedAtDesc("OPEN").size());
        return ApiResponse.of(out);
    }

    @GetMapping("/alerts")
    @Operation(summary = "Alertas de falhas de coleta e conflitos abertos (API-37)")
    public ApiResponse<Map<String, Object>> alerts() {
        List<IngestionRun> recent = runRepository.findTop20ByOrderByStartedAtDesc();
        List<Map<String, Object>> failedRuns = recent.stream()
                .filter(r -> "FAILED".equalsIgnoreCase(r.getStatus()) || "PARTIAL".equalsIgnoreCase(r.getStatus()))
                .map(r -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("id", r.getId());
                    m.put("source", r.getSource());
                    m.put("status", r.getStatus());
                    m.put("startedAt", r.getStartedAt());
                    m.put("message", r.getMessage());
                    return m;
                }).toList();
        int openConflicts = conflictRepository.findByStatusOrderByCreatedAtDesc("OPEN").size();

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("alertLevel", failedRuns.isEmpty() && openConflicts == 0 ? "OK" : "WARNING");
        out.put("failedOrPartialRunsCount", failedRuns.size());
        out.put("openConflictsCount", openConflicts);
        out.put("failedOrPartialRuns", failedRuns);
        return ApiResponse.of(out);
    }

    @PostMapping("/backup")
    @Operation(summary = "Gera backup completo do banco de dados (API-38)")
    public ApiResponse<Map<String, Object>> backup(@RequestParam(required = false) String dir) {
        return ApiResponse.of(backupService.createBackup(dir));
    }

    @PostMapping("/backup/verify-restore")
    @Operation(summary = "Testa restauração de um backup em banco isolado (API-38)")
    public ApiResponse<Map<String, Object>> verifyRestore(@RequestParam String filePath) {
        return ApiResponse.of(backupService.verifyRestore(filePath));
    }
}
