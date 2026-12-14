package com.ufc.analytics.api.v1.dto;

import com.ufc.analytics.shared.domain.enums.FightMethod;
import com.ufc.analytics.shared.domain.enums.FightResult;
import java.time.LocalDate;

public record FightRecordDto(
        String publicId,
        String opponentName,
        String eventName,
        LocalDate eventDate,
        String division,
        String promotion,
        FightResult result,
        FightMethod method,
        String methodLabel,
        Integer roundEnded,
        String timeEnded,
        Boolean ufcFight,
        Boolean contenderSeries,
        Boolean titleFight,
        Boolean interimTitle,
        ApiResponse.ProvenanceDto provenance
) {}
