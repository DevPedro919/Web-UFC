package com.ufc.analytics.api.v1.dto;

import com.ufc.analytics.shared.domain.enums.AthleteStatus;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public record AthleteDto(
        String publicId,
        String name,
        String nickname,
        String nationality,
        LocalDate birthDate,
        Integer age,
        BigDecimal heightCm,
        BigDecimal weightKg,
        BigDecimal reachCm,
        String division,
        String stance,
        String fightingStyle,
        String team,
        String birthplace,
        AthleteStatus status,
        RecordDto record,
        Boolean champion,
        Boolean formerChampion,
        Integer rankingPosition,
        String photoUrl,
        String photoLicense,
        String biography,
        ApiResponse.ProvenanceDto provenance,
        Instant updatedAt
) {
    public record RecordDto(Integer wins, Integer losses, Integer draws, Integer noContests) {}
}
