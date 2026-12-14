package com.ufc.analytics.api.v1.dto;

import java.time.Instant;

public record AuditEntryDto(
        String entityType,
        String entityPublicId,
        String field,
        String oldValue,
        String newValue,
        String reason,
        String actor,
        Instant createdAt
) {
    public static AuditEntryDto from(com.ufc.analytics.shared.domain.AuditEntry e) {
        return new AuditEntryDto(e.getEntityType(), e.getEntityPublicId(), e.getFieldName(),
                e.getOldValue(), e.getNewValue(), e.getReason(), e.getActor(), e.getCreatedAt());
    }
}
