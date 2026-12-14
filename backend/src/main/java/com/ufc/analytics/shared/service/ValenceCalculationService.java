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
    public static final String METHODOLOGY_VERSION = "v2.0-division-percentiles";
    public static final String MODEL_VERSION = "deterministic-stats-v2";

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
        double boxBonus = style.contains("box") ? 6.0 : 0.0;
        double muayBonus = (style.contains("muay") || style.contains("kickbox")) ? 6.0 : 0.0;
        double wrBonus = (style.contains("wrestl") || style.contains("sambo")) ? 7.0 : 0.0;
        double bjjBonus = (style.contains("jiu") || style.contains("bjj") || style.contains("grappl")) ? 7.0 : 0.0;

        v.setBoxing(clampInt(0.32 * slpmPct + 0.28 * strAcc + 0.20 * strDef + 0.20 * koRate + boxBonus));
        v.setMuayThai(clampInt(0.28 * slpmPct + 0.27 * kd15Pct + 0.20 * strAcc + 0.15 * ctrlPct + 0.10 * koRate + muayBonus));
        v.setWrestling(clampInt(0.34 * td15Pct + 0.22 * tdAcc + 0.24 * ctrlPct + 0.20 * tdDef + wrBonus));
        v.setJiuJitsu(clampInt(0.42 * sub15Pct + 0.34 * subRate + 0.24 * ctrlPct + bjjBonus));
        v.setTakedownDefense(clampInt(0.75 * tdDef + 0.25 * sapmInvPct));
        v.setStamina(clampInt(0.45 * timePct + 0.30 * decRate + 0.25 * sapmInvPct));
        v.setStrikingDefense(clampInt(0.60 * strDef + 0.40 * sapmInvPct));
        v.setKnockoutPower(clampInt(0.55 * kd15Pct + 0.45 * koRate));

        v.setNotes(String.format("Calculado via percentis da divisão (%s): %d/11 métricas técnicas, %d lutas no histórico.",
                METHODOLOGY_VERSION, observedStats, fightCount));
        return v;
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
