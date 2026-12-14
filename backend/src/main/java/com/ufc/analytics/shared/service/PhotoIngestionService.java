package com.ufc.analytics.shared.service;

import com.ufc.analytics.api.v1.dto.PhotoIngestRequest;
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
 * Batch photo ingestion enforcing API-25 (license required) and API-24 (respect manual overrides).
 */
@Service
public class PhotoIngestionService {
    private final AthleteRepository athleteRepository;
    private final IngestionRunRepository runRepository;
    private final AuditService auditService;

    public PhotoIngestionService(AthleteRepository athleteRepository,
                                 IngestionRunRepository runRepository,
                                 AuditService auditService) {
        this.athleteRepository = athleteRepository;
        this.runRepository = runRepository;
        this.auditService = auditService;
    }

    @Transactional
    public IngestionRun ingestPhotos(String source, List<PhotoIngestRequest.PhotoRow> rows) {
        IngestionRun run = new IngestionRun();
        run.setSource(source);
        run.setStatus("RUNNING");
        run.setTotalRead(rows == null ? 0 : rows.size());

        int updated = 0;
        int skipped = 0;
        int conflicts = 0;
        Instant now = Instant.now();

        if (rows != null) {
            for (PhotoIngestRequest.PhotoRow row : rows) {
                Optional<Athlete> opt = athleteRepository.findByPublicId(row.athletePublicId().trim());
                if (opt.isEmpty()) {
                    conflicts++;
                    continue;
                }
                Athlete a = opt.get();
                if (auditService.isOverridden("Athlete", a.getPublicId(), "photoUrl")
                        || auditService.isOverridden("Athlete", a.getPublicId(), "photoLicense")) {
                    skipped++;
                    continue;
                }
                String url = row.photoUrl().trim();
                String license = row.photoLicense().trim();
                if (url.equals(a.getPhotoUrl()) && license.equals(a.getPhotoLicense())) {
                    skipped++;
                    continue;
                }
                String oldUrl = a.getPhotoUrl();
                a.setPhotoUrl(url);
                a.setPhotoLicense(license);
                a.setUpdatedAt(now);
                athleteRepository.save(a);
                auditService.recordChange("Athlete", a.getPublicId(), "photoUrl", oldUrl, url,
                        "ingestão de mídia licenciada (" + source + ")", "ingestion", false);
                updated++;
            }
        }

        run.setCreatedCount(0);
        run.setUpdatedCount(updated);
        run.setSkippedCount(skipped);
        run.setConflictCount(conflicts);
        run.setStatus(conflicts > 0 ? "PARTIAL" : "SUCCESS");
        run.setMessage(String.format("Fotos processadas: %d atualizadas, %d ignoradas, %d atletas não encontrados.",
                updated, skipped, conflicts));
        run.setFinishedAt(Instant.now());
        return runRepository.save(run);
    }
}
