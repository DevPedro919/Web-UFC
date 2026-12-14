package com.ufc.analytics.api.v1.dto;

import com.ufc.analytics.shared.domain.enums.RankingType;
import java.time.LocalDate;

public record RankingEntryDto(
        RankingType type,
        String division,
        Integer position,
        Boolean champion,
        Boolean formerChampion,
        LocalDate effectiveDate,
        ApiResponse.ProvenanceDto provenance
) {}
