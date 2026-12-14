package com.ufc.analytics.api.v1.dto;

import java.math.BigDecimal;
import java.util.List;

public record AthleteStatsDto(
        String athletePublicId,
        long fightsConsidered,
        StrikingDto striking,
        GrapplingDto grappling,
        CareerDto career,
        List<FightRoundStatDto> byRound
) {
    public record StrikingDto(
            BigDecimal significantStrikeAccuracyAvg,
            Integer totalSignificantStrikesLanded,
            Integer totalSignificantStrikesAttempted,
            Integer totalStrikesLanded,
            Integer knockdowns,
            BigDecimal strikeDefensePctAvg
    ) {}

    public record GrapplingDto(
            Integer takedownsLanded,
            Integer takedownsAttempted,
            BigDecimal takedownAccuracyPct,
            BigDecimal takedownDefensePctAvg,
            Integer submissionAttempts,
            Integer controlSeconds
    ) {}

    public record CareerDto(
            BigDecimal sigStrikesPerMin,
            BigDecimal strikingAccuracyPct,
            BigDecimal strikesAbsorbedPerMin,
            BigDecimal strikingDefensePct,
            BigDecimal takedownsPer15,
            BigDecimal takedownAccuracyPct,
            BigDecimal takedownDefensePct,
            BigDecimal submissionsPer15,
            BigDecimal knockdownsPer15,
            BigDecimal controlPerFight,
            BigDecimal avgFightTimeMin
    ) {}
}
