package com.ufc.analytics.shared.service;

import com.ufc.analytics.api.v1.dto.ValenceDto;
import com.ufc.analytics.shared.domain.Athlete;
import com.ufc.analytics.shared.domain.FightRecord;
import com.ufc.analytics.shared.domain.enums.FightMethod;
import com.ufc.analytics.shared.domain.enums.FightResult;
import com.ufc.analytics.shared.domain.enums.ValenceLevelConfidence;
import java.time.LocalDate;
import java.time.Period;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;
import org.springframework.stereotype.Component;

/**
 * Deterministic Monte Carlo fight simulation engine (RN-07..RN-09).
 * Uses SplittableRandom(seed) so identical inputs + seed produce identical results.
 */
@Component
public class FightSimulationEngine {
    public static final String METHODOLOGY_VERSION = "v4.0-montecarlo-seed";
    public static final String DISCLAIMER = "Probabilidades são estimativas estatísticas baseadas nos dados disponíveis, nunca garantia de resultado (RN-07).";

    public FightSimulationResult simulate(Athlete a, Athlete b,
                                          ValenceDto va, ValenceDto vb,
                                          List<FightRecord> fa, List<FightRecord> fb,
                                          int scheduledRounds, int iterations, long seed) {
        int rounds = (scheduledRounds == 5) ? 5 : 3;
        int runs = Math.max(1, Math.min(iterations, 5000));

        double powerA = compositePower(a, va, fa, rounds);
        double powerB = compositePower(b, vb, fb, rounds);
        // Logistic win probability with mild scaling
        double baseProbA = 1.0 / (1.0 + Math.exp(-(powerA - powerB) / 14.0));
        baseProbA = Math.max(0.08, Math.min(0.92, baseProbA));

        double koRateA = finishRate(fa, true);
        double subRateA = finishRate(fa, false);
        double koRateB = finishRate(fb, true);
        double subRateB = finishRate(fb, false);

        SplittableRandom rng = new SplittableRandom(seed);
        int winsA = 0;
        int winsB = 0;
        int draws = 0;
        Map<String, Integer> methods = new LinkedHashMap<>();
        methods.put("KO_TKO", 0);
        methods.put("SUBMISSION", 0);
        methods.put("DECISION", 0);
        Map<String, Integer> roundDist = new LinkedHashMap<>();
        for (int r = 1; r <= rounds; r++) roundDist.put("R" + r, 0);

        for (int i = 0; i < runs; i++) {
            double u = rng.nextDouble();
            if (u < 0.015) {
                draws++;
                methods.merge("DECISION", 1, Integer::sum);
                roundDist.merge("R" + rounds, 1, Integer::sum);
                continue;
            }
            boolean aWins = u < (0.015 + baseProbA * 0.985);
            if (aWins) winsA++; else winsB++;

            double koR = aWins ? koRateA : koRateB;
            double subR = aWins ? subRateA : subRateB;
            double m = rng.nextDouble();
            String methodKey;
            int endedRound;
            if (m < koR) {
                methodKey = "KO_TKO";
                endedRound = sampleFinishRound(rng, rounds);
            } else if (m < koR + subR) {
                methodKey = "SUBMISSION";
                endedRound = sampleFinishRound(rng, rounds);
            } else {
                methodKey = "DECISION";
                endedRound = rounds;
            }
            methods.merge(methodKey, 1, Integer::sum);
            roundDist.merge("R" + endedRound, 1, Integer::sum);
        }

        double pctA = round1(winsA * 100.0 / runs);
        double pctB = round1(winsB * 100.0 / runs);
        String topMethod = methods.entrySet().stream()
                .max(Map.Entry.comparingByValue())
                .map(Map.Entry::getKey)
                .orElse("DECISION");
        int likelyRound = roundDist.entrySet().stream()
                .max(Map.Entry.comparingByValue())
                .map(e -> Integer.parseInt(e.getKey().substring(1)))
                .orElse(rounds);

        ValenceLevelConfidence conf = resolveConfidence(va, vb, fa, fb);
        String favorite = winsA >= winsB ? a.getName() : b.getName();
        String summary = String.format("%s vence em %.1f%% das %d simulações; método mais frequente: %s (round %d).",
                favorite, Math.max(pctA, pctB), runs, topMethod, likelyRound);

        return new FightSimulationResult(
                a.getPublicId(), a.getName(),
                b.getPublicId(), b.getName(),
                rounds, runs, seed,
                pctA, pctB, winsA, winsB, draws,
                methods, roundDist, topMethod, likelyRound,
                conf, summary, DISCLAIMER, METHODOLOGY_VERSION, true
        );
    }

    private double compositePower(Athlete a, ValenceDto v, List<FightRecord> fights, int rounds) {
        double valAvg = (v != null && v.boxing() != null)
                ? (v.boxing() + v.muayThai() + v.wrestling() + v.jiuJitsu()
                + v.takedownDefense() + v.stamina() + v.strikingDefense() + v.knockoutPower()) / 8.0
                : 55.0;
        double momentum = recentForm(fights);
        double ageFactor = ageAdjustment(a.getBirthDate(), rounds);
        double rankBonus = Boolean.TRUE.equals(a.getChampion()) ? 6.0
                : (a.getRankingPosition() != null ? Math.max(0.0, 5.0 - a.getRankingPosition() * 0.25) : 0.0);
        return 0.65 * valAvg + 0.20 * momentum + 0.15 * (50.0 + ageFactor) + rankBonus;
    }

    private double recentForm(List<FightRecord> fights) {
        if (fights == null || fights.isEmpty()) return 50.0;
        double s = 50.0;
        int n = Math.min(5, fights.size());
        for (int i = 0; i < n; i++) {
            FightResult r = fights.get(i).getResult();
            double w = (n - i) * 3.0;
            if (r == FightResult.WIN) s += w;
            else if (r == FightResult.LOSS) s -= w * 0.85;
        }
        return Math.max(15.0, Math.min(95.0, s));
    }

    private double ageAdjustment(LocalDate birthDate, int rounds) {
        if (birthDate == null) return 0.0;
        int age = Period.between(birthDate, LocalDate.now()).getYears();
        if (age >= 38) return rounds == 5 ? -7.0 : -4.0;
        if (age >= 35) return -2.0;
        if (age <= 24) return -1.0; // less experience
        return 2.0;
    }

    private double finishRate(List<FightRecord> fights, boolean ko) {
        if (fights == null || fights.isEmpty()) return ko ? 0.30 : 0.15;
        long wins = fights.stream().filter(f -> f.getResult() == FightResult.WIN).count();
        if (wins == 0) return ko ? 0.25 : 0.12;
        long target = fights.stream().filter(f -> f.getResult() == FightResult.WIN && (ko
                ? (f.getMethod() == FightMethod.KNOCKOUT || f.getMethod() == FightMethod.TECHNICAL_KNOCKOUT)
                : f.getMethod() == FightMethod.SUBMISSION)).count();
        double raw = (double) target / wins;
        return Math.max(0.05, Math.min(0.65, raw * 0.85 + (ko ? 0.08 : 0.04)));
    }

    private int sampleFinishRound(SplittableRandom rng, int maxRounds) {
        double p = rng.nextDouble();
        if (p < 0.42) return 1;
        if (p < 0.72) return Math.min(2, maxRounds);
        if (p < 0.89 || maxRounds == 3) return Math.min(3, maxRounds);
        if (p < 0.96) return Math.min(4, maxRounds);
        return maxRounds;
    }

    private ValenceLevelConfidence resolveConfidence(ValenceDto va, ValenceDto vb,
                                                   List<FightRecord> fa, List<FightRecord> fb) {
        if (va == null || vb == null || va.confidence() == ValenceLevelConfidence.LOW
                || vb.confidence() == ValenceLevelConfidence.LOW
                || fa.size() < 2 || fb.size() < 2) {
            return ValenceLevelConfidence.LOW;
        }
        if (va.confidence() == ValenceLevelConfidence.HIGH && vb.confidence() == ValenceLevelConfidence.HIGH) {
            return ValenceLevelConfidence.HIGH;
        }
        return ValenceLevelConfidence.MEDIUM;
    }

    private static double round1(double v) { return Math.round(v * 10.0) / 10.0; }

    public record FightSimulationResult(
            String fighterAPublicId, String fighterAName,
            String fighterBPublicId, String fighterBName,
            int scheduledRounds, int iterations, long seed,
            double probabilityA, double probabilityB,
            int winsA, int winsB, int draws,
            Map<String, Integer> methodDistribution,
            Map<String, Integer> roundDistribution,
            String mostLikelyMethod,
            int estimatedRound,
            ValenceLevelConfidence confidence,
            String summary,
            String disclaimer,
            String methodologyVersion,
            boolean aiGenerated
    ) {}
}
