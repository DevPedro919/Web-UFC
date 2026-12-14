package com.ufc.analytics.shared.service;

import com.ufc.analytics.shared.domain.Athlete;
import com.ufc.analytics.shared.domain.FightRecord;
import com.ufc.analytics.shared.domain.enums.FightResult;
import com.ufc.analytics.shared.repository.AthleteRepository;
import com.ufc.analytics.shared.repository.FightRecordRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.Period;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DataConsistencyService {
    private static final BigDecimal MIN_HEIGHT_CM = new BigDecimal("120");
    private static final BigDecimal MAX_HEIGHT_CM = new BigDecimal("240");
    private static final BigDecimal MIN_REACH_CM = new BigDecimal("120");
    private static final BigDecimal MAX_REACH_CM = new BigDecimal("250");
    private static final BigDecimal MIN_WEIGHT_KG = new BigDecimal("40");
    private static final BigDecimal MAX_WEIGHT_KG = new BigDecimal("180");

    private final FightRecordRepository fightRecordRepository;
    private final AthleteRepository athleteRepository;

    public DataConsistencyService(FightRecordRepository fightRecordRepository,
                                  AthleteRepository athleteRepository) {
        this.fightRecordRepository = fightRecordRepository;
        this.athleteRepository = athleteRepository;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> report() {
        List<FightRecord> allFights = fightRecordRepository.findAll();
        List<Athlete> allAthletes = athleteRepository.findAll();
        List<String> issues = new ArrayList<>();
        LocalDate today = LocalDate.now();

        // 1. Mirrored results check: for same event/date/division pairing, expect WIN<->LOSS or DRAW<->DRAW/NC
        Map<String, List<FightRecord>> byEvent = new LinkedHashMap<>();
        Set<String> seenFightKeys = new HashSet<>();
        Map<Long, int[]> ufcCountsByAthlete = new HashMap<>(); // [wins, losses]
        int duplicateFights = 0;
        long missingEventDate = 0;
        int invalidFightDates = 0;

        for (FightRecord f : allFights) {
            if (f.getEventDate() == null) missingEventDate++;
            String key = nz(f.getEventName()) + "|" + f.getEventDate() + "|" + nz(f.getDivision());
            byEvent.computeIfAbsent(key, k -> new ArrayList<>()).add(f);

            if (f.getAthlete() != null) {
                String dedupeKey = f.getAthlete().getId() + "|" + nz(f.getOpponentName()).toLowerCase()
                        + "|" + f.getEventDate() + "|" + nz(f.getEventName()).toLowerCase();
                if (!seenFightKeys.add(dedupeKey)) {
                    duplicateFights++;
                    addIssue(issues, "luta duplicada: " + f.getAthlete().getPublicId() + " vs " + f.getOpponentName() + " em " + f.getEventDate());
                }

                if (Boolean.TRUE.equals(f.getIsUfcFight())) {
                    int[] counts = ufcCountsByAthlete.computeIfAbsent(f.getAthlete().getId(), k -> new int[2]);
                    if (f.getResult() == FightResult.WIN) counts[0]++;
                    else if (f.getResult() == FightResult.LOSS) counts[1]++;
                }

                LocalDate dob = f.getAthlete().getBirthDate();
                if (dob != null && f.getEventDate() != null) {
                    int ageAtFight = Period.between(dob, f.getEventDate()).getYears();
                    if (ageAtFight < 15) {
                        invalidFightDates++;
                        addIssue(issues, "data de luta incoerente com nascimento: " + f.getAthlete().getPublicId() + " (" + f.getEventDate() + ")");
                    }
                }
            }
        }

        int mirroredMismatches = 0;
        for (var e : byEvent.entrySet()) {
            List<FightRecord> group = e.getValue();
            for (int i = 0; i < group.size(); i++) {
                for (int j = i + 1; j < group.size(); j++) {
                    FightRecord a = group.get(i);
                    FightRecord b = group.get(j);
                    if (a.getAthlete() == null || b.getAthlete() == null) continue;
                    if (!nz(a.getAthlete().getName()).equalsIgnoreCase(nz(b.getOpponentName()))) continue;
                    if (!nz(b.getAthlete().getName()).equalsIgnoreCase(nz(a.getOpponentName()))) continue;
                    if (!isMirrored(a.getResult() == null ? null : a.getResult().name(), b.getResult() == null ? null : b.getResult().name())) {
                        mirroredMismatches++;
                        addIssue(issues, "resultado não espelhado: " + a.getAthlete().getPublicId() + " vs " + b.getAthlete().getPublicId() + " em " + e.getKey());
                    }
                }
            }
        }

        // 2. Athlete physical measurements, dates and record sanity (API-20)
        int invalidMeasurements = 0;
        int invalidBirthDates = 0;
        int recordMismatches = 0;

        for (Athlete a : allAthletes) {
            if (outOfRange(a.getHeightCm(), MIN_HEIGHT_CM, MAX_HEIGHT_CM)
                    || outOfRange(a.getReachCm(), MIN_REACH_CM, MAX_REACH_CM)
                    || outOfRange(a.getWeightKg(), MIN_WEIGHT_KG, MAX_WEIGHT_KG)) {
                invalidMeasurements++;
                addIssue(issues, "medidas físicas fora da faixa: " + a.getPublicId());
            }
            if (a.getBirthDate() != null && (a.getBirthDate().isAfter(today) || a.getBirthDate().isBefore(LocalDate.of(1930, 1, 1)))) {
                invalidBirthDates++;
                addIssue(issues, "data de nascimento inválida: " + a.getPublicId() + " (" + a.getBirthDate() + ")");
            }
            boolean negativeRecord = isNegative(a.getWins()) || isNegative(a.getLosses())
                    || isNegative(a.getDraws()) || isNegative(a.getNoContests());
            int[] ufc = ufcCountsByAthlete.getOrDefault(a.getId(), new int[2]);
            boolean ufcExceedsTotal = (a.getWins() != null && ufc[0] > a.getWins())
                    || (a.getLosses() != null && ufc[1] > a.getLosses());
            if (negativeRecord || ufcExceedsTotal) {
                recordMismatches++;
                addIssue(issues, "cartel incoerente com lutas UFC: " + a.getPublicId());
            }
        }

        int totalAnomalies = mirroredMismatches + duplicateFights + invalidMeasurements
                + invalidBirthDates + invalidFightDates + recordMismatches;

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("status", totalAnomalies == 0 ? "OK" : "ATTENTION");
        out.put("totalAthletes", allAthletes.size());
        out.put("totalFights", allFights.size());
        out.put("missingEventDate", missingEventDate);
        out.put("mirroredResultMismatches", mirroredMismatches);
        out.put("duplicateFights", duplicateFights);
        out.put("invalidPhysicalMeasurements", invalidMeasurements);
        out.put("invalidDates", invalidBirthDates + invalidFightDates);
        out.put("recordMismatches", recordMismatches);
        out.put("totalAnomalies", totalAnomalies);
        out.put("issuesSample", issues);
        return out;
    }

    private void addIssue(List<String> issues, String message) {
        if (issues.size() < 30) issues.add(message);
    }

    private boolean outOfRange(BigDecimal v, BigDecimal min, BigDecimal max) {
        return v != null && (v.compareTo(min) < 0 || v.compareTo(max) > 0);
    }

    private boolean isNegative(Integer v) {
        return v != null && v < 0;
    }

    private boolean isMirrored(String a, String b) {
        if (a == null || b == null) return true; // missing not invented
        return (a.equals("WIN") && b.equals("LOSS"))
                || (a.equals("LOSS") && b.equals("WIN"))
                || (a.equals("DRAW") && b.equals("DRAW"))
                || (a.equals("NO_CONTEST") && b.equals("NO_CONTEST"));
    }

    private String nz(String v) { return v == null ? "" : v.trim(); }
}
