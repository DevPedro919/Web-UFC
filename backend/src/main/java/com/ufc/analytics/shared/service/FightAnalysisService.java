package com.ufc.analytics.shared.service;

import com.ufc.analytics.api.v1.dto.ValenceDto;
import com.ufc.analytics.shared.domain.Athlete;
import com.ufc.analytics.shared.domain.FightRecord;
import com.ufc.analytics.shared.domain.enums.FightMethod;
import com.ufc.analytics.shared.domain.enums.FightResult;
import com.ufc.analytics.shared.exception.ResourceNotFoundException;
import com.ufc.analytics.shared.repository.AthleteRepository;
import com.ufc.analytics.shared.repository.FightRecordRepository;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Automatic fight analysis (0-100) using Section 4.2 weights, factual API justifications (RN-05),
 * and AI/statistical labeling (RN-01, RN-04).
 */
@Service
public class FightAnalysisService {
    public static final String METHODOLOGY_VERSION = "v3.0-fight-weights-4.2";
    public static final String MODEL_VERSION = "deterministic-analysis-v3";

    private final AthleteRepository athleteRepository;
    private final FightRecordRepository fightRecordRepository;
    private final ValenceCalculationService valenceService;
    private final StyleAnalysisService styleService;
    private final AnalysisCacheService cacheService;

    public FightAnalysisService(AthleteRepository athleteRepository,
                                FightRecordRepository fightRecordRepository,
                                ValenceCalculationService valenceService,
                                StyleAnalysisService styleService,
                                AnalysisCacheService cacheService) {
        this.athleteRepository = athleteRepository;
        this.fightRecordRepository = fightRecordRepository;
        this.valenceService = valenceService;
        this.styleService = styleService;
        this.cacheService = cacheService;
    }

    @Transactional
    public FightAnalysisResult analyzeFight(String fighterAPublicId, String fighterBPublicId,
                                            boolean titleFight, Map<String, Integer> customWeights) {
        if (fighterAPublicId.equals(fighterBPublicId)) {
            throw new IllegalArgumentException("Selecione dois lutadores diferentes para análise.");
        }
        Athlete a = athleteRepository.findByPublicId(fighterAPublicId)
                .orElseThrow(() -> new ResourceNotFoundException("Atleta não encontrado: " + fighterAPublicId));
        Athlete b = athleteRepository.findByPublicId(fighterBPublicId)
                .orElseThrow(() -> new ResourceNotFoundException("Atleta não encontrado: " + fighterBPublicId));

        String key = "fight:" + a.getPublicId() + ":" + b.getPublicId() + ":" + titleFight
                + (customWeights != null && !customWeights.isEmpty() ? ":" + customWeights.hashCode() : "");
        String inputMat = a.getUpdatedAt() + "|" + b.getUpdatedAt() + "|" + titleFight + "|" + customWeights;

        return cacheService.getOrCompute("FIGHT", key, METHODOLOGY_VERSION, inputMat, FightAnalysisResult.class,
                () -> compute(a, b, titleFight, customWeights));
    }

    private FightAnalysisResult compute(Athlete a, Athlete b, boolean titleFight, Map<String, Integer> customWeights) {
        ValenceDto va = valenceService.getOrCalculate(a.getPublicId());
        ValenceDto vb = valenceService.getOrCalculate(b.getPublicId());
        List<FightRecord> fa = fightRecordRepository.findByAthletePublicIdOrderByEventDateDesc(a.getPublicId(), PageRequest.of(0, 10));
        List<FightRecord> fb = fightRecordRepository.findByAthletePublicIdOrderByEventDateDesc(b.getPublicId(), PageRequest.of(0, 10));
        StyleAnalysisService.StyleInteraction interaction = styleService.interact(a, va, b, vb);

        double techA = avgValence(va);
        double techB = avgValence(vb);
        double technicalQuality = clamp((techA + techB) / 2.0);
        double competitiveBalance = clamp(100.0 - Math.abs(techA - techB) * 2.4 - divisionGapPenalty(a, b));
        double sportingRelevance = computeSportingRelevance(a, b, titleFight);
        double currentMomentum = (recentScore(fa) + recentScore(fb)) / 2.0;
        double fightingStyles = computeStyleScore(interaction.matchupType());
        double entertainmentPotential = computeEntertainment(va, vb, fa, fb);
        double recentResults = currentMomentum;
        // Missing external signals stay neutral (50) and explicitly noted (API-22 / RN-05)
        boolean rematch = hasRematch(a, fb) || hasRematch(b, fa);
        double publicExpectation = clamp(0.6 * sportingRelevance + 0.4 * entertainmentPotential);
        double rivalry = rematch ? 82.0 : 40.0;

        Map<String, Integer> weights = mergeWeights(customWeights);
        Map<String, CriterionScore> criteria = new LinkedHashMap<>();
        criteria.put("technicalQuality", new CriterionScore("Qualidade técnica", weights.get("technicalQuality"), round1(technicalQuality)));
        criteria.put("competitiveBalance", new CriterionScore("Equilíbrio do confronto", weights.get("competitiveBalance"), round1(competitiveBalance)));
        criteria.put("sportingRelevance", new CriterionScore("Relevância esportiva", weights.get("sportingRelevance"), round1(sportingRelevance)));
        criteria.put("currentMomentum", new CriterionScore("Momento atual", weights.get("currentMomentum"), round1(currentMomentum)));
        criteria.put("fightingStyles", new CriterionScore("Estilos de luta", weights.get("fightingStyles"), round1(fightingStyles)));
        criteria.put("entertainmentPotential", new CriterionScore("Potencial de entretenimento", weights.get("entertainmentPotential"), round1(entertainmentPotential)));
        criteria.put("recentResults", new CriterionScore("Últimos resultados", weights.get("recentResults"), round1(recentResults)));
        criteria.put("publicExpectation", new CriterionScore("Expectativa do público", weights.get("publicExpectation"), round1(publicExpectation)));
        criteria.put("rivalry", new CriterionScore("Rivalidade", weights.get("rivalry"), round1(rivalry)));

        double weightSum = criteria.values().stream().mapToInt(CriterionScore::weight).sum();
        double weighted = criteria.values().stream().mapToDouble(c -> c.score() * c.weight()).sum() / Math.max(1.0, weightSum);
        double overallScore = round1(clamp(weighted));

        List<String> advantages = buildFactualAdvantages(a, b, va, vb);
        List<String> risks = buildRisks(a, b, va, vb, rematch);
        String justification = buildJustification(a, b, overallScore, interaction.matchupType(), rematch, titleFight);

        return new FightAnalysisResult(
                a.getPublicId(), a.getName(),
                b.getPublicId(), b.getName(),
                overallScore,
                criteria,
                interaction,
                advantages,
                risks,
                justification,
                true,
                METHODOLOGY_VERSION,
                MODEL_VERSION,
                Instant.now().toString()
        );
    }

    private double avgValence(ValenceDto v) {
        if (v == null || v.boxing() == null) return 55.0;
        return (v.boxing() + v.muayThai() + v.wrestling() + v.jiuJitsu()
                + v.takedownDefense() + v.stamina() + v.strikingDefense() + v.knockoutPower()) / 8.0;
    }

    private double divisionGapPenalty(Athlete a, Athlete b) {
        if (a.getDivision() == null || b.getDivision() == null) return 0;
        return a.getDivision().equalsIgnoreCase(b.getDivision()) ? 0 : 18.0;
    }

    private double computeSportingRelevance(Athlete a, Athlete b, boolean titleFight) {
        double rankA = rankCredit(a);
        double rankB = rankCredit(b);
        return clamp((rankA + rankB) / 2.0 + (titleFight ? 15.0 : 0.0));
    }

    private double rankCredit(Athlete a) {
        if (Boolean.TRUE.equals(a.getChampion())) return 95.0;
        if (a.getRankingPosition() != null) return clamp(92.0 - a.getRankingPosition() * 3.5);
        if (Boolean.TRUE.equals(a.getFormerChampion())) return 72.0;
        return 42.0;
    }

    private double recentScore(List<FightRecord> fights) {
        if (fights.isEmpty()) return 50.0;
        double score = 50.0;
        int limit = Math.min(5, fights.size());
        for (int i = 0; i < limit; i++) {
            double weight = (limit - i) * 2.5;
            FightResult r = fights.get(i).getResult();
            if (r == FightResult.WIN) score += weight;
            else if (r == FightResult.LOSS) score -= weight * 0.85;
        }
        return clamp(score);
    }

    private double computeStyleScore(String matchupType) {
        if (matchupType == null) return 65.0;
        if (matchupType.contains("Striker vs Grappler")) return 85.0;
        if (matchupType.contains("trocação")) return 88.0;
        if (matchupType.contains("híbrido")) return 80.0;
        return 72.0;
    }

    private double computeEntertainment(ValenceDto va, ValenceDto vb, List<FightRecord> fa, List<FightRecord> fb) {
        double koPower = ((va != null && va.knockoutPower() != null ? va.knockoutPower() : 55)
                + (vb != null && vb.knockoutPower() != null ? vb.knockoutPower() : 55)) / 2.0;
        double finishRate = (finishRatio(fa) + finishRatio(fb)) / 2.0;
        return clamp(0.55 * koPower + 0.45 * finishRate);
    }

    private double finishRatio(List<FightRecord> fights) {
        if (fights.isEmpty()) return 50.0;
        long finishes = fights.stream().filter(f -> f.getMethod() == FightMethod.KNOCKOUT
                || f.getMethod() == FightMethod.TECHNICAL_KNOCKOUT
                || f.getMethod() == FightMethod.SUBMISSION).count();
        return (finishes * 100.0) / fights.size();
    }

    private boolean hasRematch(Athlete target, List<FightRecord> otherFights) {
        String name = target.getName() == null ? "" : target.getName().trim().toLowerCase();
        return otherFights.stream().anyMatch(f -> f.getOpponentName() != null
                && f.getOpponentName().trim().toLowerCase().equals(name));
    }

    private Map<String, Integer> mergeWeights(Map<String, Integer> custom) {
        Map<String, Integer> base = new LinkedHashMap<>(com.ufc.analytics.api.v1.dto.AnalysisWeightsDto.defaults().fightWeights());
        if (custom != null) {
            custom.forEach((k, v) -> {
                if (base.containsKey(k) && v != null && v >= 0) base.put(k, v);
            });
        }
        return base;
    }

    private List<String> buildFactualAdvantages(Athlete a, Athlete b, ValenceDto va, ValenceDto vb) {
        List<String> list = new ArrayList<>();
        if (a.getReachCm() != null && b.getReachCm() != null && a.getReachCm().compareTo(b.getReachCm()) != 0) {
            String leader = a.getReachCm().compareTo(b.getReachCm()) > 0 ? a.getName() : b.getName();
            list.add(leader + " possui maior envergadura (" + a.getReachCm() + " cm vs " + b.getReachCm() + " cm).");
        }
        if (va != null && vb != null && va.wrestling() != null && vb.wrestling() != null && Math.abs(va.wrestling() - vb.wrestling()) >= 10) {
            String leader = va.wrestling() > vb.wrestling() ? a.getName() : b.getName();
            list.add(leader + " apresenta vantagem no wrestling (" + Math.max(va.wrestling(), vb.wrestling()) + " vs " + Math.min(va.wrestling(), vb.wrestling()) + ").");
        }
        if (va != null && vb != null && va.knockoutPower() != null && vb.knockoutPower() != null && Math.abs(va.knockoutPower() - vb.knockoutPower()) >= 10) {
            String leader = va.knockoutPower() > vb.knockoutPower() ? a.getName() : b.getName();
            list.add(leader + " tem maior poder de nocaute estimado (" + Math.max(va.knockoutPower(), vb.knockoutPower()) + " vs " + Math.min(va.knockoutPower(), vb.knockoutPower()) + ").");
        }
        if (list.isEmpty()) list.add("Confronto equilibrado nos principais indicadores técnicos disponíveis.");
        return list;
    }

    private List<String> buildRisks(Athlete a, Athlete b, ValenceDto va, ValenceDto vb, boolean rematch) {
        List<String> risks = new ArrayList<>();
        if (a.getDivision() != null && b.getDivision() != null && !a.getDivision().equalsIgnoreCase(b.getDivision())) {
            risks.add("Atletas de divisões diferentes (" + a.getDivision() + " vs " + b.getDivision() + ").");
        }
        if (va == null || va.boxing() == null || vb == null || vb.boxing() == null) {
            risks.add("Dados técnicos incompletos para ao menos um atleta; confiabilidade reduzida.");
        }
        if (!rematch) {
            risks.add("Rivalidade baseada apenas em histórico direto da API (sem sinal externo de mídia).");
        }
        return risks;
    }

    private String buildJustification(Athlete a, Athlete b, double score, String matchupType, boolean rematch, boolean titleFight) {
        return String.format("Nota %.1f/100 para %s vs %s (%s). %s%s",
                score, a.getName(), b.getName(), matchupType,
                titleFight ? "Disputa de cinturão eleva a relevância esportiva. " : "",
                rematch ? "Confronto possui histórico prévio entre os atletas." : "Confronto inédito no histórico registrado.");
    }

    private static double clamp(double v) { return Math.max(0.0, Math.min(100.0, v)); }
    private static double round1(double v) { return Math.round(v * 10.0) / 10.0; }

    public record CriterionScore(String label, int weight, double score) {}

    public record FightAnalysisResult(
            String fighterAPublicId,
            String fighterAName,
            String fighterBPublicId,
            String fighterBName,
            double score,
            Map<String, CriterionScore> criteria,
            StyleAnalysisService.StyleInteraction styleInteraction,
            List<String> technicalAdvantages,
            List<String> difficultiesAndRisks,
            String justification,
            boolean aiGenerated,
            String methodologyVersion,
            String modelVersion,
            String calculatedAt
    ) {}
}
