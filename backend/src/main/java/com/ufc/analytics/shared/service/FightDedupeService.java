package com.ufc.analytics.shared.service;

import com.ufc.analytics.shared.domain.FightRecord;
import com.ufc.analytics.shared.domain.FightRoundStat;
import com.ufc.analytics.shared.domain.IngestionRun;
import com.ufc.analytics.shared.repository.FightRecordRepository;
import com.ufc.analytics.shared.repository.FightRoundStatRepository;
import com.ufc.analytics.shared.repository.IngestionRunRepository;
import java.text.Normalizer;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * One canonical definition of "same fight" for the whole system.
 *
 * FightRecord is stored per athlete perspective (A vs B and B vs A are two
 * legitimate rows). A duplicate is the same athlete facing the same opponent
 * in the same bout, imported more than once with name/event/date variants
 * (accents, punctuation, event title variants, timezone date shifts, missing
 * date). Rematches against the same opponent on other dates/events are kept.
 */
@Service
public class FightDedupeService {
    private static final Logger log = LoggerFactory.getLogger(FightDedupeService.class);
    private static final Pattern UFC_NUMBER = Pattern.compile("\\bufc\\s+(\\d+)\\b");
    private static final Pattern DWCS_WEEK = Pattern.compile("(?:contender series|dwcs).*?week\\s+(\\d+)");

    private final FightRecordRepository fightRecordRepository;
    private final FightRoundStatRepository roundStatRepository;
    private final IngestionRunRepository runRepository;

    public FightDedupeService(FightRecordRepository fightRecordRepository,
                              FightRoundStatRepository roundStatRepository,
                              IngestionRunRepository runRepository) {
        this.fightRecordRepository = fightRecordRepository;
        this.roundStatRepository = roundStatRepository;
        this.runRepository = runRepository;
    }

    // ------------------------------------------------------------------ keys

    public static String normalize(String s) {
        if (s == null) return "";
        String n = Normalizer.normalize(s, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        n = n.toLowerCase(Locale.ROOT).replace("&", " and ");
        n = n.replaceAll("[^a-z0-9 ]", " ").replaceAll("\\s+", " ").trim();
        // Name suffix variants: "Junior" / "Jr." / "II" do not make a new person.
        n = n.replaceAll("\\s+(jr|junior|ii|iii|iv)$", "");
        return n;
    }

    /** Canonical event identity, ignoring headliner/subtitle variants. */
    public static String eventCore(String eventName) {
        String n = normalize(eventName);
        if (n.isBlank()) return "";
        Matcher dwcs = DWCS_WEEK.matcher(n);
        if (dwcs.find()) return "dwcs week " + dwcs.group(1);
        if (n.contains("contender series") || n.contains("dwcs")) return "dwcs " + n;
        Matcher ufc = UFC_NUMBER.matcher(n);
        if (ufc.find()) return "ufc " + ufc.group(1);
        // "UFC Fight Night: X vs Y" / "UFC Fight Night X vs Y" -> keep headliners,
        // they identify the card when the date is missing/shifted.
        n = n.replaceAll("\\b(main card|prelims|early prelims|preliminary card)\\b", " ");
        return n.replaceAll("\\s+", " ").trim();
    }

    /** Same athlete + same opponent + same bout (date/event tolerant). */
    public static boolean isDuplicate(FightRecord a, FightRecord b) {
        if (a == null || b == null || a.getAthlete() == null || b.getAthlete() == null) return false;
        if (!a.getAthlete().getId().equals(b.getAthlete().getId())) return false;
        if (isSameBout(a.getOpponentName(), a.getEventDate(), a.getEventName(),
                b.getOpponentName(), b.getEventDate(), b.getEventName())) return true;
        // Same opponent + same result close in time is one bout imported twice
        // with a wrong/shifted date or event title (seen in recent-fight chips).
        // Real rematches are almost always more than 4 months apart.
        if (!normalize(a.getOpponentName()).equals(normalize(b.getOpponentName()))
                || normalize(a.getOpponentName()).isBlank()) return false;
        boolean sameResult = a.getResult() != null && a.getResult().equals(b.getResult());
        if (!sameResult) return false;
        if (a.getEventDate() == null || b.getEventDate() == null) return true;
        long days = Math.abs(ChronoUnit.DAYS.between(a.getEventDate(), b.getEventDate()));
        return days <= 120;
    }

    public static boolean isSameBout(String opponentA, LocalDate dateA, String eventA,
                                     String opponentB, LocalDate dateB, String eventB) {
        if (!normalize(opponentA).equals(normalize(opponentB)) || normalize(opponentA).isBlank()) return false;
        String coreA = eventCore(eventA);
        String coreB = eventCore(eventB);
        boolean sameEvent = !coreA.isBlank() && coreA.equals(coreB);
        if (dateA != null && dateB != null) {
            long days = Math.abs(ChronoUnit.DAYS.between(dateA, dateB));
            if (days == 0) return true;               // same opponent, same day
            if (days <= 1 && (sameEvent || coreA.isBlank() || coreB.isBlank())) return true; // timezone shift
            return sameEvent && days <= 7;             // same named card, date variant
        }
        // A missing date only matches on a positively identified same event.
        return sameEvent;
    }

    /** Prevention check used by every fight importer before inserting. */
    @Transactional(readOnly = true)
    public boolean existsDuplicate(Long athleteId, String opponentName, LocalDate eventDate, String eventName) {
        if (athleteId == null || opponentName == null || opponentName.isBlank()) return false;
        for (FightRecord existing : fightRecordRepository.findByAthleteId(athleteId)) {
            if (isSameBout(opponentName, eventDate, eventName,
                    existing.getOpponentName(), existing.getEventDate(), existing.getEventName())) {
                return true;
            }
        }
        return false;
    }

    /** Read-side safety net: collapse duplicates, keeping the most complete row. */
    public static List<FightRecord> dedupeList(List<FightRecord> fights) {
        List<List<FightRecord>> clusters = cluster(fights);
        List<FightRecord> out = new ArrayList<>();
        for (List<FightRecord> cluster : clusters) {
            out.add(cluster.stream().max(Comparator.comparingInt(FightDedupeService::completeness)).orElseThrow());
        }
        // Preserve the caller's ordering (usually most recent first).
        Map<Long, Integer> order = new HashMap<>();
        for (int i = 0; i < fights.size(); i++) order.putIfAbsent(fights.get(i).getId(), i);
        out.sort(Comparator.comparingInt(f -> order.getOrDefault(f.getId(), Integer.MAX_VALUE)));
        return out;
    }

    static List<List<FightRecord>> cluster(List<FightRecord> fights) {
        Map<String, List<FightRecord>> byAthleteOpponent = new LinkedHashMap<>();
        for (FightRecord f : fights) {
            if (f.getAthlete() == null) continue;
            String key = f.getAthlete().getId() + "|" + normalize(f.getOpponentName());
            byAthleteOpponent.computeIfAbsent(key, k -> new ArrayList<>()).add(f);
        }
        List<List<FightRecord>> clusters = new ArrayList<>();
        for (List<FightRecord> group : byAthleteOpponent.values()) {
            List<List<FightRecord>> local = new ArrayList<>();
            for (FightRecord f : group) {
                List<FightRecord> home = null;
                for (List<FightRecord> cluster : local) {
                    if (cluster.stream().anyMatch(other -> isDuplicate(f, other))) { home = cluster; break; }
                }
                if (home == null) { home = new ArrayList<>(); local.add(home); }
                home.add(f);
            }
            clusters.addAll(local);
        }
        return clusters;
    }

    // --------------------------------------------------------------- cleanup

    /**
     * Merge every duplicate cluster in the database into its most complete
     * record (round stats are preserved/reassigned), then delete the copies.
     */
    @Transactional
    public IngestionRun dedupeAll(boolean dryRun) {
        List<FightRecord> all = fightRecordRepository.findAll();
        List<List<FightRecord>> clusters = cluster(all);
        List<List<FightRecord>> dupClusters = clusters.stream().filter(c -> c.size() > 1).toList();

        Set<Long> athletesAffected = new HashSet<>();
        int removed = 0;
        int fieldsMerged = 0;
        List<String> examples = new ArrayList<>();

        // Round stats decide the keeper and must survive the merge.
        Map<Long, List<FightRoundStat>> statsByFight = new HashMap<>();
        if (!dupClusters.isEmpty()) {
            List<Long> dupIds = dupClusters.stream().flatMap(List::stream).map(FightRecord::getId).toList();
            for (FightRoundStat s : roundStatRepository.findByFightRecordIdIn(dupIds)) {
                statsByFight.computeIfAbsent(s.getFightRecord().getId(), k -> new ArrayList<>()).add(s);
            }
        }

        for (List<FightRecord> cluster : dupClusters) {
            FightRecord keeper = cluster.stream()
                    .max(Comparator
                            .comparingInt((FightRecord f) -> statsByFight.getOrDefault(f.getId(), List.of()).size() > 0 ? 1000 : 0)
                            .thenComparingInt(FightDedupeService::completeness)
                            .thenComparingInt(FightDedupeService::sourceRank))
                    .orElseThrow();
            athletesAffected.add(keeper.getAthlete().getId());
            if (examples.size() < 10) {
                examples.add(keeper.getAthlete().getName() + " vs " + keeper.getOpponentName()
                        + " (" + keeper.getEventDate() + ") x" + cluster.size());
            }
            Set<Integer> keeperRounds = new HashSet<>();
            for (FightRoundStat s : statsByFight.getOrDefault(keeper.getId(), List.of())) {
                keeperRounds.add(s.getRoundNumber());
            }
            for (FightRecord dup : cluster) {
                if (dup.getId().equals(keeper.getId())) continue;
                fieldsMerged += mergeMissingFields(keeper, dup);
                removed++;
                if (!dryRun) {
                    for (FightRoundStat s : statsByFight.getOrDefault(dup.getId(), List.of())) {
                        if (keeperRounds.add(s.getRoundNumber())) {
                            s.setFightRecord(keeper);
                            roundStatRepository.save(s);
                        } else {
                            roundStatRepository.delete(s);
                        }
                    }
                    fightRecordRepository.delete(dup);
                }
            }
            if (!dryRun) fightRecordRepository.save(keeper);
        }

        IngestionRun run = new IngestionRun();
        run.setSource("fight-dedupe");
        run.setTotalRead(all.size());
        run.setCreatedCount(0);
        run.setUpdatedCount(dryRun ? 0 : dupClusters.size());
        run.setSkippedCount(0);
        run.setConflictCount(removed);
        run.setStatus("SUCCESS");
        run.setMessage(String.format(
                "%s%d lutas verificadas, %d grupos duplicados (%d lutadores), %d cópias %s, %d campos completados no merge.%s",
                dryRun ? "[simulação] " : "", all.size(), dupClusters.size(), athletesAffected.size(),
                removed, dryRun ? "seriam removidas" : "removidas", fieldsMerged,
                examples.isEmpty() ? "" : " Ex.: " + String.join("; ", examples)));
        run.setFinishedAt(Instant.now());
        log.info("Fight dedupe{}: {}", dryRun ? " (dry-run)" : "", run.getMessage());
        return dryRun ? run : runRepository.save(run);
    }

    private int mergeMissingFields(FightRecord keeper, FightRecord dup) {
        int merged = 0;
        if (keeper.getEventName() == null && dup.getEventName() != null) { keeper.setEventName(dup.getEventName()); merged++; }
        if (keeper.getEventDate() == null && dup.getEventDate() != null) { keeper.setEventDate(dup.getEventDate()); merged++; }
        if (keeper.getDivision() == null && dup.getDivision() != null) { keeper.setDivision(dup.getDivision()); merged++; }
        if (keeper.getMethod() == null && dup.getMethod() != null) { keeper.setMethod(dup.getMethod()); merged++; }
        if (keeper.getRoundEnded() == null && dup.getRoundEnded() != null) { keeper.setRoundEnded(dup.getRoundEnded()); merged++; }
        if (keeper.getTimeEnded() == null && dup.getTimeEnded() != null) { keeper.setTimeEnded(dup.getTimeEnded()); merged++; }
        if (keeper.getPromotion() == null && dup.getPromotion() != null) { keeper.setPromotion(dup.getPromotion()); merged++; }
        if (keeper.getIsUfcFight() == null && dup.getIsUfcFight() != null) { keeper.setIsUfcFight(dup.getIsUfcFight()); merged++; }
        if (keeper.getContenderSeries() == null && dup.getContenderSeries() != null) { keeper.setContenderSeries(dup.getContenderSeries()); merged++; }
        if (!Boolean.TRUE.equals(keeper.getTitleFight()) && Boolean.TRUE.equals(dup.getTitleFight())) { keeper.setTitleFight(true); merged++; }
        if (!Boolean.TRUE.equals(keeper.getInterimTitle()) && Boolean.TRUE.equals(dup.getInterimTitle())) { keeper.setInterimTitle(true); merged++; }
        if (keeper.getSourceUrl() == null && dup.getSourceUrl() != null) { keeper.setSourceUrl(dup.getSourceUrl()); merged++; }
        return merged;
    }

    static int completeness(FightRecord f) {
        int score = 0;
        if (f.getEventName() != null) score += 2;
        if (f.getEventDate() != null) score += 2;
        if (f.getDivision() != null) score++;
        if (f.getMethod() != null) score += 2;
        if (f.getRoundEnded() != null) score++;
        if (f.getTimeEnded() != null) score++;
        if (f.getPromotion() != null) score++;
        if (f.getIsUfcFight() != null) score++;
        if (f.getSourceUrl() != null) score++;
        if (Boolean.TRUE.equals(f.getTitleFight())) score++;
        return score;
    }

    private static int sourceRank(FightRecord f) {
        String s = f.getSourceName() == null ? "" : f.getSourceName().toLowerCase(Locale.ROOT);
        if (s.contains("haddad")) return 40;      // canonical FightLab import (round stats)
        if (s.contains("ufcstats")) return 30;
        if (s.contains("espn")) return 20;
        if (s.contains("dwcs")) return 15;
        return 10;
    }
}
