package com.ufc.analytics.api.v1.dto;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public record UpcomingEventDto(
        String eventPublicId,
        String eventName,
        LocalDate eventDate,
        String city,
        String country,
        String arenaName,
        String sourceName,
        long daysUntil,
        boolean lockedForPredictions,
        int totalFights,
        int predictedFights,
        List<UpcomingFightDto> fights
) {
    public record UpcomingFightDto(
            String publicId,
            String eventPublicId,
            String eventName,
            LocalDate eventDate,
            String city,
            String country,
            String arenaName,
            String fighterAName,
            String fighterAPublicId,
            String fighterAPhotoUrl,
            String fighterBName,
            String fighterBPublicId,
            String fighterBPhotoUrl,
            String division,
            Integer scheduledRounds,
            Integer boutOrder,
            Boolean titleFight,
            String sourceName,
            PredictionDto prediction
    ) {}

    public record PredictionDto(
            String publicId,
            String pickedWinnerPublicId,
            String pickedWinnerName,
            String predictedMethod,
            Integer predictedRound,
            String confidence,
            String notes,
            boolean locked,
            Instant lockedAt,
            Instant updatedAt
    ) {}

    public record SavePredictionRequest(
            String pickedWinnerPublicId,
            String predictedMethod,
            Integer predictedRound,
            String confidence,
            String notes
    ) {}
}
