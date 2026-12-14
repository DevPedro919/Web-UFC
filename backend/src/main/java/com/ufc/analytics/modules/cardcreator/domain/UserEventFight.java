package com.ufc.analytics.modules.cardcreator.domain;

import com.ufc.analytics.shared.domain.Athlete;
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

@Entity
@Table(name = "user_event_fights")
public class UserEventFight {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 80)
    private String publicId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "event_card_id")
    private UserEventCard eventCard;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "fighter_a_id")
    private Athlete fighterA;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "fighter_b_id")
    private Athlete fighterB;

    @Enumerated(EnumType.STRING)
    @Column(name = "bout_type", length = 30)
    private BoutType boutType;

    @Column(name = "order_index")
    private Integer orderIndex;

    @Column(name = "scheduled_rounds")
    private Integer scheduledRounds;

    @Column(length = 100)
    private String division;

    @Column(name = "title_fight")
    private Boolean titleFight;

    @Column(name = "interim_title")
    private Boolean interimTitle;

    @Column(name = "fight_status", length = 30)
    private String fightStatus;

    @Column(name = "is_backup")
    private Boolean isBackup;

    @Column(name = "backup_priority", length = 20)
    private String backupPriority;

    public Long getId() { return id; }
    public String getPublicId() { return publicId; }
    public void setPublicId(String publicId) { this.publicId = publicId; }
    public UserEventCard getEventCard() { return eventCard; }
    public void setEventCard(UserEventCard eventCard) { this.eventCard = eventCard; }
    public Athlete getFighterA() { return fighterA; }
    public void setFighterA(Athlete fighterA) { this.fighterA = fighterA; }
    public Athlete getFighterB() { return fighterB; }
    public void setFighterB(Athlete fighterB) { this.fighterB = fighterB; }
    public BoutType getBoutType() { return boutType; }
    public void setBoutType(BoutType boutType) { this.boutType = boutType; }
    public Integer getOrderIndex() { return orderIndex; }
    public void setOrderIndex(Integer orderIndex) { this.orderIndex = orderIndex; }
    public Integer getScheduledRounds() { return scheduledRounds; }
    public void setScheduledRounds(Integer scheduledRounds) { this.scheduledRounds = scheduledRounds; }
    public String getDivision() { return division; }
    public void setDivision(String division) { this.division = division; }
    public Boolean getTitleFight() { return titleFight; }
    public void setTitleFight(Boolean titleFight) { this.titleFight = titleFight; }
    public Boolean getInterimTitle() { return interimTitle; }
    public void setInterimTitle(Boolean interimTitle) { this.interimTitle = interimTitle; }
    public String getFightStatus() { return fightStatus; }
    public void setFightStatus(String fightStatus) { this.fightStatus = fightStatus; }
    public Boolean getIsBackup() { return isBackup; }
    public void setIsBackup(Boolean isBackup) { this.isBackup = isBackup; }
    public String getBackupPriority() { return backupPriority; }
    public void setBackupPriority(String backupPriority) { this.backupPriority = backupPriority; }
}
