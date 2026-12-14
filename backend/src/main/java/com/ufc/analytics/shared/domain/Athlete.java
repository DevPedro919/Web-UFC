package com.ufc.analytics.shared.domain;

import com.ufc.analytics.shared.domain.enums.AthleteStatus;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.AttributeOverrides;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(name = "athletes")
public class Athlete {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 80)
    private String publicId;

    @Column(nullable = false, length = 160)
    private String name;

    @Column(length = 120)
    private String nickname;

    @Column(length = 120)
    private String nationality;

    private LocalDate birthDate;

    @Column(name = "height_cm")
    private BigDecimal heightCm;

    @Column(name = "weight_kg")
    private BigDecimal weightKg;

    @Column(name = "reach_cm")
    private BigDecimal reachCm;

    @Column(length = 80)
    private String division;

    @Column(length = 40)
    private String stance;

    @Column(name = "fighting_style", length = 120)
    private String fightingStyle;

    @Column(length = 160)
    private String team;

    @Column(length = 200)
    private String birthplace;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private AthleteStatus status;

    private Integer wins;
    private Integer losses;
    private Integer draws;
    private Integer noContests;

    private Boolean champion;
    private Boolean formerChampion;

    private Integer rankingPosition;

    @Column(name = "photo_url", length = 500)
    private String photoUrl;

    @Column(name = "photo_license", length = 200)
    private String photoLicense;

    @Column(length = 2000)
    private String biography;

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
    public String getNickname() { return nickname; }
    public void setNickname(String nickname) { this.nickname = nickname; }
    public String getNationality() { return nationality; }
    public void setNationality(String nationality) { this.nationality = nationality; }
    public LocalDate getBirthDate() { return birthDate; }
    public void setBirthDate(LocalDate birthDate) { this.birthDate = birthDate; }
    public BigDecimal getHeightCm() { return heightCm; }
    public void setHeightCm(BigDecimal heightCm) { this.heightCm = heightCm; }
    public BigDecimal getWeightKg() { return weightKg; }
    public void setWeightKg(BigDecimal weightKg) { this.weightKg = weightKg; }
    public BigDecimal getReachCm() { return reachCm; }
    public void setReachCm(BigDecimal reachCm) { this.reachCm = reachCm; }
    public String getDivision() { return division; }
    public void setDivision(String division) { this.division = division; }
    public String getStance() { return stance; }
    public void setStance(String stance) { this.stance = stance; }
    public String getFightingStyle() { return fightingStyle; }
    public void setFightingStyle(String fightingStyle) { this.fightingStyle = fightingStyle; }
    public String getTeam() { return team; }
    public void setTeam(String team) { this.team = team; }
    public String getBirthplace() { return birthplace; }
    public void setBirthplace(String birthplace) { this.birthplace = birthplace; }
    public AthleteStatus getStatus() { return status; }
    public void setStatus(AthleteStatus status) { this.status = status; }
    public Integer getWins() { return wins; }
    public void setWins(Integer wins) { this.wins = wins; }
    public Integer getLosses() { return losses; }
    public void setLosses(Integer losses) { this.losses = losses; }
    public Integer getDraws() { return draws; }
    public void setDraws(Integer draws) { this.draws = draws; }
    public Integer getNoContests() { return noContests; }
    public void setNoContests(Integer noContests) { this.noContests = noContests; }
    public Boolean getChampion() { return champion; }
    public void setChampion(Boolean champion) { this.champion = champion; }
    public Boolean getFormerChampion() { return formerChampion; }
    public void setFormerChampion(Boolean formerChampion) { this.formerChampion = formerChampion; }
    public Integer getRankingPosition() { return rankingPosition; }
    public void setRankingPosition(Integer rankingPosition) { this.rankingPosition = rankingPosition; }
    public String getPhotoUrl() { return photoUrl; }
    public void setPhotoUrl(String photoUrl) { this.photoUrl = photoUrl; }
    public String getPhotoLicense() { return photoLicense; }
    public void setPhotoLicense(String photoLicense) { this.photoLicense = photoLicense; }
    public String getBiography() { return biography; }
    public void setBiography(String biography) { this.biography = biography; }
    public DataProvenance getProvenance() { return provenance; }
    public void setProvenance(DataProvenance provenance) { this.provenance = provenance; }
    public String getMetadataJson() { return metadataJson; }
    public void setMetadataJson(String metadataJson) { this.metadataJson = metadataJson; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
