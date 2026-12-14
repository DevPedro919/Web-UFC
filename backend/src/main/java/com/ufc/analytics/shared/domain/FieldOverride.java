package com.ufc.analytics.shared.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "field_overrides")
public class FieldOverride {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "entity_type", nullable = false, length = 80)
    private String entityType;

    @Column(name = "entity_public_id", nullable = false, length = 80)
    private String entityPublicId;

    @Column(name = "field_name", nullable = false, length = 120)
    private String fieldName;

    @Column(name = "override_value", length = 2000)
    private String overrideValue;

    @Column(length = 120)
    private String actor;

    @Column(length = 500)
    private String reason;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    public Long getId() { return id; }
    public String getEntityType() { return entityType; }
    public void setEntityType(String entityType) { this.entityType = entityType; }
    public String getEntityPublicId() { return entityPublicId; }
    public void setEntityPublicId(String entityPublicId) { this.entityPublicId = entityPublicId; }
    public String getFieldName() { return fieldName; }
    public void setFieldName(String fieldName) { this.fieldName = fieldName; }
    public String getOverrideValue() { return overrideValue; }
    public void setOverrideValue(String overrideValue) { this.overrideValue = overrideValue; }
    public String getActor() { return actor; }
    public void setActor(String actor) { this.actor = actor; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
