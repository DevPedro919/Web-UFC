package com.ufc.analytics.shared.service;

import com.ufc.analytics.api.v1.dto.DtoMapper;
import com.ufc.analytics.api.v1.dto.ValenceDto;
import com.ufc.analytics.shared.domain.Athlete;
import com.ufc.analytics.shared.domain.AthleteCareerStat;
import com.ufc.analytics.shared.domain.AthleteValence;
import com.ufc.analytics.shared.domain.FightRecord;
import com.ufc.analytics.shared.domain.enums.FightMethod;
import com.ufc.analytics.shared.domain.enums.FightResult;
import com.ufc.analytics.shared.domain.enums.ValenceLevelConfidence;
import com.ufc.analytics.shared.exception.ResourceNotFoundException;
import com.ufc.analytics.shared.repository.AthleteCareerStatRepository;
import com.ufc.analytics.shared.repository.AthleteRepository;
import com.ufc.analytics.shared.repository.AthleteValenceRepository;
import com.ufc.analytics.shared.repository.FightRecordRepository;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Deterministic division-percentile valence engine (RN-01..RN-04).
 * Missing stats never become 0 or high scores; low-evidence fighters are flagged LOW/unavailable.
 */
@Service
public class ValenceCalculationService {
    public static final String METHODOLOGY_VERSION = "v4.0-ufc-floor-elite";
    public static final String MODEL_VERSION = "deterministic-stats-v3";

    private final AthleteRepository athleteRepository;
    private final AthleteCareerStatRepository careerStatRepository;
    private final FightRecordRepository fightRecordRepository;
    private final AthleteValenceRepository valenceRepository;

    public ValenceCalculationService(AthleteRepository athleteRepository,
                                     AthleteCareerStatRepository careerStatRepository,
                                     FightRecordRepository fightRecordRepository,
                                     AthleteValenceRepository valenceRepository) {
        this.athleteRepository = athleteRepository;
        this.careerStatRepository = careerStatRepository;
        this.fightRecordRepository = fightRecordRepository;
        this.valenceRepository = valenceRepository;
    }

    @Transactional
    public ValenceDto getOrCalculate(String athletePublicId) {
        return valenceRepository.findTopByAthletePublicIdOrderByCalculatedAtDesc(athletePublicId)
                .filter(v -> METHODOLOGY_VERSION.equals(v.getMethodologyVersion()))
                .map(DtoMapper::toDto)
                .orElseGet(() -> recalculate(athletePublicId));
    }

    @Transactional
    public ValenceDto recalculate(String athletePublicId) {
        Athlete athlete = athleteRepository.findByPublicId(athletePublicId)
                .orElseThrow(() -> new ResourceNotFoundException("Atleta não encontrado: " + athletePublicId));
        DivisionPool pool = buildDivisionPool();
        AthleteCareerStat stats = careerStatRepository.findByAthletePublicId(athletePublicId).orElse(null);
        List<FightRecord> fights = fightRecordRepository.findByAthletePublicIdOrderByEventDateDesc(
                athletePublicId, PageRequest.of(0, 50));
        AthleteValence saved = calculateAndSave(athlete, stats, fights, pool, Instant.now());
        return DtoMapper.toDto(saved);
    }

    @Transactional
    public Map<String, Object> recalculateAll() {
        DivisionPool pool = buildDivisionPool();
        Map<Long, AthleteCareerStat> statsByAthlete = new HashMap<>();
        for (AthleteCareerStat s : careerStatRepository.findAll()) {
            if (s.getAthlete() != null) statsByAthlete.put(s.getAthlete().getId(), s);
        }
        Map<Long, List<FightRecord>> fightsByAthlete = new HashMap<>();
        for (FightRecord f : fightRecordRepository.findAll()) {
            if (f.getAthlete() != null) {
                fightsByAthlete.computeIfAbsent(f.getAthlete().getId(), k -> new ArrayList<>()).add(f);
            }
        }

        List<Athlete> all = athleteRepository.findAll();
        Instant now = Instant.now();
        int calculated = 0;
        int highConf = 0;
        int medConf = 0;
        int lowConf = 0;
        List<AthleteValence> batch = new ArrayList<>();

        for (Athlete a : all) {
            AthleteCareerStat st = statsByAthlete.get(a.getId());
            List<FightRecord> fl = fightsByAthlete.getOrDefault(a.getId(), List.of());
            AthleteValence v = buildValenceEntity(a, st, fl, pool, now);
            batch.add(v);
            calculated++;
            if (v.getConfidence() == ValenceLevelConfidence.HIGH) highConf++;
            else if (v.getConfidence() == ValenceLevelConfidence.MEDIUM) medConf++;
            else lowConf++;

            if (batch.size() >= 300) {
                valenceRepository.saveAll(batch);
                batch.clear();
            }
        }
        if (!batch.isEmpty()) valenceRepository.saveAll(batch);

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("methodologyVersion", METHODOLOGY_VERSION);
        out.put("totalCalculated", calculated);
        out.put("highConfidence", highConf);
        out.put("mediumConfidence", medConf);
        out.put("lowConfidence", lowConf);
        return out;
    }

    private AthleteValence calculateAndSave(Athlete a, AthleteCareerStat st, List<FightRecord> fights,
                                            DivisionPool pool, Instant now) {
        AthleteValence v = buildValenceEntity(a, st, fights, pool, now);
        return valenceRepository.save(v);
    }

    private AthleteValence buildValenceEntity(Athlete a, AthleteCareerStat st, List<FightRecord> fights,
                                            DivisionPool pool, Instant now) {
        int observedStats = countObservedStats(st);
        int fightCount = fights.size();
        ValenceLevelConfidence confidence = resolveConfidence(observedStats, fightCount);

        AthleteValence v = new AthleteValence();
        v.setAthlete(a);
        v.setConfidence(confidence);
        v.setMethodologyVersion(METHODOLOGY_VERSION);
        v.setModelVersion(MODEL_VERSION);
        v.setCalculatedAt(now);

        if (observedStats == 0 && fightCount == 0) {
            // RN-03: without data, valences remain null (unavailable), never invented
            v.setNotes("Valências indisponíveis: atleta sem estatísticas técnicas nem histórico de lutas.");
            return v;
        }

        String div = a.getDivision();
        double slpmPct = pool.percentile(div, "sigStrikesPerMin", val(st != null ? st.getSigStrikesPerMin() : null));
        double strAcc = pct0to100(st != null ? st.getStrikingAccuracy() : null, 45.0);
        double strDef = pct0to100(st != null ? st.getStrikingDefense() : null, 52.0);
        double sapmInvPct = 100.0 - pool.percentile(div, "strikesAbsorbedPerMin", val(st != null ? st.getStrikesAbsorbedPerMin() : null));
        double td15Pct = pool.percentile(div, "takedownsPer15", val(st != null ? st.getTakedownsPer15() : null));
        double tdAcc = pct0to100(st != null ? st.getTakedownAccuracy() : null, 38.0);
        double tdDef = pct0to100(st != null ? st.getTakedownDefense() : null, 60.0);
        double sub15Pct = pool.percentile(div, "submissionsPer15", val(st != null ? st.getSubmissionsPer15() : null));
        double kd15Pct = pool.percentile(div, "knockdownsPer15", val(st != null ? st.getKnockdownsPer15() : null));
        double ctrlPct = pool.percentile(div, "controlPerFight", val(st != null ? st.getControlPerFight() : null));
        double timePct = pool.percentile(div, "avgFightTimeMin", val(st != null ? st.getAvgFightTimeMin() : null));

        long wins = fights.stream().filter(f -> f.getResult() == FightResult.WIN).count();
        long koWins = fights.stream().filter(f -> f.getResult() == FightResult.WIN
                && (f.getMethod() == FightMethod.KNOCKOUT || f.getMethod() == FightMethod.TECHNICAL_KNOCKOUT)).count();
        long subWins = fights.stream().filter(f -> f.getResult() == FightResult.WIN
                && f.getMethod() == FightMethod.SUBMISSION).count();
        long decWins = fights.stream().filter(f -> f.getResult() == FightResult.WIN
                && (f.getMethod() == FightMethod.DECISION_UNANIMOUS
                || f.getMethod() == FightMethod.DECISION_SPLIT
                || f.getMethod() == FightMethod.DECISION_MAJORITY)).count();

        double koRate = wins > 0 ? (koWins * 100.0 / wins) : 30.0;
        double subRate = wins > 0 ? (subWins * 100.0 / wins) : 20.0;
        double decRate = wins > 0 ? (decWins * 100.0 / wins) : 40.0;

        String style = (a.getFightingStyle() == null ? "" : a.getFightingStyle()).toLowerCase(Locale.ROOT);
        boolean boxStyle = style.contains("box");
        boolean muayStyle = style.contains("muay") || style.contains("kickbox");
        boolean wrStyle = style.contains("wrestl") || style.contains("sambo") || style.contains("jud");
        boolean bjjStyle = style.contains("jiu") || style.contains("bjj") || style.contains("grappl");

        // v3: elite curve — top-of-division specialists must read 90+, not compressed averages.
        double boxing = 0.34 * elite(slpmPct) + 0.26 * elite(strAcc * 1.55) + 0.18 * elite(strDef * 1.45) + 0.22 * elite(koRate);
        double muayThai = 0.30 * elite(slpmPct) + 0.28 * elite(kd15Pct) + 0.20 * elite(strAcc * 1.55) + 0.12 * elite(koRate) + 0.10 * elite(sapmInvPct);
        double wrestling = 0.36 * elite(td15Pct) + 0.26 * elite(ctrlPct) + 0.20 * elite(tdAcc * 1.9) + 0.18 * elite(tdDef * 1.35);
        double jiuJitsu = 0.44 * elite(sub15Pct) + 0.32 * elite(subRate) + 0.24 * elite(ctrlPct);

        v.setBoxing(clampInt(ufcScale(specialist(boxing, boxStyle))));
        v.setMuayThai(clampInt(ufcScale(specialist(muayThai, muayStyle))));
        v.setWrestling(clampInt(ufcScale(specialist(wrestling, wrStyle))));
        v.setJiuJitsu(clampInt(ufcScale(specialist(jiuJitsu, bjjStyle))));
        v.setTakedownDefense(clampInt(ufcScale(elite(0.78 * tdDef * 1.25 + 0.22 * sapmInvPct))));
        v.setStamina(clampInt(ufcScale(0.45 * elite(timePct) + 0.30 * elite(decRate) + 0.25 * elite(sapmInvPct))));
        v.setStrikingDefense(clampInt(ufcScale(elite(0.62 * strDef * 1.4 + 0.38 * sapmInvPct))));
        v.setKnockoutPower(clampInt(ufcScale(0.55 * elite(kd15Pct) + 0.45 * elite(koRate))));

        v.setNotes(String.format("Calculado via percentis da divisão (%s): %d/11 métricas técnicas, %d lutas no histórico.",
                METHODOLOGY_VERSION, observedStats, fightCount));
        return v;
    }


    /** Stretches the top end: 80 -> ~86, 90 -> ~94, 97+ -> 98-99. Bottom stays honest. */
    private static double elite(double v) {
        double x = Math.max(0, Math.min(100, v));
        if (x <= 60) return x;
        return 60 + (x - 60) * 1.28;
    }

    /**
     * A declared specialist whose numbers back it up is elite in that art:
     * raw >= 72 with matching style floors at 90 (Prates' Muay Thai, Makhachev's wrestling).
     */
    private static double specialist(double raw, boolean styleMatches) {
        if (!styleMatches) return raw;
        if (raw >= 80) return Math.max(raw + 8, 94);
        if (raw >= 72) return Math.max(raw + 12, 90);
        if (raw >= 62) return raw + 10;
        return raw + 5;
    }


    /**
     * UFC scale (Pedro's rule): a UFC fighter is at least 50 in everything,
     * except extreme cases (raw < 25, e.g. a pure striker with zero takedowns
     * ever). The top end stretches toward 100: the better the attribute,
     * the closer to 100 it reads.
     */
    private static double ufcScale(double raw) {
        double x = Math.max(0, Math.min(100, raw));
        if (x < 25) return 30 + x * 0.6;          // extreme weakness: 30-45
        if (x < 50) return 50 + (x - 25) * 0.32;  // weak but UFC-level: 50-58
        if (x < 75) return 58 + (x - 50) * 0.88;  // solid: 58-80
        return 80 + (x - 75) * 0.76;              // elite: 80-99
    }

    private ValenceLevelConfidence resolveConfidence(int observedStats, int fightCount) {
        if (observedStats >= 7 && fightCount >= 4) return ValenceLevelConfidence.HIGH;
        if (observedStats >= 3 || fightCount >= 2) return ValenceLevelConfidence.MEDIUM;
        return ValenceLevelConfidence.LOW;
    }

    private int countObservedStats(AthleteCareerStat st) {
        if (st == null) return 0;
        int c = 0;
        if (st.getSigStrikesPerMin() != null) c++;
        if (st.getStrikingAccuracy() != null) c++;
        if (st.getStrikesAbsorbedPerMin() != null) c++;
        if (st.getStrikingDefense() != null) c++;
        if (st.getTakedownsPer15() != null) c++;
        if (st.getTakedownAccuracy() != null) c++;
        if (st.getTakedownDefense() != null) c++;
        if (st.getSubmissionsPer15() != null) c++;
        if (st.getKnockdownsPer15() != null) c++;
        if (st.getControlPerFight() != null) c++;
        if (st.getAvgFightTimeMin() != null) c++;
        return c;
    }

    private DivisionPool buildDivisionPool() {
        DivisionPool pool = new DivisionPool();
        for (AthleteCareerStat s : careerStatRepository.findAll()) {
            String div = s.getAthlete() != null ? s.getAthlete().getDivision() : null;
            pool.add(div, "sigStrikesPerMin", s.getSigStrikesPerMin());
            pool.add(div, "strikesAbsorbedPerMin", s.getStrikesAbsorbedPerMin());
            pool.add(div, "takedownsPer15", s.getTakedownsPer15());
            pool.add(div, "submissionsPer15", s.getSubmissionsPer15());
            pool.add(div, "knockdownsPer15", s.getKnockdownsPer15());
            pool.add(div, "controlPerFight", s.getControlPerFight());
            pool.add(div, "avgFightTimeMin", s.getAvgFightTimeMin());
        }
        pool.sortAll();
        return pool;
    }

    private static Double val(BigDecimal bd) { return bd == null ? null : bd.doubleValue(); }

    private static double pct0to100(BigDecimal bd, double fallback) {
        if (bd == null) return fallback;
        double v = bd.doubleValue();
        return v <= 1.0 ? v * 100.0 : v;
    }

    private static int clampInt(double v) {
        return (int) Math.max(0, Math.min(99, Math.round(v)));
    }

    private static class DivisionPool {
        private final Map<String, Map<String, List<Double>>> buckets = new HashMap<>();

        void add(String division, String metric, BigDecimal val) {
            if (val == null) return;
            String key = (division == null || division.isBlank()) ? "openweight" : division.trim().toLowerCase(Locale.ROOT);
            buckets.computeIfAbsent(key, k -> new HashMap<>())
                    .computeIfAbsent(metric, k -> new ArrayList<>())
                    .add(val.doubleValue());
        }

        void sortAll() {
            for (var divMap : buckets.values()) {
                for (var list : divMap.values()) Collections.sort(list);
            }
        }

        double percentile(String division, String metric, Double value) {
            if (value == null) return 50.0;
            String key = (division == null || division.isBlank()) ? "openweight" : division.trim().toLowerCase(Locale.ROOT);
            List<Double> list = buckets.getOrDefault(key, Map.of()).get(metric);
            if (list == null || list.size() < 5) return 50.0;
            int lo = 0, hi = list.size();
            while (lo < hi) {
                int mid = (lo + hi) >>> 1;
                if (list.get(mid) < value) lo = mid + 1;
                else hi = mid;
            }
            return (lo * 100.0) / Math.max(1, list.size() - 1);
        }
    }
}
