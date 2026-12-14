package com.ufc.analytics.api.v1.dto;

import java.time.Instant;

public record DataConflictDto(Long id, String entityType, String entityPublicId, String fieldName,
                              String existingSource, String existingValue, String incomingSource, String incomingValue,
                              String status, String resolutionNote, Instant createdAt, Instant resolvedAt) {
    public static DataConflictDto from(com.ufc.analytics.shared.domain.DataConflict c) {
        return new DataConflictDto(c.getId(), c.getEntityType(), c.getEntityPublicId(), c.getFieldName(),
                c.getExistingSource(), c.getExistingValue(), c.getIncomingSource(), c.getIncomingValue(),
                c.getStatus(), c.getResolutionNote(), c.getCreatedAt(), c.getResolvedAt());
    }
}
