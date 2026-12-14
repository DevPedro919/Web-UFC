package com.ufc.analytics.shared.service;

import com.ufc.analytics.shared.domain.Athlete;
import com.ufc.analytics.shared.domain.AuditEntry;
import com.ufc.analytics.shared.domain.DataConflict;
import com.ufc.analytics.shared.domain.FightRecord;
import com.ufc.analytics.shared.exception.ResourceNotFoundException;
import com.ufc.analytics.shared.repository.AthleteRepository;
import com.ufc.analytics.shared.repository.AthleteValenceRepository;
import com.ufc.analytics.shared.repository.AuditEntryRepository;
import com.ufc.analytics.shared.repository.DataConflictRepository;
import com.ufc.analytics.shared.repository.FightRecordRepository;
import com.ufc.analytics.shared.repository.RankingEntryRepository;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DataGovernanceService {
    private final DataConflictRepository conflictRepository;
    private final AthleteRepository athleteRepository;
    private final FightRecordRepository fightRecordRepository;
    private final RankingEntryRepository rankingEntryRepository;
    private final AthleteValenceRepository valenceRepository;
    private final AuditEntryRepository auditRepository;

    public DataGovernanceService(DataConflictRepository conflictRepository,
                                 AthleteRepository athleteRepository,
                                 FightRecordRepository fightRecordRepository,
                                 RankingEntryRepository rankingEntryRepository,
                                 AthleteValenceRepository valenceRepository,
                                 AuditEntryRepository auditRepository) {
        this.conflictRepository = conflictRepository;
        this.athleteRepository = athleteRepository;
        this.fightRecordRepository = fightRecordRepository;
        this.rankingEntryRepository = rankingEntryRepository;
        this.valenceRepository = valenceRepository;
        this.auditRepository = auditRepository;
    }

    @Transactional
    public DataConflict resolveConflict(Long id, String action, String actor, String note) {
        DataConflict c = conflictRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Conflito não encontrado: " + id));
        if (!"OPEN".equals(c.getStatus())) return c;
        String a = action == null ? "ignore" : action.trim().toLowerCase();
        if ("accept_incoming".equals(a) || "accept".equals(a)) {
            applyIncoming(c, actor, note);
            c.setStatus("RESOLVED");
            c.setResolutionNote(note == null ? "incoming aplicado" : note);
        } else if ("keep_existing".equals(a) || "ignore".equals(a)) {
            c.setStatus("IGNORED");
            c.setResolutionNote(note == null ? "mantido valor existente" : note);
        } else {
            throw new IllegalArgumentException("Ação inválida. Use accept_incoming ou keep_existing.");
        }
        c.setResolvedAt(Instant.now());
        return conflictRepository.save(c);
    }

    private void applyIncoming(DataConflict c, String actor, String note) {
        if (!"Athlete".equals(c.getEntityType())) return;
        Athlete a = athleteRepository.findByPublicId(c.getEntityPublicId())
                .orElseThrow(() -> new ResourceNotFoundException("Atleta não encontrado: " + c.getEntityPublicId()));
        String old = switch (c.getFieldName()) {
            case "nickname" -> { String o=a.getNickname(); a.setNickname(c.getIncomingValue()); yield o; }
            case "nationality" -> { String o=a.getNationality(); a.setNationality(c.getIncomingValue()); yield o; }
            case "division" -> { String o=a.getDivision(); a.setDivision(c.getIncomingValue()); yield o; }
            case "stance" -> { String o=a.getStance(); a.setStance(c.getIncomingValue()); yield o; }
            case "status" -> { String o=a.getStatus()==null?null:a.getStatus().name(); a.setStatus(com.ufc.analytics.shared.domain.enums.AthleteStatus.valueOf(c.getIncomingValue())); yield o; }
            default -> null;
        };
        a.setUpdatedAt(Instant.now());
        athleteRepository.save(a);
        AuditEntry e = new AuditEntry();
        e.setEntityType(c.getEntityType()); e.setEntityPublicId(c.getEntityPublicId()); e.setFieldName(c.getFieldName());
        e.setOldValue(old); e.setNewValue(c.getIncomingValue()); e.setReason(note == null ? "resolução de conflito" : note);
        e.setActor(actor == null || actor.isBlank() ? "admin" : actor); e.setCreatedAt(Instant.now());
        auditRepository.save(e);
    }

    @Transactional
    public Map<String, Object> mergeAthletes(String targetId, String sourceId, String actor, String reason) {
        if (targetId == null || sourceId == null || targetId.equals(sourceId)) throw new IllegalArgumentException("Informe atletas diferentes.");
        Athlete target = athleteRepository.findByPublicId(targetId).orElseThrow(() -> new ResourceNotFoundException("Atleta alvo não encontrado: " + targetId));
        Athlete source = athleteRepository.findByPublicId(sourceId).orElseThrow(() -> new ResourceNotFoundException("Atleta origem não encontrado: " + sourceId));

        // merge simples: preenche campos ausentes do alvo
        if (isBlank(target.getNickname())) target.setNickname(source.getNickname());
        if (isBlank(target.getNationality())) target.setNationality(source.getNationality());
        if (isBlank(target.getDivision())) target.setDivision(source.getDivision());
        if (isBlank(target.getStance())) target.setStance(source.getStance());
        if (target.getBirthDate() == null) target.setBirthDate(source.getBirthDate());
        if (target.getHeightCm() == null) target.setHeightCm(source.getHeightCm());
        if (target.getReachCm() == null) target.setReachCm(source.getReachCm());
        if (target.getPhotoUrl() == null) { target.setPhotoUrl(source.getPhotoUrl()); target.setPhotoLicense(source.getPhotoLicense()); }
        target.setUpdatedAt(Instant.now());
        athleteRepository.save(target);

        // move refs
        int fights = 0;
        for (FightRecord f : fightRecordRepository.findByAthletePublicIdOrderByEventDateDesc(sourceId, org.springframework.data.domain.PageRequest.of(0, 500))) {
            f.setAthlete(target); fights++;
        }
        // rankings/valences: keep existing (simple)
        athleteRepository.delete(source);

        AuditEntry e = new AuditEntry();
        e.setEntityType("Athlete"); e.setEntityPublicId(targetId); e.setFieldName("merge");
        e.setOldValue(sourceId); e.setNewValue(targetId); e.setReason(reason == null ? "merge de duplicado/homônimo" : reason);
        e.setActor(actor == null || actor.isBlank() ? "admin" : actor); e.setCreatedAt(Instant.now());
        auditRepository.save(e);

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("targetPublicId", targetId);
        out.put("mergedSourcePublicId", sourceId);
        out.put("movedFightRecords", fights);
        out.put("status", "MERGED");
        return out;
    }

    private boolean isBlank(String v) { return v == null || v.isBlank(); }
}
