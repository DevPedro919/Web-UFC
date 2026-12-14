package com.ufc.analytics.shared.domain;

import jakarta.persistence.AttributeOverride;
import jakarta.persistence.AttributeOverrides;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "arenas")
public class Arena {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 80)
    private String publicId;

    @Column(nullable = false, length = 160)
    private String name;

    @Column(length = 120)
    private String city;

    @Column(length = 120)
    private String country;

    private Integer capacity;

    @Column(length = 500)
    private String structure;

    @Column(name = "ufc_events_count")
    private Integer ufcEventsCount;

    @Embedded
    @AttributeOverrides({
            @AttributeOverride(name = "sourceName", column = @Column(name = "source_name")),
            @AttributeOverride(name = "sourceUrl", column = @Column(name = "source_url")),
            @AttributeOverride(name = "collectedAt", column = @Column(name = "collected_at")),
            @AttributeOverride(name = "validatedAt", column = @Column(name = "validated_at"))
    })
    private DataProvenance provenance;

    @Column(name = "metadata_json", columnDefinition = "TEXT")
    private String metadataJson;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    public Long getId() { return id; }
    public String getPublicId() { return publicId; }
    public void setPublicId(String publicId) { this.publicId = publicId; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getCity() { return city; }
    public void setCity(String city) { this.city = city; }
    public String getCountry() { return country; }
    public void setCountry(String country) { this.country = country; }
    public Integer getCapacity() { return capacity; }
    public void setCapacity(Integer capacity) { this.capacity = capacity; }
    public String getStructure() { return structure; }
    public void setStructure(String structure) { this.structure = structure; }
    public Integer getUfcEventsCount() { return ufcEventsCount; }
    public void setUfcEventsCount(Integer ufcEventsCount) { this.ufcEventsCount = ufcEventsCount; }
    public DataProvenance getProvenance() { return provenance; }
    public void setProvenance(DataProvenance provenance) { this.provenance = provenance; }
    public String getMetadataJson() { return metadataJson; }
    public void setMetadataJson(String metadataJson) { this.metadataJson = metadataJson; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
