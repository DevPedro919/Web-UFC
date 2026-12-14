package com.ufc.analytics.shared.domain;

import com.ufc.analytics.shared.domain.enums.RankingType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(name = "ranking_entries")
public class RankingEntry {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "athlete_id")
    private Athlete athlete;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private RankingType type;

    @Column(length = 80)
    private String division;

    @Column(name = "ranking_position")
    private Integer position;

    private Boolean champion;
    private Boolean formerChampion;

    @Column(name = "effective_date")
    private LocalDate effectiveDate;

    @Column(name = "source_name")
    private String sourceName;

    @Column(name = "source_url", length = 500)
    private String sourceUrl;

    @Column(name = "collected_at")
    private Instant collectedAt;

    @Column(name = "validated_at")
    private Instant validatedAt;

    public Long getId() { return id; }
    public Athlete getAthlete() { return athlete; }
    public void setAthlete(Athlete athlete) { this.athlete = athlete; }
    public RankingType getType() { return type; }
    public void setType(RankingType type) { this.type = type; }
    public String getDivision() { return division; }
    public void setDivision(String division) { this.division = division; }
    public Integer getPosition() { return position; }
    public void setPosition(Integer position) { this.position = position; }
    public Boolean getChampion() { return champion; }
    public void setChampion(Boolean champion) { this.champion = champion; }
    public Boolean getFormerChampion() { return formerChampion; }
    public void setFormerChampion(Boolean formerChampion) { this.formerChampion = formerChampion; }
    public LocalDate getEffectiveDate() { return effectiveDate; }
    public void setEffectiveDate(LocalDate effectiveDate) { this.effectiveDate = effectiveDate; }
    public String getSourceName() { return sourceName; }
    public void setSourceName(String sourceName) { this.sourceName = sourceName; }
    public String getSourceUrl() { return sourceUrl; }
    public void setSourceUrl(String sourceUrl) { this.sourceUrl = sourceUrl; }
    public Instant getCollectedAt() { return collectedAt; }
    public void setCollectedAt(Instant collectedAt) { this.collectedAt = collectedAt; }
    public Instant getValidatedAt() { return validatedAt; }
    public void setValidatedAt(Instant validatedAt) { this.validatedAt = validatedAt; }
}
