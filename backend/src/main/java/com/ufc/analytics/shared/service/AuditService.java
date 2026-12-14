package com.ufc.analytics.shared.service;

import com.ufc.analytics.shared.domain.AuditEntry;
import com.ufc.analytics.shared.domain.FieldOverride;
import com.ufc.analytics.shared.repository.AuditEntryRepository;
import com.ufc.analytics.shared.repository.FieldOverrideRepository;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class AuditService {
    private final AuditEntryRepository auditRepository;
    private final FieldOverrideRepository overrideRepository;

    public AuditService(AuditEntryRepository auditRepository, FieldOverrideRepository overrideRepository) {
        this.auditRepository = auditRepository;
        this.overrideRepository = overrideRepository;
    }

    public boolean isOverridden(String entityType, String publicId, String field) {
        return overrideRepository.findByEntityTypeAndEntityPublicIdAndFieldName(entityType, publicId, field).isPresent();
    }

    public void recordChange(String entityType, String publicId, String field, String oldValue, String newValue, String reason, String actor, boolean manualOverride) {
        if (Objects.equals(oldValue, newValue)) return;
        AuditEntry e = new AuditEntry();
        e.setEntityType(entityType);
        e.setEntityPublicId(publicId);
        e.setFieldName(field);
        e.setOldValue(oldValue);
        e.setNewValue(newValue);
        e.setReason(reason);
        e.setActor(actor == null || actor.isBlank() ? "system" : actor.trim());
        e.setCreatedAt(Instant.now());
        auditRepository.save(e);

        if (manualOverride) {
            FieldOverride ov = overrideRepository.findByEntityTypeAndEntityPublicIdAndFieldName(entityType, publicId, field)
                    .orElseGet(FieldOverride::new);
            ov.setEntityType(entityType);
            ov.setEntityPublicId(publicId);
            ov.setFieldName(field);
            ov.setOverrideValue(newValue);
            ov.setReason(reason);
            ov.setActor(e.getActor());
            ov.setUpdatedAt(Instant.now());
            overrideRepository.save(ov);
        }
    }

    @Transactional(readOnly = true)
    public List<AuditEntry> history(String entityType, String publicId) {
        return auditRepository.findByEntityTypeAndEntityPublicIdOrderByCreatedAtDesc(entityType, publicId);
    }

    @Transactional(readOnly = true)
    public List<FieldOverride> overrides(String entityType, String publicId) {
        return overrideRepository.findByEntityTypeAndEntityPublicId(entityType, publicId);
    }
}
