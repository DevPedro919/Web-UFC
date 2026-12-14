package com.ufc.analytics.modules.cardcreator.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ufc.analytics.api.v1.dto.EventCardDto;
import com.ufc.analytics.modules.cardcreator.domain.UserEventCardVersion;
import com.ufc.analytics.modules.cardcreator.repository.UserEventCardVersionRepository;
import com.ufc.analytics.shared.exception.ResourceNotFoundException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Preserves immutable card snapshots + analyses per version and supports version diffing (API-31, RF-30, RF-31).
 */
@Service
public class CardVersioningService {
    private final UserEventCardVersionRepository versionRepository;
    private final CardAnalysisService cardAnalysisService;
    private final ObjectMapper objectMapper;

    public CardVersioningService(UserEventCardVersionRepository versionRepository,
                                 CardAnalysisService cardAnalysisService,
                                 ObjectMapper objectMapper) {
        this.versionRepository = versionRepository;
        this.cardAnalysisService = cardAnalysisService;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public void captureSnapshot(EventCardDto cardDto, String changeSummary) {
        CardAnalysisService.CardAnalysisReport analysis = null;
        try {
            analysis = cardAnalysisService.analyzeCard(cardDto.publicId());
        } catch (Exception ignored) {
            // Card snapshot still saved even if analysis has no fights yet
        }

        try {
            UserEventCardVersion ver = versionRepository
                    .findByCardPublicIdAndVersionNumber(cardDto.publicId(), cardDto.version())
                    .orElseGet(UserEventCardVersion::new);
            ver.setCardPublicId(cardDto.publicId());
            ver.setVersionNumber(cardDto.version());
            ver.setSnapshotJson(objectMapper.writeValueAsString(cardDto));
            if (analysis != null) {
                ver.setAnalysisJson(objectMapper.writeValueAsString(analysis));
                ver.setOverallScore(analysis.overallScore());
                ver.setSportingScore(analysis.sportingScore());
            }
            ver.setChangeSummary(changeSummary);
            ver.setCreatedAt(Instant.now());
            versionRepository.save(ver);
        } catch (Exception ignored) {
            // Keep card save resilient
        }
    }

    @Transactional(readOnly = true)
    public List<VersionSummaryDto> listVersions(String cardPublicId) {
        List<UserEventCardVersion> list = versionRepository.findByCardPublicIdOrderByVersionNumberDesc(cardPublicId);
        return list.stream().map(v -> new VersionSummaryDto(
                v.getCardPublicId(), v.getVersionNumber(), v.getOverallScore(), v.getSportingScore(),
                v.getChangeSummary(), v.getCreatedAt())).toList();
    }

    @Transactional(readOnly = true)
    public VersionDetailDto getVersion(String cardPublicId, int versionNumber) {
        UserEventCardVersion v = versionRepository.findByCardPublicIdAndVersionNumber(cardPublicId, versionNumber)
                .orElseThrow(() -> new ResourceNotFoundException("Versão " + versionNumber + " não encontrada para card: " + cardPublicId));
        return new VersionDetailDto(
                v.getCardPublicId(), v.getVersionNumber(),
                parseNode(v.getSnapshotJson()), parseNode(v.getAnalysisJson()),
                v.getOverallScore(), v.getSportingScore(), v.getChangeSummary(), v.getCreatedAt()
        );
    }

    @Transactional(readOnly = true)
    public VersionDiffDto compareVersions(String cardPublicId, int fromVersion, int toVersion) {
        UserEventCardVersion from = versionRepository.findByCardPublicIdAndVersionNumber(cardPublicId, fromVersion)
                .orElseThrow(() -> new ResourceNotFoundException("Versão " + fromVersion + " não encontrada para card: " + cardPublicId));
        UserEventCardVersion to = versionRepository.findByCardPublicIdAndVersionNumber(cardPublicId, toVersion)
                .orElseThrow(() -> new ResourceNotFoundException("Versão " + toVersion + " não encontrada para card: " + cardPublicId));

        JsonNode fromSnap = parseNode(from.getSnapshotJson());
        JsonNode toSnap = parseNode(to.getSnapshotJson());

        Map<String, String> fromFights = fightLabelsByPair(fromSnap);
        Map<String, String> toFights = fightLabelsByPair(toSnap);

        List<String> added = new ArrayList<>();
        List<String> removed = new ArrayList<>();
        for (var e : toFights.entrySet()) {
            if (!fromFights.containsKey(e.getKey())) added.add(e.getValue());
        }
        for (var e : fromFights.entrySet()) {
            if (!toFights.containsKey(e.getKey())) removed.add(e.getValue());
        }

        boolean locationChanged = !Objects.equals(text(fromSnap, "arenaPublicId"), text(toSnap, "arenaPublicId"))
                || !Objects.equals(text(fromSnap, "city"), text(toSnap, "city"))
                || !Objects.equals(text(fromSnap, "country"), text(toSnap, "country"));

        Double overallDelta = (from.getOverallScore() != null && to.getOverallScore() != null)
                ? Math.round((to.getOverallScore() - from.getOverallScore()) * 10.0) / 10.0 : null;
        Double sportingDelta = (from.getSportingScore() != null && to.getSportingScore() != null)
                ? Math.round((to.getSportingScore() - from.getSportingScore()) * 10.0) / 10.0 : null;

        return new VersionDiffDto(
                cardPublicId, fromVersion, toVersion,
                from.getOverallScore(), to.getOverallScore(), overallDelta,
                from.getSportingScore(), to.getSportingScore(), sportingDelta,
                locationChanged, added, removed
        );
    }

    @Transactional
    public void deleteAllForCard(String cardPublicId) {
        versionRepository.deleteByCardPublicId(cardPublicId);
    }

    private Map<String, String> fightLabelsByPair(JsonNode snap) {
        Map<String, String> map = new LinkedHashMap<>();
        if (snap == null) return map;
        for (JsonNode f : snap.path("fights")) {
            String aId = f.path("fighterA").path("publicId").asText("");
            String bId = f.path("fighterB").path("publicId").asText("");
            String pair = aId.compareTo(bId) <= 0 ? aId + "|" + bId : bId + "|" + aId;
            String label = f.path("fighterA").path("name").asText("") + " vs " + f.path("fighterB").path("name").asText("");
            map.put(pair, label);
        }
        return map;
    }

    private JsonNode parseNode(String json) {
        if (json == null || json.isBlank()) return null;
        try { return objectMapper.readTree(json); } catch (Exception e) { return null; }
    }

    private String text(JsonNode node, String field) {
        return node == null ? null : node.path(field).asText(null);
    }

    public record VersionSummaryDto(String cardPublicId, Integer versionNumber, Double overallScore,
                                    Double sportingScore, String changeSummary, Instant createdAt) {}

    public record VersionDetailDto(String cardPublicId, Integer versionNumber, JsonNode snapshot,
                                   JsonNode analysis, Double overallScore, Double sportingScore,
                                   String changeSummary, Instant createdAt) {}

    public record VersionDiffDto(String cardPublicId, int fromVersion, int toVersion,
                                 Double fromOverallScore, Double toOverallScore, Double overallScoreDelta,
                                 Double fromSportingScore, Double toSportingScore, Double sportingScoreDelta,
                                 boolean locationChanged, List<String> addedFights, List<String> removedFights) {}
}
