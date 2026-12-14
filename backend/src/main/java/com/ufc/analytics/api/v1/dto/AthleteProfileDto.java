package com.ufc.analytics.api.v1.dto;

import java.util.List;

public record AthleteProfileDto(
        AthleteDto athlete,
        List<FightRecordDto> recentFights,
        ValenceDto valences,
        List<RankingEntryDto> rankingHistory
) {}
