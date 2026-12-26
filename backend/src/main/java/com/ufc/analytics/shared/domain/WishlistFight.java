package com.ufc.analytics.shared.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "wishlist_fights")
public class WishlistFight {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "public_id", nullable = false, unique = true, length = 36)
    private String publicId;

    @Column(name = "owner_key", nullable = false, length = 60)
    private String ownerKey = "local";

    @Column(name = "fighter_a_public_id", length = 36)
    private String fighterAPublicId;

    @Column(name = "fighter_a_name", nullable = false, length = 160)
    private String fighterAName;

    @Column(name = "fighter_b_public_id", length = 36)
    private String fighterBPublicId;

    @Column(name = "fighter_b_name", nullable = false, length = 160)
    private String fighterBName;

    @Column(length = 100)
    private String division;

    @Column(nullable = false)
    private Integer hype = 3;

    /** SONHO | ANUNCIADA | ACONTECEU */
    @Column(nullable = false, length = 20)
    private String status = "SONHO";

    @Column(length = 500)
    private String note;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getPublicId() { return publicId; }
    public void setPublicId(String publicId) { this.publicId = publicId; }
    public String getOwnerKey() { return ownerKey; }
    public void setOwnerKey(String ownerKey) { this.ownerKey = ownerKey; }
    public String getFighterAPublicId() { return fighterAPublicId; }
    public void setFighterAPublicId(String fighterAPublicId) { this.fighterAPublicId = fighterAPublicId; }
    public String getFighterAName() { return fighterAName; }
    public void setFighterAName(String fighterAName) { this.fighterAName = fighterAName; }
    public String getFighterBPublicId() { return fighterBPublicId; }
    public void setFighterBPublicId(String fighterBPublicId) { this.fighterBPublicId = fighterBPublicId; }
    public String getFighterBName() { return fighterBName; }
    public void setFighterBName(String fighterBName) { this.fighterBName = fighterBName; }
    public String getDivision() { return division; }
    public void setDivision(String division) { this.division = division; }
    public Integer getHype() { return hype; }
    public void setHype(Integer hype) { this.hype = hype; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getNote() { return note; }
    public void setNote(String note) { this.note = note; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
