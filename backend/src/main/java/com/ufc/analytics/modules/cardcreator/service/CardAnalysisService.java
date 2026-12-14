package com.ufc.analytics.modules.cardcreator.service;

import com.ufc.analytics.modules.cardcreator.domain.BoutType;
import com.ufc.analytics.modules.cardcreator.domain.UserEventCard;
import com.ufc.analytics.modules.cardcreator.domain.UserEventFight;
import com.ufc.analytics.modules.cardcreator.repository.UserEventCardRepository;
import com.ufc.analytics.shared.exception.ResourceNotFoundException;
import com.ufc.analytics.shared.service.AnalysisCacheService;
import com.ufc.analytics.shared.service.FightAnalysisService;
import com.ufc.analytics.shared.service.LocationAnalysisService;
import com.ufc.analytics.shared.service.MatchmakingService;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Full event card evaluation (Section 4.2, RF-25..27, RN-06).
 * Separates overallScore (with 10% location) from sportingScore (90 pts normalized to 0-100 without location).
 */
@Service
public class CardAnalysisService {
    public static final String METHODOLOGY_VERSION = "v3.0-card-weights-4.2";

    private final UserEventCardRepository cardRepository;
    private final FightAnalysisService fightAnalysisService;
    private final MatchmakingService matchmakingService;
    private final LocationAnalysisService locationAnalysisService;
    private final AnalysisCacheService cacheService;

    public CardAnalysisService(UserEventCardRepository cardRepository,
                               FightAnalysisService fightAnalysisService,
                               MatchmakingService matchmakingService,
                               LocationAnalysisService locationAnalysisService,
                               AnalysisCacheService cacheService) {
        this.cardRepository = cardRepository;
        this.fightAnalysisService = fightAnalysisService;
        this.matchmakingService = matchmakingService;
        this.locationAnalysisService = locationAnalysisService;
        this.cacheService = cacheService;
    }

    @Transactional
    public CardAnalysisReport analyzeCard(String cardPublicId) {
        UserEventCard card = cardRepository.findDetailedByPublicId(cardPublicId)
                .orElseThrow(() -> new ResourceNotFoundException("Card não encontrado: " + cardPublicId));

        String key = "card:" + card.getPublicId() + ":v" + card.getVersion();
        String inputMat = card.getUpdatedAt() + "|" + card.getFights().size()
                + "|" + (card.getArena() != null ? card.getArena().getPublicId() : "")
                + "|" + card.getCountry() + "|" + card.getCity();

        return cacheService.getOrCompute("CARD", key, METHODOLOGY_VERSION, inputMat, CardAnalysisReport.class,
                () -> compute(card));
    }

    private CardAnalysisReport compute(UserEventCard card) {
        List<UserEventFight> fights = card.getFights() == null ? List.of() : card.getFights();
        List<String> fighterIds = new ArrayList<>();
        List<FightBreakdown> fightBreakdowns = new ArrayList<>();

        for (UserEventFight f : fights) {
            String aId = f.getFighterA().getPublicId();
            String bId = f.getFighterB().getPublicId();
            fighterIds.add(aId);
            fighterIds.add(bId);

            boolean isTitle = f.getScheduledRounds() != null && f.getScheduledRounds() == 5
                    && (Boolean.TRUE.equals(f.getFighterA().getChampion()) || Boolean.TRUE.equals(f.getFighterB().getChampion()));
            FightAnalysisService.FightAnalysisResult analysis = fightAnalysisService.analyzeFight(aId, bId, isTitle, null);
            MatchmakingService.MatchmakingEvaluation mm = matchmakingService.evaluateMatchup(aId, bId);

            fightBreakdowns.add(new FightBreakdown(
                    f.getPublicId(), f.getBoutType(), f.getOrderIndex(),
                    analysis.fighterAPublicId(), analysis.fighterAName(),
                    analysis.fighterBPublicId(), analysis.fighterBName(),
                    analysis.score(),
                    analysis.criteria().get("competitiveBalance").score(),
                    analysis.criteria().get("entertainmentPotential").score(),
                    analysis.criteria().get("sportingRelevance").score(),
                    mm.realismScore(), mm.realismLevel(), mm.incompatibilities()
            ));
        }

        LocationAnalysisService.LocationEvaluation location = locationAnalysisService.evaluate(
                card.getArena() != null ? card.getArena().getPublicId() : null,
                card.getCountry(), card.getCity(), fighterIds);

        double mainEventScore = findBoutScore(fightBreakdowns, BoutType.MAIN_EVENT,
                fightBreakdowns.isEmpty() ? 0.0 : fightBreakdowns.get(0).overallScore());
        double coMainScore = findBoutScore(fightBreakdowns, BoutType.CO_MAIN_EVENT,
                fightBreakdowns.size() > 1 ? fightBreakdowns.get(1).overallScore() : mainEventScore);

        List<FightBreakdown> others = fightBreakdowns.stream()
                .filter(fb -> fb.boutType() != BoutType.MAIN_EVENT && fb.boutType() != BoutType.CO_MAIN_EVENT)
                .toList();
        double othersAvg = others.isEmpty()
                ? avg(fightBreakdowns.stream().map(FightBreakdown::overallScore).toList())
                : avg(others.stream().map(FightBreakdown::overallScore).toList());

        double depthScore = computeDepthScore(fightBreakdowns);

        // Section 4.2: Sporting score (90 pts -> normalized to 0-100, excludes location - RN-06)
        double sportingWeighted90 = (mainEventScore * 0.30)
                + (othersAvg * 0.25)
                + (depthScore * 0.20)
                + (coMainScore * 0.15);
        double sportingScore = round1(sportingWeighted90 / 0.90);

        // Overall score (100 pts = 90 sporting + 10 location)
        double overallScore = round1(sportingWeighted90 + (location.score() * 0.10));

        FightBreakdown bestFight = fightBreakdowns.stream().max(Comparator.comparingDouble(FightBreakdown::overallScore)).orElse(null);
        FightBreakdown mostBalanced = fightBreakdowns.stream().max(Comparator.comparingDouble(FightBreakdown::balanceScore)).orElse(null);
        FightBreakdown mostEntertaining = fightBreakdowns.stream().max(Comparator.comparingDouble(FightBreakdown::entertainmentScore)).orElse(null);
        FightBreakdown mostImportant = fightBreakdowns.stream().max(Comparator.comparingDouble(FightBreakdown::relevanceScore)).orElse(null);
        FightBreakdown lowestFight = fightBreakdowns.stream().min(Comparator.comparingDouble(FightBreakdown::overallScore)).orElse(null);

        List<String> strengths = new ArrayList<>();
        List<String> weaknesses = new ArrayList<>();
        if (mainEventScore >= 80) strengths.add("Main Event de alto nível (" + mainEventScore + "/100).");
        if (depthScore >= 75) strengths.add("Boa profundidade de card (" + fightBreakdowns.size() + " lutas).");
        if (location.score() >= 80) strengths.add("Localização forte (" + location.score() + "/100).");
        if (fightBreakdowns.size() < 5) weaknesses.add("Card com poucas lutas cadastradas (" + fightBreakdowns.size() + ").");
        if (lowestFight != null && lowestFight.overallScore() < 60) {
            weaknesses.add(lowestFight.fighterAName() + " vs " + lowestFight.fighterBName()
                    + " puxa a média para baixo (" + lowestFight.overallScore() + "/100).");
        }

        return new CardAnalysisReport(
                card.getPublicId(),
                card.getName(),
                card.getVersion(),
                overallScore,
                sportingScore,
                location.score(),
                round1(mainEventScore),
                round1(coMainScore),
                round1(othersAvg),
                round1(depthScore),
                bestFight != null ? label(bestFight) : null,
                mostBalanced != null ? label(mostBalanced) : null,
                mostEntertaining != null ? label(mostEntertaining) : null,
                mostImportant != null ? label(mostImportant) : null,
                bestFight != null ? label(bestFight) + " (" + bestFight.overallScore() + ")" : null,
                lowestFight != null ? label(lowestFight) + " (" + lowestFight.overallScore() + ")" : null,
                strengths,
                weaknesses,
                location,
                fightBreakdowns,
                true,
                METHODOLOGY_VERSION,
                Instant.now().toString()
        );
    }

    private double findBoutScore(List<FightBreakdown> list, BoutType type, double fallback) {
        return list.stream()
                .filter(f -> f.boutType() == type)
                .mapToDouble(FightBreakdown::overallScore)
                .findFirst()
                .orElse(fallback);
    }

    private double computeDepthScore(List<FightBreakdown> list) {
        if (list.isEmpty()) return 0.0;
        double avgQuality = avg(list.stream().map(FightBreakdown::overallScore).toList());
        double countFactor = Math.min(100.0, list.size() * 10.0);
        return round1(0.65 * avgQuality + 0.35 * countFactor);
    }

    private double avg(List<Double> vals) {
        return vals.isEmpty() ? 0.0 : vals.stream().mapToDouble(Double::doubleValue).average().orElse(0.0);
    }

    private String label(FightBreakdown f) {
        return f.fighterAName() + " vs " + f.fighterBName();
    }

    private static double round1(double v) { return Math.round(v * 10.0) / 10.0; }

    public record FightBreakdown(
            String fightPublicId,
            BoutType boutType,
            Integer orderIndex,
            String fighterAPublicId, String fighterAName,
            String fighterBPublicId, String fighterBName,
            double overallScore,
            double balanceScore,
            double entertainmentScore,
            double relevanceScore,
            double realismScore,
            String realismLevel,
            List<String> incompatibilities
    ) {}

    public record CardAnalysisReport(
            String cardPublicId,
            String cardName,
            Integer cardVersion,
            double overallScore,
            double sportingScore,
            double locationScore,
            double mainEventScore,
            double coMainScore,
            double otherBoutsAvgScore,
            double depthScore,
            String bestFight,
            String mostBalancedFight,
            String mostEntertainingFight,
            String mostImportantFight,
            String topPositiveImpactFight,
            String topNegativeImpactFight,
            List<String> strengths,
            List<String> weaknesses,
            LocationAnalysisService.LocationEvaluation location,
            List<FightBreakdown> fights,
            boolean aiGenerated,
            String methodologyVersion,
            String calculatedAt
    ) {}
}
