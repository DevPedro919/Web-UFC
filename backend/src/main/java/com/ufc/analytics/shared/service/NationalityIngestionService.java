package com.ufc.analytics.shared.service;

import com.ufc.analytics.api.v1.dto.NationalityIngestRequest;
import com.ufc.analytics.shared.domain.Athlete;
import com.ufc.analytics.shared.domain.IngestionRun;
import com.ufc.analytics.shared.repository.AthleteRepository;
import com.ufc.analytics.shared.repository.IngestionRunRepository;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Batch enrichment for athlete nationality and birthplace (respects API-24 manual overrides).
 */
@Service
public class NationalityIngestionService {
    private final AthleteRepository athleteRepository;
    private final IngestionRunRepository runRepository;
    private final AuditService auditService;

    public NationalityIngestionService(AthleteRepository athleteRepository,
                                       IngestionRunRepository runRepository,
                                       AuditService auditService) {
        this.athleteRepository = athleteRepository;
        this.runRepository = runRepository;
        this.auditService = auditService;
    }

    @Transactional
    public IngestionRun ingestNationalities(String source, List<NationalityIngestRequest.NationalityRow> rows) {
        IngestionRun run = new IngestionRun();
        run.setSource(source);
        run.setStatus("RUNNING");
        run.setTotalRead(rows == null ? 0 : rows.size());

        int updated = 0;
        int skipped = 0;
        int conflicts = 0;
        Instant now = Instant.now();

        if (rows != null) {
            for (NationalityIngestRequest.NationalityRow row : rows) {
                Optional<Athlete> opt = athleteRepository.findByPublicId(row.athletePublicId().trim());
                if (opt.isEmpty()) {
                    conflicts++;
                    continue;
                }
                Athlete a = opt.get();
                if (auditService.isOverridden("Athlete", a.getPublicId(), "nationality")) {
                    skipped++;
                    continue;
                }
                String nat = row.nationality().trim();
                boolean changed = false;
                if (!nat.equals(a.getNationality())) {
                    String oldNat = a.getNationality();
                    a.setNationality(nat);
                    auditService.recordChange("Athlete", a.getPublicId(), "nationality", oldNat, nat,
                            "enriquecimento de nacionalidade (" + source + ")", "ingestion", false);
                    changed = true;
                }
                if (row.birthplace() != null && !row.birthplace().isBlank() && (a.getBirthplace() == null || a.getBirthplace().isBlank())) {
                    a.setBirthplace(row.birthplace().trim());
                    changed = true;
                }
                if (changed) {
                    a.setUpdatedAt(now);
                    athleteRepository.save(a);
                    updated++;
                } else {
                    skipped++;
                }
            }
        }

        run.setCreatedCount(0);
        run.setUpdatedCount(updated);
        run.setSkippedCount(skipped);
        run.setConflictCount(conflicts);
        run.setStatus(conflicts > 0 ? "PARTIAL" : "SUCCESS");
        run.setMessage(String.format("Nacionalidades processadas: %d atualizadas, %d ignoradas, %d atletas não encontrados.",
                updated, skipped, conflicts));
        run.setFinishedAt(Instant.now());
        return runRepository.save(run);
    }
}
