package com.ufc.analytics.api.v1.dto;

import java.time.LocalDate;
import java.util.List;

public record RecentEventDto(
        String name,
        LocalDate eventDate,
        String city,
        String country,
        String arenaName,
        List<FightDto> fights
) {
    public record FightDto(
            String fighterAName,
            String fighterAPublicId,
            String fighterAPhotoUrl,
            String fighterBName,
            String fighterBPublicId,
            String fighterBPhotoUrl,
            String winnerName,
            String winnerPublicId,
            String result,
            String method,
            String methodLabel,
            Integer roundEnded,
            String timeEnded,
            Boolean titleFight,
            String division
    ) {}
}
