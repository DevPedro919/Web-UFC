package com.ufc.analytics.shared.service;

import com.ufc.analytics.shared.domain.Athlete;
import com.ufc.analytics.shared.domain.IngestionRun;
import com.ufc.analytics.shared.domain.UpcomingFight;
import com.ufc.analytics.shared.domain.enums.AthleteStatus;
import com.ufc.analytics.shared.repository.AthleteRepository;
import com.ufc.analytics.shared.repository.FightRecordRepository;
import com.ufc.analytics.shared.repository.IngestionRunRepository;
import com.ufc.analytics.shared.repository.UpcomingFightRepository;
import java.text.Normalizer;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Reclassifica o status dos lutadores conforme atividade e vínculo com o UFC:
 *  - ACTIVE: campeão, ranqueado, com luta futura marcada ou lutou no UFC nos últimos 2 anos.
 *  - RELEASED (demitido / não contratado): sem ranking, sem luta futura e última luta
 *    no UFC entre 2 e 3 anos atrás.
 *  - INACTIVE: última luta no UFC há mais de 3 anos (ou nenhuma luta no UFC registrada).
 *  - RETIRED é preservado. Correções manuais de status (override) são respeitadas.
 */
@Service
public class RosterStatusService {
    private static final Logger log = LoggerFactory.getLogger(RosterStatusService.class);

    private final AthleteRepository athleteRepository;
    private final FightRecordRepository fightRecordRepository;
    private final UpcomingFightRepository upcomingFightRepository;
    private final IngestionRunRepository runRepository;
    private final AuditService auditService;

    public RosterStatusService(AthleteRepository athleteRepository,
                               FightRecordRepository fightRecordRepository,
                               UpcomingFightRepository upcomingFightRepository,
                               IngestionRunRepository runRepository,
                               AuditService auditService) {
        this.athleteRepository = athleteRepository;
        this.fightRecordRepository = fightRecordRepository;
        this.upcomingFightRepository = upcomingFightRepository;
        this.runRepository = runRepository;
        this.auditService = auditService;
    }

    @Transactional
    public IngestionRun refreshRosterStatus(boolean dryRun) {
        LocalDate today = LocalDate.now();
        LocalDate twoYearsAgo = today.minusYears(2);
        LocalDate threeYearsAgo = today.minusYears(3);

        Map<Long, LocalDate> lastUfcFight = new HashMap<>();
        for (Object[] row : fightRecordRepository.findLatestUfcFightDates()) {
            if (row[0] instanceof Number id && row[1] instanceof LocalDate date) {
                lastUfcFight.put(id.longValue(), date);
            }
        }

        Set<String> upcomingNames = new HashSet<>();
        for (UpcomingFight f : upcomingFightRepository.findByEventDateGreaterThanEqualOrderByEventDateAscBoutOrderAsc(today.minusDays(1))) {
            upcomingNames.add(normalize(f.getFighterAName()));
            upcomingNames.add(normalize(f.getFighterBName()));
        }

        List<Athlete> all = athleteRepository.findAll();
        int active = 0, released = 0, inactive = 0, retired = 0, changed = 0, skippedOverride = 0;
        List<String> examples = new ArrayList<>();

        for (Athlete a : all) {
            if (a.getStatus() == AthleteStatus.RETIRED) { retired++; continue; }
            if (auditService.isOverridden("Athlete", a.getPublicId(), "status")) { skippedOverride++; continue; }

            LocalDate last = lastUfcFight.get(a.getId());
            boolean contractedEvidence = Boolean.TRUE.equals(a.getChampion())
                    || a.getRankingPosition() != null
                    || upcomingNames.contains(normalize(a.getName()));

            AthleteStatus target;
            if (contractedEvidence || (last != null && !last.isBefore(twoYearsAgo))) {
                target = AthleteStatus.ACTIVE;
            } else if (last != null && !last.isBefore(threeYearsAgo)) {
                target = AthleteStatus.RELEASED;
            } else {
                target = AthleteStatus.INACTIVE;
            }

            switch (target) {
                case ACTIVE -> active++;
                case RELEASED -> released++;
                case INACTIVE -> inactive++;
                default -> { }
            }

            if (a.getStatus() != target) {
                changed++;
                if (examples.size() < 10 && target != AthleteStatus.ACTIVE) {
                    examples.add(a.getName() + " -> " + target + (last == null ? " (sem luta UFC)" : " (última " + last + ")"));
                }
                if (!dryRun) {
                    AthleteStatus old = a.getStatus();
                    a.setStatus(target);
                    athleteRepository.save(a);
                    auditService.recordChange("Athlete", a.getPublicId(), "status",
                            old == null ? null : old.name(), target.name(), "reclassificação de roster", "ingestion", false);
                }
            }
        }

        IngestionRun run = new IngestionRun();
        run.setSource("roster-status");
        run.setTotalRead(all.size());
        run.setCreatedCount(0);
        run.setUpdatedCount(dryRun ? 0 : changed);
        run.setSkippedCount(skippedOverride);
        run.setConflictCount(0);
        run.setStatus("SUCCESS");
        run.setMessage(String.format(
                "%s%d lutadores verificados: %d ativos, %d demitidos/não contratados, %d inativos (+3 anos), %d aposentados. %d status %s.%s",
                dryRun ? "[simulação] " : "", all.size(), active, released, inactive, retired,
                changed, dryRun ? "seriam alterados" : "alterados",
                examples.isEmpty() ? "" : " Ex.: " + String.join("; ", examples)));
        run.setFinishedAt(Instant.now());
        log.info("Roster status{}: {}", dryRun ? " (dry-run)" : "", run.getMessage());
        return dryRun ? run : runRepository.save(run);
    }

    private static String normalize(String name) {
        if (name == null) return "";
        return Normalizer.normalize(name, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .toLowerCase()
                .replaceAll("[^a-z0-9 ]", " ")
                .replaceAll("\\s+", " ")
                .trim();
    }
}
