package com.ufc.analytics.shared.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "athlete_career_stats")
public class AthleteCareerStat {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "athlete_id", nullable = false, unique = true)
    private Athlete athlete;

    @Column(name = "sig_strikes_per_min")
    private BigDecimal sigStrikesPerMin;

    @Column(name = "striking_accuracy")
    private BigDecimal strikingAccuracy;

    @Column(name = "strikes_absorbed_per_min")
    private BigDecimal strikesAbsorbedPerMin;

    @Column(name = "striking_defense")
    private BigDecimal strikingDefense;

    @Column(name = "takedowns_per_15")
    private BigDecimal takedownsPer15;

    @Column(name = "takedown_accuracy")
    private BigDecimal takedownAccuracy;

    @Column(name = "takedown_defense")
    private BigDecimal takedownDefense;

    @Column(name = "submissions_per_15")
    private BigDecimal submissionsPer15;

    @Column(name = "knockdowns_per_15")
    private BigDecimal knockdownsPer15;

    @Column(name = "control_per_fight")
    private BigDecimal controlPerFight;

    @Column(name = "avg_fight_time_min")
    private BigDecimal avgFightTimeMin;

    @Column(name = "source_name")
    private String sourceName;

    @Column(name = "collected_at")
    private Instant collectedAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    public Long getId() { return id; }
    public Athlete getAthlete() { return athlete; }
    public void setAthlete(Athlete athlete) { this.athlete = athlete; }
    public BigDecimal getSigStrikesPerMin() { return sigStrikesPerMin; }
    public void setSigStrikesPerMin(BigDecimal sigStrikesPerMin) { this.sigStrikesPerMin = sigStrikesPerMin; }
    public BigDecimal getStrikingAccuracy() { return strikingAccuracy; }
    public void setStrikingAccuracy(BigDecimal strikingAccuracy) { this.strikingAccuracy = strikingAccuracy; }
    public BigDecimal getStrikesAbsorbedPerMin() { return strikesAbsorbedPerMin; }
    public void setStrikesAbsorbedPerMin(BigDecimal strikesAbsorbedPerMin) { this.strikesAbsorbedPerMin = strikesAbsorbedPerMin; }
    public BigDecimal getStrikingDefense() { return strikingDefense; }
    public void setStrikingDefense(BigDecimal strikingDefense) { this.strikingDefense = strikingDefense; }
    public BigDecimal getTakedownsPer15() { return takedownsPer15; }
    public void setTakedownsPer15(BigDecimal takedownsPer15) { this.takedownsPer15 = takedownsPer15; }
    public BigDecimal getTakedownAccuracy() { return takedownAccuracy; }
    public void setTakedownAccuracy(BigDecimal takedownAccuracy) { this.takedownAccuracy = takedownAccuracy; }
    public BigDecimal getTakedownDefense() { return takedownDefense; }
    public void setTakedownDefense(BigDecimal takedownDefense) { this.takedownDefense = takedownDefense; }
    public BigDecimal getSubmissionsPer15() { return submissionsPer15; }
    public void setSubmissionsPer15(BigDecimal submissionsPer15) { this.submissionsPer15 = submissionsPer15; }
    public BigDecimal getKnockdownsPer15() { return knockdownsPer15; }
    public void setKnockdownsPer15(BigDecimal knockdownsPer15) { this.knockdownsPer15 = knockdownsPer15; }
    public BigDecimal getControlPerFight() { return controlPerFight; }
    public void setControlPerFight(BigDecimal controlPerFight) { this.controlPerFight = controlPerFight; }
    public BigDecimal getAvgFightTimeMin() { return avgFightTimeMin; }
    public void setAvgFightTimeMin(BigDecimal avgFightTimeMin) { this.avgFightTimeMin = avgFightTimeMin; }
    public String getSourceName() { return sourceName; }
    public void setSourceName(String sourceName) { this.sourceName = sourceName; }
    public Instant getCollectedAt() { return collectedAt; }
    public void setCollectedAt(Instant collectedAt) { this.collectedAt = collectedAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
