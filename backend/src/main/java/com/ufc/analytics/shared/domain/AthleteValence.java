package com.ufc.analytics.shared.domain;

import com.ufc.analytics.shared.domain.enums.ValenceLevelConfidence;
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

@Entity
@Table(name = "athlete_valences")
public class AthleteValence {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "athlete_id")
    private Athlete athlete;

    private Integer boxing;
    private Integer muayThai;
    private Integer wrestling;
    private Integer jiuJitsu;
    private Integer takedownDefense;
    private Integer stamina;
    private Integer strikingDefense;
    private Integer knockoutPower;

    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private ValenceLevelConfidence confidence;

    @Column(length = 80)
    private String methodologyVersion;

    @Column(length = 80)
    private String modelVersion;

    @Column(name = "calculated_at")
    private Instant calculatedAt;

    @Column(length = 500)
    private String notes;

    public Long getId() { return id; }
    public Athlete getAthlete() { return athlete; }
    public void setAthlete(Athlete athlete) { this.athlete = athlete; }
    public Integer getBoxing() { return boxing; }
    public void setBoxing(Integer boxing) { this.boxing = boxing; }
    public Integer getMuayThai() { return muayThai; }
    public void setMuayThai(Integer muayThai) { this.muayThai = muayThai; }
    public Integer getWrestling() { return wrestling; }
    public void setWrestling(Integer wrestling) { this.wrestling = wrestling; }
    public Integer getJiuJitsu() { return jiuJitsu; }
    public void setJiuJitsu(Integer jiuJitsu) { this.jiuJitsu = jiuJitsu; }
    public Integer getTakedownDefense() { return takedownDefense; }
    public void setTakedownDefense(Integer takedownDefense) { this.takedownDefense = takedownDefense; }
    public Integer getStamina() { return stamina; }
    public void setStamina(Integer stamina) { this.stamina = stamina; }
    public Integer getStrikingDefense() { return strikingDefense; }
    public void setStrikingDefense(Integer strikingDefense) { this.strikingDefense = strikingDefense; }
    public Integer getKnockoutPower() { return knockoutPower; }
    public void setKnockoutPower(Integer knockoutPower) { this.knockoutPower = knockoutPower; }
    public ValenceLevelConfidence getConfidence() { return confidence; }
    public void setConfidence(ValenceLevelConfidence confidence) { this.confidence = confidence; }
    public String getMethodologyVersion() { return methodologyVersion; }
    public void setMethodologyVersion(String methodologyVersion) { this.methodologyVersion = methodologyVersion; }
    public String getModelVersion() { return modelVersion; }
    public void setModelVersion(String modelVersion) { this.modelVersion = modelVersion; }
    public Instant getCalculatedAt() { return calculatedAt; }
    public void setCalculatedAt(Instant calculatedAt) { this.calculatedAt = calculatedAt; }
    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }
}
