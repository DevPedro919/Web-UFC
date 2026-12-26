package com.ufc.analytics.shared.service;

import com.ufc.analytics.api.v1.dto.FightIngestRequest;
import com.ufc.analytics.shared.domain.Athlete;
import com.ufc.analytics.shared.domain.FightRecord;
import com.ufc.analytics.shared.domain.IngestionRun;
import com.ufc.analytics.shared.repository.AthleteRepository;
import com.ufc.analytics.shared.repository.FightRecordRepository;
import com.ufc.analytics.shared.repository.IngestionRunRepository;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Ingests full career fight history (UFC, DWCS, and external promotions) with
 * deduplication and provenance tracking (API-11, API-19, API-22).
 */
@Service
public class FightIngestionService {
    private final AthleteRepository athleteRepository;
    private final FightRecordRepository fightRecordRepository;
    private final IngestionRunRepository runRepository;
    private final FightDedupeService fightDedupeService;

    public FightIngestionService(AthleteRepository athleteRepository,
                                 FightRecordRepository fightRecordRepository,
                                 IngestionRunRepository runRepository,
                                 FightDedupeService fightDedupeService) {
        this.athleteRepository = athleteRepository;
        this.fightRecordRepository = fightRecordRepository;
        this.runRepository = runRepository;
        this.fightDedupeService = fightDedupeService;
    }

    @Transactional
    public IngestionRun ingestFights(String source, List<FightIngestRequest.FightRow> rows) {
        IngestionRun run = new IngestionRun();
        run.setSource(source);
        run.setStatus("RUNNING");
        run.setTotalRead(rows == null ? 0 : rows.size());

        int created = 0;
        int skipped = 0;
        int conflicts = 0;
        Instant now = Instant.now();

        if (rows != null) {
            for (FightIngestRequest.FightRow row : rows) {
                Optional<Athlete> opt = athleteRepository.findByPublicId(row.athletePublicId().trim());
                if (opt.isEmpty()) {
                    conflicts++;
                    continue;
                }
                Athlete athlete = opt.get();
                if (fightDedupeService.existsDuplicate(athlete.getId(), row.opponentName(), row.eventDate(), row.eventName())) {
                    skipped++;
                    continue;
                }

                boolean isDwcs = Boolean.TRUE.equals(row.contenderSeries())
                        || isContenderEvent(row.eventName(), row.promotion());
                boolean isUfc = row.ufcFight() != null
                        ? row.ufcFight()
                        : (!isDwcs && isUfcEvent(row.eventName(), row.promotion()));
                String promotion = row.promotion() != null && !row.promotion().isBlank()
                        ? row.promotion().trim()
                        : (isDwcs ? "DWCS" : (isUfc ? "UFC" : null));

                FightRecord record = new FightRecord();
                record.setPublicId("fgt_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12));
                record.setAthlete(athlete);
                record.setOpponentName(row.opponentName().trim());
                record.setEventName(row.eventName().trim());
                record.setEventDate(row.eventDate());
                record.setDivision(blankToNull(row.division()));
                record.setPromotion(promotion);
                record.setResult(row.result());
                record.setMethod(row.method());
                record.setRoundEnded(row.roundEnded());
                record.setTimeEnded(blankToNull(row.timeEnded()));
                record.setIsUfcFight(isUfc);
                record.setContenderSeries(isDwcs);
                record.setTitleFight(Boolean.TRUE.equals(row.titleFight()));
                record.setInterimTitle(Boolean.TRUE.equals(row.interimTitle()));
                record.setSourceName(source);
                record.setSourceUrl(blankToNull(row.sourceUrl()));
                record.setCollectedAt(now);
                record.setValidatedAt(now);
                fightRecordRepository.save(record);
                created++;
            }
        }

        run.setCreatedCount(created);
        run.setUpdatedCount(0);
        run.setSkippedCount(skipped);
        run.setConflictCount(conflicts);
        run.setStatus(conflicts > 0 ? "PARTIAL" : "SUCCESS");
        run.setMessage(String.format("Lutas processadas: %d criadas, %d duplicadas ignoradas, %d atletas não encontrados.",
                created, skipped, conflicts));
        run.setFinishedAt(Instant.now());
        return runRepository.save(run);
    }

    public static boolean isContenderEvent(String eventName, String promotion) {
        String e = eventName == null ? "" : eventName.toLowerCase();
        String p = promotion == null ? "" : promotion.toLowerCase();
        return e.contains("contender series") || e.contains("dwcs") || p.contains("contender") || p.contains("dwcs");
    }

    public static boolean isUfcEvent(String eventName, String promotion) {
        String e = eventName == null ? "" : eventName.toLowerCase();
        String p = promotion == null ? "" : promotion.toLowerCase();
        return p.equals("ufc") || e.startsWith("ufc ") || e.contains("the ultimate fighter");
    }

    private String blankToNull(String v) {
        return (v == null || v.isBlank()) ? null : v.trim();
    }
}
