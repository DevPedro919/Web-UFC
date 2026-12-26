package com.ufc.analytics.shared.domain;

import jakarta.persistence.*;
import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(name = "upcoming_fights")
public class UpcomingFight {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "public_id", nullable = false, unique = true, length = 80)
    private String publicId;
    @Column(name = "event_public_id", length = 80)
    private String eventPublicId;
    @Column(name = "event_name", nullable = false, length = 160)
    private String eventName;
    @Column(name = "event_date")
    private LocalDate eventDate;
    @Column(length = 120) private String city;
    @Column(length = 120) private String country;
    @Column(name = "arena_name", length = 160)
    private String arenaName;
    @Column(name = "fighter_a_name", nullable = false, length = 160)
    private String fighterAName;
    @Column(name = "fighter_a_public_id", length = 80)
    private String fighterAPublicId;
    @Column(name = "fighter_a_photo_url", length = 500)
    private String fighterAPhotoUrl;
    @Column(name = "fighter_b_name", nullable = false, length = 160)
    private String fighterBName;
    @Column(name = "fighter_b_public_id", length = 80)
    private String fighterBPublicId;
    @Column(name = "fighter_b_photo_url", length = 500)
    private String fighterBPhotoUrl;
    @Column(length = 100) private String division;
    @Column(name = "scheduled_rounds") private Integer scheduledRounds;
    @Column(name = "bout_order") private Integer boutOrder;
    @Column(name = "title_fight") private Boolean titleFight;
    @Column(name = "source_name", length = 120) private String sourceName;
    @Column(name = "source_url", length = 500) private String sourceUrl;
    @Column(name = "created_at", nullable = false) private Instant createdAt = Instant.now();
    @Column(name = "updated_at", nullable = false) private Instant updatedAt = Instant.now();

    public Long getId() { return id; }
    public String getPublicId() { return publicId; }
    public void setPublicId(String publicId) { this.publicId = publicId; }
    public String getEventPublicId() { return eventPublicId; }
    public void setEventPublicId(String eventPublicId) { this.eventPublicId = eventPublicId; }
    public String getEventName() { return eventName; }
    public void setEventName(String eventName) { this.eventName = eventName; }
    public LocalDate getEventDate() { return eventDate; }
    public void setEventDate(LocalDate eventDate) { this.eventDate = eventDate; }
    public String getCity() { return city; }
    public void setCity(String city) { this.city = city; }
    public String getCountry() { return country; }
    public void setCountry(String country) { this.country = country; }
    public String getArenaName() { return arenaName; }
    public void setArenaName(String arenaName) { this.arenaName = arenaName; }
    public String getFighterAName() { return fighterAName; }
    public void setFighterAName(String fighterAName) { this.fighterAName = fighterAName; }
    public String getFighterAPublicId() { return fighterAPublicId; }
    public void setFighterAPublicId(String fighterAPublicId) { this.fighterAPublicId = fighterAPublicId; }
    public String getFighterAPhotoUrl() { return fighterAPhotoUrl; }
    public void setFighterAPhotoUrl(String fighterAPhotoUrl) { this.fighterAPhotoUrl = fighterAPhotoUrl; }
    public String getFighterBName() { return fighterBName; }
    public void setFighterBName(String fighterBName) { this.fighterBName = fighterBName; }
    public String getFighterBPublicId() { return fighterBPublicId; }
    public void setFighterBPublicId(String fighterBPublicId) { this.fighterBPublicId = fighterBPublicId; }
    public String getFighterBPhotoUrl() { return fighterBPhotoUrl; }
    public void setFighterBPhotoUrl(String fighterBPhotoUrl) { this.fighterBPhotoUrl = fighterBPhotoUrl; }
    public String getDivision() { return division; }
    public void setDivision(String division) { this.division = division; }
    public Integer getScheduledRounds() { return scheduledRounds; }
    public void setScheduledRounds(Integer scheduledRounds) { this.scheduledRounds = scheduledRounds; }
    public Integer getBoutOrder() { return boutOrder; }
    public void setBoutOrder(Integer boutOrder) { this.boutOrder = boutOrder; }
    public Boolean getTitleFight() { return titleFight; }
    public void setTitleFight(Boolean titleFight) { this.titleFight = titleFight; }
    public String getSourceName() { return sourceName; }
    public void setSourceName(String sourceName) { this.sourceName = sourceName; }
    public String getSourceUrl() { return sourceUrl; }
    public void setSourceUrl(String sourceUrl) { this.sourceUrl = sourceUrl; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
