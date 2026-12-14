package com.ufc.analytics.shared.domain;

import com.ufc.analytics.shared.domain.enums.FightMethod;
import com.ufc.analytics.shared.domain.enums.FightResult;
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
@Table(name = "fight_records")
public class FightRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 80)
    private String publicId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "athlete_id")
    private Athlete athlete;

    @Column(name = "opponent_name", nullable = false, length = 160)
    private String opponentName;

    @Column(name = "event_name", length = 160)
    private String eventName;

    @Column(name = "event_date")
    private LocalDate eventDate;

    @Column(length = 80)
    private String division;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private FightResult result;

    @Enumerated(EnumType.STRING)
    @Column(length = 40)
    private FightMethod method;

    @Column(name = "round_ended")
    private Integer roundEnded;

    @Column(name = "time_ended", length = 20)
    private String timeEnded;

    @Column(name = "is_ufc_fight")
    private Boolean isUfcFight;

    @Column(name = "contender_series")
    private Boolean contenderSeries;

    @Column(length = 120)
    private String promotion;

    @Column(name = "title_fight")
    private Boolean titleFight;

    @Column(name = "interim_title")
    private Boolean interimTitle;

    @Column(name = "source_name")
    private String sourceName;

    @Column(name = "source_url", length = 500)
    private String sourceUrl;

    @Column(name = "collected_at")
    private Instant collectedAt;

    @Column(name = "validated_at")
    private Instant validatedAt;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    public Long getId() { return id; }
    public String getPublicId() { return publicId; }
    public void setPublicId(String publicId) { this.publicId = publicId; }
    public Athlete getAthlete() { return athlete; }
    public void setAthlete(Athlete athlete) { this.athlete = athlete; }
    public String getOpponentName() { return opponentName; }
    public void setOpponentName(String opponentName) { this.opponentName = opponentName; }
    public String getEventName() { return eventName; }
    public void setEventName(String eventName) { this.eventName = eventName; }
    public LocalDate getEventDate() { return eventDate; }
    public void setEventDate(LocalDate eventDate) { this.eventDate = eventDate; }
    public String getDivision() { return division; }
    public void setDivision(String division) { this.division = division; }
    public FightResult getResult() { return result; }
    public void setResult(FightResult result) { this.result = result; }
    public FightMethod getMethod() { return method; }
    public void setMethod(FightMethod method) { this.method = method; }
    public Integer getRoundEnded() { return roundEnded; }
    public void setRoundEnded(Integer roundEnded) { this.roundEnded = roundEnded; }
    public String getTimeEnded() { return timeEnded; }
    public void setTimeEnded(String timeEnded) { this.timeEnded = timeEnded; }
    public Boolean getIsUfcFight() { return isUfcFight; }
    public void setIsUfcFight(Boolean isUfcFight) { this.isUfcFight = isUfcFight; }
    public Boolean getContenderSeries() { return contenderSeries; }
    public void setContenderSeries(Boolean contenderSeries) { this.contenderSeries = contenderSeries; }
    public String getPromotion() { return promotion; }
    public void setPromotion(String promotion) { this.promotion = promotion; }
    public Boolean getTitleFight() { return titleFight; }
    public void setTitleFight(Boolean titleFight) { this.titleFight = titleFight; }
    public Boolean getInterimTitle() { return interimTitle; }
    public void setInterimTitle(Boolean interimTitle) { this.interimTitle = interimTitle; }
    public String getSourceName() { return sourceName; }
    public void setSourceName(String sourceName) { this.sourceName = sourceName; }
    public String getSourceUrl() { return sourceUrl; }
    public void setSourceUrl(String sourceUrl) { this.sourceUrl = sourceUrl; }
    public Instant getCollectedAt() { return collectedAt; }
    public void setCollectedAt(Instant collectedAt) { this.collectedAt = collectedAt; }
    public Instant getValidatedAt() { return validatedAt; }
    public void setValidatedAt(Instant validatedAt) { this.validatedAt = validatedAt; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}
