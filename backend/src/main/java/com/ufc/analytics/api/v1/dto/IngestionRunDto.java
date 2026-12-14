package com.ufc.analytics.api.v1.dto;

import java.time.Instant;

public record IngestionRunDto(
        Long id,
        String source,
        String status,
        Instant startedAt,
        Instant finishedAt,
        Integer totalRead,
        Integer createdCount,
        Integer updatedCount,
        Integer skippedCount,
        Integer conflictCount,
        String message
) {
    public static IngestionRunDto from(com.ufc.analytics.shared.domain.IngestionRun r) {
        return new IngestionRunDto(r.getId(), r.getSource(), r.getStatus(), r.getStartedAt(), r.getFinishedAt(),
                r.getTotalRead(), r.getCreatedCount(), r.getUpdatedCount(), r.getSkippedCount(), r.getConflictCount(), r.getMessage());
    }
}
