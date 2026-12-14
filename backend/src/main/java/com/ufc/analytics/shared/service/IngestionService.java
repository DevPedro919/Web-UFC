package com.ufc.analytics.shared.service;

import com.ufc.analytics.api.v1.dto.CompletenessDto;
import com.ufc.analytics.shared.domain.Athlete;
import com.ufc.analytics.shared.domain.DataProvenance;
import com.ufc.analytics.shared.domain.IngestionRun;
import com.ufc.analytics.shared.domain.enums.AthleteStatus;
import com.ufc.analytics.shared.exception.ResourceNotFoundException;
import com.ufc.analytics.shared.repository.AthleteRepository;
import com.ufc.analytics.shared.repository.IngestionRunRepository;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class IngestionService {
    private final AthleteRepository athleteRepository;
    private final IngestionRunRepository runRepository;
    private final AuditService auditService;
    private final DataConflictService conflictService;
    private final SourcePrecedencePolicy precedencePolicy;

    public IngestionService(AthleteRepository athleteRepository, IngestionRunRepository runRepository,
                            AuditService auditService, DataConflictService conflictService,
                            SourcePrecedencePolicy precedencePolicy) {
        this.athleteRepository = athleteRepository;
        this.runRepository = runRepository;
        this.auditService = auditService;
        this.conflictService = conflictService;
        this.precedencePolicy = precedencePolicy;
    }

    @Transactional
    public IngestionRun ingestAthletes(String source, List<AthleteIngestRow> rows) {
        IngestionRun run = new IngestionRun();
        run.setSource(source == null || source.isBlank() ? "manual-import" : source.trim());
        run.setStatus("RUNNING");
        run.setStartedAt(Instant.now());
        run.setTotalRead(rows == null ? 0 : rows.size());
        runRepository.save(run);

        int created = 0, updated = 0, skipped = 0, conflicts = 0;
        List<String> notes = new ArrayList<>();
        for (AthleteIngestRow row : rows == null ? List.<AthleteIngestRow>of() : rows) {
            try {
                if (row.name() == null || row.name().isBlank()) { skipped++; continue; }
                UpsertResult res = upsertAthlete(run.getSource(), row);
                switch (res.status) {
                    case CREATED -> created++;
                    case UPDATED -> updated++;
                    case SKIPPED -> skipped++;
                    case CONFLICT -> { conflicts++; notes.add(res.message); }
                }
            } catch (Exception e) {
                conflicts++;
                notes.add("erro em '" + row.name() + "': " + e.getMessage());
            }
        }

        run.setCreatedCount(created);
        run.setUpdatedCount(updated);
        run.setSkippedCount(skipped);
        run.setConflictCount(conflicts);
        run.setStatus(conflicts > 0 ? "PARTIAL" : "SUCCESS");
        run.setFinishedAt(Instant.now());
        run.setMessage(notes.isEmpty() ? "ok" : String.join(" | ", notes.stream().limit(10).toList()));
        return runRepository.save(run);
    }

    @Transactional
    public IngestionRun recordNoopRun(String source, String message) {
        IngestionRun run = new IngestionRun();
        run.setSource(source);
        run.setStatus("NOOP");
        run.setStartedAt(Instant.now());
        run.setFinishedAt(Instant.now());
        run.setTotalRead(0);
        run.setCreatedCount(0); run.setUpdatedCount(0); run.setSkippedCount(0); run.setConflictCount(0);
        run.setMessage(message);
        return runRepository.save(run);
    }

    @Transactional(readOnly = true)
    public List<IngestionRun> recentRuns() { return runRepository.findTop20ByOrderByStartedAtDesc(); }

    @Transactional(readOnly = true)
    public Map<String, Object> qualityReport() {
        List<Athlete> all = athleteRepository.findAll();
        long total = all.size();
        long missingNationality = all.stream().filter(a -> isBlank(a.getNationality())).count();
        long missingBirth = all.stream().filter(a -> a.getBirthDate() == null).count();
        long missingHeight = all.stream().filter(a -> a.getHeightCm() == null).count();
        long missingReach = all.stream().filter(a -> a.getReachCm() == null).count();
        long missingDivision = all.stream().filter(a -> isBlank(a.getDivision())).count();
        long missingPhoto = all.stream().filter(a -> isBlank(a.getPhotoUrl())).count();
        long photoNoLicense = all.stream().filter(a -> !isBlank(a.getPhotoUrl()) && isBlank(a.getPhotoLicense())).count();
        long withProvenance = all.stream().filter(a -> a.getProvenance() != null && !isBlank(a.getProvenance().getSourceName())).count();

        Map<String, Object> completeness = new LinkedHashMap<>();
        completeness.put("totalAthletes", total);
        completeness.put("withProvenance", withProvenance);
        completeness.put("missingNationality", missingNationality);
        completeness.put("missingBirthDate", missingBirth);
        completeness.put("missingHeightCm", missingHeight);
        completeness.put("missingReachCm", missingReach);
        completeness.put("missingDivision", missingDivision);
        completeness.put("missingPhotoUrl", missingPhoto);
        completeness.put("photoWithoutLicense", photoNoLicense);
        completeness.put("completenessPct", total == 0 ? 0 : Math.round((1.0 - ((missingNationality + missingBirth + missingHeight + missingReach + missingDivision) / (total * 5.0))) * 1000.0) / 10.0);
        return completeness;
    }

    @Transactional(readOnly = true)
    public CompletenessDto athleteCompleteness(String publicId) {
        Athlete a = athleteRepository.findByPublicId(publicId)
                .orElseThrow(() -> new ResourceNotFoundException("Atleta não encontrado: " + publicId));
        Map<String, Boolean> fields = new LinkedHashMap<>();
        fields.put("name", !isBlank(a.getName()));
        fields.put("nickname", !isBlank(a.getNickname()));
        fields.put("nationality", !isBlank(a.getNationality()));
        fields.put("division", !isBlank(a.getDivision()));
        fields.put("stance", !isBlank(a.getStance()));
        fields.put("birthDate", a.getBirthDate() != null);
        fields.put("heightCm", a.getHeightCm() != null);
        fields.put("reachCm", a.getReachCm() != null);
        fields.put("wins", a.getWins() != null);
        fields.put("losses", a.getLosses() != null);
        fields.put("photoUrl", !isBlank(a.getPhotoUrl()));
        fields.put("photoLicense", !isBlank(a.getPhotoLicense()));
        fields.put("provenance.sourceName", a.getProvenance() != null && !isBlank(a.getProvenance().getSourceName()));
        int total = fields.size();
        int present = (int) fields.values().stream().filter(Boolean::booleanValue).count();
        double pct = Math.round((present * 1000.0) / total) / 10.0;
        return new CompletenessDto("athlete", publicId, total, present, pct, fields);
    }

    private UpsertResult upsertAthlete(String source, AthleteIngestRow row) {
        String nat = blankToNull(row.nationality());
        Optional<Athlete> existing = (nat != null)
                ? athleteRepository.findFirstByNameIgnoreCaseAndNationalityIgnoreCase(row.name().trim(), nat)
                : Optional.empty();
        if (existing.isEmpty()) {
            long sameName = athleteRepository.search(row.name().trim(), null, null, org.springframework.data.domain.PageRequest.of(0, 5))
                    .stream().filter(a -> a.getName().equalsIgnoreCase(row.name().trim())).count();
            if (sameName > 0 && nat == null) {
                return new UpsertResult(Status.CONFLICT, "possível duplicado/homônimo (nome sem nacionalidade): " + row.name());
            }
            Athlete a = new Athlete();
            a.setPublicId("ath_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12));
            a.setName(row.name().trim());
            a.setStatus(row.status() != null ? row.status() : AthleteStatus.ACTIVE);
            applyRow(a, row, source, true);
            athleteRepository.save(a);
            return new UpsertResult(Status.CREATED, "created");
        }

        Athlete a = existing.get();
        boolean changed = applyRow(a, row, source, false);
        if (changed) { athleteRepository.save(a); return new UpsertResult(Status.UPDATED, "updated"); }
        return new UpsertResult(Status.SKIPPED, "no changes");
    }

    private boolean applyRow(Athlete a, AthleteIngestRow row, String source, boolean isNew) {
        boolean changed = false;
        changed |= setStr(a, "nickname", a.getNickname(), row.nickname(), a::setNickname, source, isNew);
        changed |= setStr(a, "nationality", a.getNationality(), row.nationality(), a::setNationality, source, isNew);
        changed |= setStr(a, "division", a.getDivision(), row.division(), a::setDivision, source, isNew);
        changed |= setStr(a, "stance", a.getStance(), row.stance(), a::setStance, source, isNew);
        changed |= setStatus(a, row.status(), source, isNew);

        Instant now = Instant.now();
        DataProvenance prov = a.getProvenance() == null ? new DataProvenance() : a.getProvenance();
        String existingSource = prov.getSourceName();
        if (isNew || existingSource == null || precedencePolicy.shouldReplace(existingSource, source)) {
            prov.setSourceName(source);
            if (row.sourceUrl() != null && !row.sourceUrl().isBlank()) prov.setSourceUrl(row.sourceUrl());
        }
        prov.setCollectedAt(now); // API-19
        if (prov.getValidatedAt() == null) prov.setValidatedAt(now); // API-19
        a.setProvenance(prov);
        a.setUpdatedAt(now);
        return changed || isNew;
    }

    private boolean setStr(Athlete a, String field, String oldVal, String newVal, java.util.function.Consumer<String> setter, String incomingSource, boolean isNew) {
        String nv = blankToNull(newVal);
        if (nv == null) return false; // API-22
        if (!isNew && auditService.isOverridden("Athlete", a.getPublicId(), field)) return false; // API-24
        if (Objects.equals(oldVal, nv)) return false;
        if (!isNew && oldVal != null && !oldVal.isBlank()) {
            String existingSource = a.getProvenance() == null ? null : a.getProvenance().getSourceName();
            boolean sameSource = existingSource != null && existingSource.equalsIgnoreCase(incomingSource);
            int cmp = precedencePolicy.compare(incomingSource, existingSource);
            if (!sameSource && cmp < 0) {
                conflictService.record("Athlete", a.getPublicId(), field, existingSource, oldVal, incomingSource, nv); // API-23
                return false;
            }
            if (!sameSource && cmp == 0) {
                conflictService.record("Athlete", a.getPublicId(), field, existingSource, oldVal, incomingSource, nv);
                return false; // empate: não sobrescreve, exige resolução
            }
            // incoming wins (higher precedence) or same source normal update
        }
        setter.accept(nv);
        if (!isNew) auditService.recordChange("Athlete", a.getPublicId(), field, oldVal, nv, "ingestão automática", "ingestion", false);
        return true;
    }

    private boolean setStatus(Athlete a, AthleteStatus status, String incomingSource, boolean isNew) {
        if (status == null) return false;
        if (!isNew && a.getPublicId() != null && auditService.isOverridden("Athlete", a.getPublicId(), "status")) return false;
        if (status == a.getStatus()) return false;
        if (!isNew && a.getStatus() != null) {
            String existingSource = a.getProvenance() == null ? null : a.getProvenance().getSourceName();
            boolean sameSource = existingSource != null && existingSource.equalsIgnoreCase(incomingSource);
            int cmp = precedencePolicy.compare(incomingSource, existingSource);
            if (!sameSource && cmp < 0) {
                conflictService.record("Athlete", a.getPublicId(), "status", existingSource, a.getStatus().name(), incomingSource, status.name());
                return false;
            }
            if (!sameSource && cmp == 0) {
                conflictService.record("Athlete", a.getPublicId(), "status", existingSource, a.getStatus().name(), incomingSource, status.name());
                return false;
            }
        }
        String old = a.getStatus() == null ? null : a.getStatus().name();
        a.setStatus(status);
        if (!isNew) auditService.recordChange("Athlete", a.getPublicId(), "status", old, status.name(), "ingestão automática", "ingestion", false);
        return true;
    }

    private String blankToNull(String v) { return (v == null || v.isBlank()) ? null : v.trim(); }
    private boolean isBlank(String v) { return v == null || v.isBlank(); }

    public record AthleteIngestRow(String name, String nickname, String nationality, String division, String stance,
                                   AthleteStatus status, String sourceUrl) {}

    private enum Status { CREATED, UPDATED, SKIPPED, CONFLICT }
    private record UpsertResult(Status status, String message) {}
}
