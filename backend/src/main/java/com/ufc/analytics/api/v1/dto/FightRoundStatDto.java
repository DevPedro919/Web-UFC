package com.ufc.analytics.api.v1.dto;

import java.math.BigDecimal;

public record FightRoundStatDto(
        Integer roundNumber,
        Integer significantStrikesLanded,
        Integer significantStrikesAttempted,
        BigDecimal significantStrikeAccuracy,
        Integer totalStrikesLanded,
        Integer totalStrikesAttempted,
        Integer knockdowns,
        BigDecimal strikeDefensePct,
        Integer takedownsLanded,
        Integer takedownsAttempted,
        BigDecimal takedownDefensePct,
        Integer submissionAttempts,
        Integer controlSeconds
) {}
