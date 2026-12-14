package com.ufc.analytics.api.v1.dto;

import com.ufc.analytics.modules.cardcreator.domain.BoutType;
import com.ufc.analytics.shared.domain.enums.FightType;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public record EventCardDto(
        String publicId,
        String name,
        FightType type,
        LocalDate eventDate,
        String country,
        String city,
        String arenaPublicId,
        String arenaName,
        String notes,
        Integer version,
        Instant createdAt,
        Instant updatedAt,
        List<FightDto> fights
) {
    public record FightDto(
            String publicId,
            BoutType boutType,
            Integer orderIndex,
            Integer scheduledRounds,
            String division,
            Boolean titleFight,
            Boolean interimTitle,
            String fightStatus,
            Boolean isBackup,
            String backupPriority,
            AthleteDto fighterA,
            AthleteDto fighterB
    ) {}

    public record FightRequest(
            @NotNull BoutType boutType,
            @NotNull Integer orderIndex,
            Integer scheduledRounds,
            @NotBlank String fighterAPublicId,
            @NotBlank String fighterBPublicId,
            String division,
            Boolean titleFight,
            Boolean interimTitle,
            String fightStatus,
            Boolean isBackup,
            String backupPriority
    ) {}

    public record UpsertRequest(
            @NotBlank @Size(max = 160) String name,
            FightType type,
            LocalDate eventDate,
            @Size(max = 120) String country,
            @Size(max = 120) String city,
            String arenaPublicId,
            @Size(max = 1000) String notes,
            @Valid List<FightRequest> fights
    ) {}
}
