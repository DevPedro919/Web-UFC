package com.ufc.analytics.api.v1.dto;

import com.ufc.analytics.shared.domain.enums.FightMethod;
import com.ufc.analytics.shared.domain.enums.FightResult;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;
import java.util.List;

public record FightIngestRequest(
        @NotBlank String source,
        @NotEmpty @Valid List<FightRow> fights
) {
    public record FightRow(
            @NotBlank String athletePublicId,
            @NotBlank String opponentName,
            @NotBlank String eventName,
            LocalDate eventDate,
            String division,
            String promotion,
            @NotNull FightResult result,
            FightMethod method,
            Integer roundEnded,
            String timeEnded,
            Boolean ufcFight,
            Boolean contenderSeries,
            Boolean titleFight,
            Boolean interimTitle,
            String sourceUrl
    ) {}
}
