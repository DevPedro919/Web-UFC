package com.ufc.analytics.api.v1.dto;

import com.ufc.analytics.shared.service.StyleAnalysisService;
import java.util.List;

public record ComparisonDto(
        AthleteDto athleteA,
        AthleteDto athleteB,
        ComparisonSummary summary,
        AthleteStatsDto.CareerDto statsA,
        AthleteStatsDto.CareerDto statsB,
        ValenceDto valencesA,
        ValenceDto valencesB,
        List<FightRecordDto> recentFightsA,
        List<FightRecordDto> recentFightsB,
        StyleAnalysisService.StyleInteraction styleInteraction,
        List<String> keyFactors
) {
    public record ComparisonSummary(
            String heightAdvantage,
            String reachAdvantage,
            String ageAdvantage,
            String experienceAdvantage,
            List<String> notes
    ) {}
}
