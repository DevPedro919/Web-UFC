package com.ufc.analytics.shared.service;

import com.ufc.analytics.shared.domain.IngestionRun;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

@Component
public class IngestionScheduler {
    private static final Logger log = LoggerFactory.getLogger(IngestionScheduler.class);
    private final IngestionService ingestionService;
    private final RestTemplate restTemplate = new RestTemplate();
    private final String sourceUrl;
    private final String sourceName;
    private final boolean enabled;

    public IngestionScheduler(IngestionService ingestionService,
                              @Value("${app.ingestion.source-url:}") String sourceUrl,
                              @Value("${app.ingestion.source-name:external-json}") String sourceName,
                              @Value("${app.ingestion.enabled:false}") boolean enabled) {
        this.ingestionService = ingestionService;
        this.sourceUrl = sourceUrl;
        this.sourceName = sourceName;
        this.enabled = enabled;
    }

    @Scheduled(cron = "${app.ingestion.cron:0 0 6 * * *}")
    public void scheduledSync() {
        sync();
    }

    public IngestionRun sync() {
        if (!enabled || sourceUrl == null || sourceUrl.isBlank()) {
            return ingestionService.recordNoopRun("scheduler", "nenhum conector externo configurado (defina app.ingestion.enabled=true e app.ingestion.source-url)");
        }
        try {
            ResponseEntity<List<Map<String, Object>>> resp = restTemplate.exchange(
                    sourceUrl, HttpMethod.GET, null, new ParameterizedTypeReference<List<Map<String, Object>>>() {});
            List<Map<String, Object>> body = resp.getBody() == null ? List.of() : resp.getBody();
            List<IngestionService.AthleteIngestRow> rows = body.stream().map(this::toRow).toList();
            IngestionRun run = ingestionService.ingestAthletes(sourceName, rows);
            log.info("Ingestion sync: {} rows status={}", rows.size(), run.getStatus());
            return run;
        } catch (Exception e) {
            log.warn("Ingestion sync failed: {}", e.toString());
            return ingestionService.recordNoopRun(sourceName, "falha ao sincronizar: " + e.getMessage());
        }
    }

    private IngestionService.AthleteIngestRow toRow(Map<String, Object> m) {
        String status = str(m.get("status"));
        com.ufc.analytics.shared.domain.enums.AthleteStatus st = null;
        if (status != null && !status.isBlank()) {
            try { st = com.ufc.analytics.shared.domain.enums.AthleteStatus.valueOf(status.trim().toUpperCase()); } catch (Exception ignored) {}
        }
        return new IngestionService.AthleteIngestRow(str(m.get("name")), str(m.get("nickname")), str(m.get("nationality")),
                str(m.get("division")), str(m.get("stance")), st, str(m.get("sourceUrl")));
    }

    private String str(Object o) { return o == null ? null : String.valueOf(o); }
}
