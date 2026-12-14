package com.ufc.analytics.api.v1.dto;

import java.util.Map;

/**
 * Default configurable weights from Requirements Section 4.2.
 */
public record AnalysisWeightsDto(
        Map<String, Integer> fightWeights,
        Map<String, Integer> locationWeights,
        Map<String, Integer> eventWeights,
        int sportsScoreBasePoints
) {
    public static AnalysisWeightsDto defaults() {
        return new AnalysisWeightsDto(
                Map.of(
                        "technicalQuality", 20,
                        "competitiveBalance", 18,
                        "sportingRelevance", 15,
                        "currentMomentum", 12,
                        "fightingStyles", 10,
                        "entertainmentPotential", 10,
                        "recentResults", 8,
                        "publicExpectation", 4,
                        "rivalry", 3
                ),
                Map.of(
                        "ufcRegionalHistory", 20,
                        "arenaCapacityAndStructure", 20,
                        "marketImportance", 20,
                        "audiencePotential", 15,
                        "fighterGeographicRelevance", 15,
                        "atmosphere", 10
                ),
                Map.of(
                        "mainEvent", 30,
                        "otherBoutsAvg", 25,
                        "cardDepth", 20,
                        "coMainEvent", 15,
                        "location", 10
                ),
                90
        );
    }
}
