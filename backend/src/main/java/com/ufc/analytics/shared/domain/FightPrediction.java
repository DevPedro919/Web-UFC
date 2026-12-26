package com.ufc.analytics.shared.domain;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "fight_predictions")
public class FightPrediction {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "public_id", nullable = false, unique = true, length = 80)
    private String publicId;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "upcoming_fight_id", nullable = false)
    private UpcomingFight upcomingFight;
    @Column(name = "picked_winner_public_id", length = 80)
    private String pickedWinnerPublicId;
    @Column(name = "picked_winner_name", length = 160)
    private String pickedWinnerName;
    @Column(name = "predicted_method", length = 40)
    private String predictedMethod; // DECISION | KO_TKO | SUBMISSION
    @Column(name = "predicted_round")
    private Integer predictedRound; // null for decision
    @Column(length = 20)
    private String confidence; // LOW | MEDIUM | HIGH
    @Column(length = 1000)
    private String notes;
    @Column(nullable = false)
    private boolean locked = false;
    @Column(name = "locked_at")
    private Instant lockedAt;
    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    public Long getId() { return id; }
    public String getPublicId() { return publicId; }
    public void setPublicId(String publicId) { this.publicId = publicId; }
    public UpcomingFight getUpcomingFight() { return upcomingFight; }
    public void setUpcomingFight(UpcomingFight upcomingFight) { this.upcomingFight = upcomingFight; }
    public String getPickedWinnerPublicId() { return pickedWinnerPublicId; }
    public void setPickedWinnerPublicId(String pickedWinnerPublicId) { this.pickedWinnerPublicId = pickedWinnerPublicId; }
    public String getPickedWinnerName() { return pickedWinnerName; }
    public void setPickedWinnerName(String pickedWinnerName) { this.pickedWinnerName = pickedWinnerName; }
    public String getPredictedMethod() { return predictedMethod; }
    public void setPredictedMethod(String predictedMethod) { this.predictedMethod = predictedMethod; }
    public Integer getPredictedRound() { return predictedRound; }
    public void setPredictedRound(Integer predictedRound) { this.predictedRound = predictedRound; }
    public String getConfidence() { return confidence; }
    public void setConfidence(String confidence) { this.confidence = confidence; }
    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }
    public boolean isLocked() { return locked; }
    public void setLocked(boolean locked) { this.locked = locked; }
    public Instant getLockedAt() { return lockedAt; }
    public void setLockedAt(Instant lockedAt) { this.lockedAt = lockedAt; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
