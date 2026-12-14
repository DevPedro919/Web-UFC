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

@Entity
@Table(name = "fight_round_stats")
public class FightRoundStat {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "fight_record_id")
    private FightRecord fightRecord;

    @Column(name = "round_number", nullable = false)
    private Integer roundNumber;

    // Striking (API-14)
    private Integer significantStrikesLanded;
    private Integer significantStrikesAttempted;
    private BigDecimal significantStrikeAccuracy; // 0-100
    private Integer totalStrikesLanded;
    private Integer totalStrikesAttempted;
    private Integer knockdowns;
    @Column(name = "strike_defense_pct")
    private BigDecimal strikeDefensePct;

    // Grappling (API-15)
    private Integer takedownsLanded;
    private Integer takedownsAttempted;
    @Column(name = "takedown_defense_pct")
    private BigDecimal takedownDefensePct;
    private Integer submissionAttempts;
    @Column(name = "control_seconds")
    private Integer controlSeconds;

    public Long getId() { return id; }
    public FightRecord getFightRecord() { return fightRecord; }
    public void setFightRecord(FightRecord fightRecord) { this.fightRecord = fightRecord; }
    public Integer getRoundNumber() { return roundNumber; }
    public void setRoundNumber(Integer roundNumber) { this.roundNumber = roundNumber; }
    public Integer getSignificantStrikesLanded() { return significantStrikesLanded; }
    public void setSignificantStrikesLanded(Integer significantStrikesLanded) { this.significantStrikesLanded = significantStrikesLanded; }
    public Integer getSignificantStrikesAttempted() { return significantStrikesAttempted; }
    public void setSignificantStrikesAttempted(Integer significantStrikesAttempted) { this.significantStrikesAttempted = significantStrikesAttempted; }
    public BigDecimal getSignificantStrikeAccuracy() { return significantStrikeAccuracy; }
    public void setSignificantStrikeAccuracy(BigDecimal significantStrikeAccuracy) { this.significantStrikeAccuracy = significantStrikeAccuracy; }
    public Integer getTotalStrikesLanded() { return totalStrikesLanded; }
    public void setTotalStrikesLanded(Integer totalStrikesLanded) { this.totalStrikesLanded = totalStrikesLanded; }
    public Integer getTotalStrikesAttempted() { return totalStrikesAttempted; }
    public void setTotalStrikesAttempted(Integer totalStrikesAttempted) { this.totalStrikesAttempted = totalStrikesAttempted; }
    public Integer getKnockdowns() { return knockdowns; }
    public void setKnockdowns(Integer knockdowns) { this.knockdowns = knockdowns; }
    public BigDecimal getStrikeDefensePct() { return strikeDefensePct; }
    public void setStrikeDefensePct(BigDecimal strikeDefensePct) { this.strikeDefensePct = strikeDefensePct; }
    public Integer getTakedownsLanded() { return takedownsLanded; }
    public void setTakedownsLanded(Integer takedownsLanded) { this.takedownsLanded = takedownsLanded; }
    public Integer getTakedownsAttempted() { return takedownsAttempted; }
    public void setTakedownsAttempted(Integer takedownsAttempted) { this.takedownsAttempted = takedownsAttempted; }
    public BigDecimal getTakedownDefensePct() { return takedownDefensePct; }
    public void setTakedownDefensePct(BigDecimal takedownDefensePct) { this.takedownDefensePct = takedownDefensePct; }
    public Integer getSubmissionAttempts() { return submissionAttempts; }
    public void setSubmissionAttempts(Integer submissionAttempts) { this.submissionAttempts = submissionAttempts; }
    public Integer getControlSeconds() { return controlSeconds; }
    public void setControlSeconds(Integer controlSeconds) { this.controlSeconds = controlSeconds; }
}
