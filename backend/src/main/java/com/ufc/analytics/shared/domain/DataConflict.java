package com.ufc.analytics.shared.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "data_conflicts")
public class DataConflict {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 80)
    private String entityType;
    @Column(nullable = false, length = 80)
    private String entityPublicId;
    @Column(nullable = false, length = 80)
    private String fieldName;
    @Column(length = 120)
    private String existingSource;
    @Column(columnDefinition = "TEXT")
    private String existingValue;
    @Column(length = 120)
    private String incomingSource;
    @Column(columnDefinition = "TEXT")
    private String incomingValue;
    @Column(nullable = false, length = 40)
    private String status = "OPEN"; // OPEN/RESOLVED/IGNORED
    @Column(columnDefinition = "TEXT")
    private String resolutionNote;
    @Column(nullable = false)
    private Instant createdAt = Instant.now();
    private Instant resolvedAt;

    public Long getId() { return id; }
    public String getEntityType() { return entityType; }
    public void setEntityType(String entityType) { this.entityType = entityType; }
    public String getEntityPublicId() { return entityPublicId; }
    public void setEntityPublicId(String entityPublicId) { this.entityPublicId = entityPublicId; }
    public String getFieldName() { return fieldName; }
    public void setFieldName(String fieldName) { this.fieldName = fieldName; }
    public String getExistingSource() { return existingSource; }
    public void setExistingSource(String existingSource) { this.existingSource = existingSource; }
    public String getExistingValue() { return existingValue; }
    public void setExistingValue(String existingValue) { this.existingValue = existingValue; }
    public String getIncomingSource() { return incomingSource; }
    public void setIncomingSource(String incomingSource) { this.incomingSource = incomingSource; }
    public String getIncomingValue() { return incomingValue; }
    public void setIncomingValue(String incomingValue) { this.incomingValue = incomingValue; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getResolutionNote() { return resolutionNote; }
    public void setResolutionNote(String resolutionNote) { this.resolutionNote = resolutionNote; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
    public Instant getResolvedAt() { return resolvedAt; }
    public void setResolvedAt(Instant resolvedAt) { this.resolvedAt = resolvedAt; }
}
