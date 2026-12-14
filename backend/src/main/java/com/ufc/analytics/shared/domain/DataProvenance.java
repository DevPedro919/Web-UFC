package com.ufc.analytics.shared.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.time.Instant;

@Embeddable
public class DataProvenance {

    @Column(name = "source_name")
    private String sourceName;

    @Column(name = "source_url", length = 500)
    private String sourceUrl;

    @Column(name = "collected_at")
    private Instant collectedAt;

    @Column(name = "validated_at")
    private Instant validatedAt;

    public DataProvenance() {}

    public DataProvenance(String sourceName, String sourceUrl, Instant collectedAt, Instant validatedAt) {
        this.sourceName = sourceName;
        this.sourceUrl = sourceUrl;
        this.collectedAt = collectedAt;
        this.validatedAt = validatedAt;
    }

    public String getSourceName() { return sourceName; }
    public void setSourceName(String sourceName) { this.sourceName = sourceName; }
    public String getSourceUrl() { return sourceUrl; }
    public void setSourceUrl(String sourceUrl) { this.sourceUrl = sourceUrl; }
    public Instant getCollectedAt() { return collectedAt; }
    public void setCollectedAt(Instant collectedAt) { this.collectedAt = collectedAt; }
    public Instant getValidatedAt() { return validatedAt; }
    public void setValidatedAt(Instant validatedAt) { this.validatedAt = validatedAt; }
}
