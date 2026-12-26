package com.ufc.analytics.shared.service;

import com.ufc.analytics.api.v1.dto.AthleteDto;
import com.ufc.analytics.api.v1.dto.AthleteProfileDto;
import com.ufc.analytics.api.v1.dto.AthleteStatsDto;
import com.ufc.analytics.api.v1.dto.ComparisonDto;
import com.ufc.analytics.api.v1.dto.DtoMapper;
import com.ufc.analytics.api.v1.dto.FightRecordDto;
import com.ufc.analytics.api.v1.dto.ManualCorrectionRequest;
import com.ufc.analytics.api.v1.dto.RankingEntryDto;
import com.ufc.analytics.api.v1.dto.ValenceDto;
import com.ufc.analytics.shared.domain.Athlete;
import com.ufc.analytics.shared.domain.enums.AthleteStatus;
import com.ufc.analytics.shared.exception.ResourceNotFoundException;
import com.ufc.analytics.shared.repository.AthleteRepository;
import com.ufc.analytics.shared.repository.FightRecordRepository;
import com.ufc.analytics.shared.repository.RankingEntryRepository;
import com.ufc.analytics.api.v1.support.SortUtils;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class AthleteService {
    private final AthleteRepository athleteRepository;
    private final FightRecordRepository fightRecordRepository;
    private final RankingEntryRepository rankingRepository;
    private final AuditService auditService;
    private final AthleteStatsService statsService;
    private final ValenceCalculationService valenceService;
    private final StyleAnalysisService styleService;

    public AthleteService(AthleteRepository athleteRepository,
                          FightRecordRepository fightRecordRepository,
                          RankingEntryRepository rankingRepository,
                          AuditService auditService,
                          AthleteStatsService statsService,
                          ValenceCalculationService valenceService,
                          StyleAnalysisService styleService) {
        this.athleteRepository = athleteRepository;
        this.fightRecordRepository = fightRecordRepository;
        this.rankingRepository = rankingRepository;
        this.auditService = auditService;
        this.statsService = statsService;
        this.valenceService = valenceService;
        this.styleService = styleService;
    }

    private static final Set<String> ALLOWED_SORTS = Set.of("name", "rankingPosition", "wins", "updatedAt");

    public Page<AthleteDto> search(String q, String division, AthleteStatus status, int page, int size) {
        return search(q, division, status, null, null, null, page, size, "name", "asc");
    }

    public Page<AthleteDto> search(String q, String division, AthleteStatus status,
                                   Boolean champion, Boolean formerChampion,
                                   int page, int size, String sort, String dir) {
        return search(q, division, status, champion, formerChampion, null, page, size, sort, dir);
    }

    public Page<AthleteDto> search(String q, String division, AthleteStatus status,
                                   Boolean champion, Boolean formerChampion, String nationality,
                                   int page, int size, String sort, String dir) {
        Pageable pageable = SortUtils.buildPageable(page, size, sort, dir, "name", Sort.Direction.ASC, ALLOWED_SORTS);
        return athleteRepository.search(blankToNull(q), blankToNull(division), status, champion, formerChampion, blankToNull(nationality), pageable)
                .map(DtoMapper::toDto);
    }

    public List<String> listNationalities() {
        return athleteRepository.findDistinctNationalities().stream()
                .filter(v -> v != null && !v.isBlank())
                .map(String::trim)
                .distinct()
                .toList();
    }

    public AthleteDto getByPublicId(String publicId) {
        return DtoMapper.toDto(findEntity(publicId));
    }

    public List<FightRecordDto> recentFights(String publicId, int limit) {
        return fights(publicId, limit, "ALL");
    }

    public List<FightRecordDto> fights(String publicId, int limit, String scope) {
        findEntity(publicId);
        int safeLimit = Math.min(Math.max(limit, 1), 200);
        // Fetch extra rows so collapsing duplicates still fills the requested limit.
        Pageable pageable = PageRequest.of(0, Math.min(safeLimit * 3, 600));
        String normalizedScope = (scope == null || scope.isBlank()) ? "ALL" : scope.trim().toUpperCase();
        if (!List.of("ALL", "UFC", "NON_UFC").contains(normalizedScope)) {
            throw new IllegalArgumentException("Escopo inválido: '" + scope + "'. Use ALL, UFC ou NON_UFC.");
        }
        return FightDedupeService.dedupeList(fightRecordRepository.findByAthleteAndScope(publicId, normalizedScope, pageable))
                .stream().limit(safeLimit).map(DtoMapper::toDto).toList();
    }

    @Transactional
    public AthleteProfileDto getProfile(String publicId) {
        AthleteDto athlete = getByPublicId(publicId);
        List<FightRecordDto> fights = recentFights(publicId, 5);
        ValenceDto valences = valenceService.getOrCalculate(publicId);
        List<RankingEntryDto> rankings = rankingRepository.findByAthletePublicIdOrderByEffectiveDateDesc(publicId)
                .stream().map(DtoMapper::toDto).toList();
        return new AthleteProfileDto(athlete, fights, valences, rankings);
    }

    @Transactional
    public ComparisonDto compare(String aId, String bId) {
        if (aId == null || bId == null || aId.isBlank() || bId.isBlank()) {
            throw new IllegalArgumentException("Informe os parâmetros 'a' e 'b' com os IDs públicos dos atletas.");
        }
        if (aId.equals(bId)) {
            throw new IllegalArgumentException("Selecione dois atletas diferentes para comparação.");
        }
        Athlete a = findEntity(aId);
        Athlete b = findEntity(bId);
        AthleteStatsDto.CareerDto statsA = statsService.getStats(aId).career();
        AthleteStatsDto.CareerDto statsB = statsService.getStats(bId).career();
        ValenceDto valA = valenceService.getOrCalculate(aId);
        ValenceDto valB = valenceService.getOrCalculate(bId);
        List<FightRecordDto> recentA = recentFights(aId, 5);
        List<FightRecordDto> recentB = recentFights(bId, 5);
        StyleAnalysisService.StyleInteraction interaction = styleService.interact(a, valA, b, valB);
        List<String> factors = buildKeyFactors(a, b, valA, valB, interaction);
        return new ComparisonDto(
                DtoMapper.toDto(a), DtoMapper.toDto(b), buildSummary(a, b),
                statsA, statsB, valA, valB, recentA, recentB, interaction, factors);
    }

    private List<String> buildKeyFactors(Athlete a, Athlete b, ValenceDto va, ValenceDto vb,
                                         StyleAnalysisService.StyleInteraction interaction) {
        List<String> factors = new ArrayList<>();
        if (interaction != null && interaction.matchupType() != null) {
            factors.add("Dinâmica de estilos: " + interaction.matchupType() + ".");
        }
        addValenceEdge(factors, a.getName(), b.getName(), "Trocação (Boxe)", va != null ? va.boxing() : null, vb != null ? vb.boxing() : null);
        addValenceEdge(factors, a.getName(), b.getName(), "Wrestling", va != null ? va.wrestling() : null, vb != null ? vb.wrestling() : null);
        addValenceEdge(factors, a.getName(), b.getName(), "Jiu-Jitsu", va != null ? va.jiuJitsu() : null, vb != null ? vb.jiuJitsu() : null);
        addValenceEdge(factors, a.getName(), b.getName(), "Defesa de quedas", va != null ? va.takedownDefense() : null, vb != null ? vb.takedownDefense() : null);
        addValenceEdge(factors, a.getName(), b.getName(), "Poder de nocaute", va != null ? va.knockoutPower() : null, vb != null ? vb.knockoutPower() : null);
        if (a.getReachCm() != null && b.getReachCm() != null && a.getReachCm().compareTo(b.getReachCm()) != 0) {
            factors.add("Vantagem de envergadura: " + advantage(a.getName(), a.getReachCm(), b.getName(), b.getReachCm(), "cm"));
        }
        return factors;
    }

    private void addValenceEdge(List<String> factors, String nameA, String nameB, String label, Integer va, Integer vb) {
        if (va == null || vb == null) return;
        int diff = Math.abs(va - vb);
        if (diff >= 8) {
            String leader = va > vb ? nameA : nameB;
            factors.add(String.format("%s: vantagem de %s (%d vs %d).", label, leader, Math.max(va, vb), Math.min(va, vb)));
        }
    }

    @Transactional
    public AthleteDto applyManualCorrection(String publicId, ManualCorrectionRequest req) {
        Athlete a = findEntity(publicId);
        String field = req.field().trim();
        String newValue = req.value() == null ? null : req.value().trim();
        String oldValue;
        switch (field) {
            case "nickname" -> { oldValue = a.getNickname(); a.setNickname(blankToNull(newValue)); }
            case "nationality" -> { oldValue = a.getNationality(); a.setNationality(blankToNull(newValue)); }
            case "division" -> { oldValue = a.getDivision(); a.setDivision(blankToNull(newValue)); }
            case "stance" -> { oldValue = a.getStance(); a.setStance(blankToNull(newValue)); }
            case "status" -> { oldValue = a.getStatus() == null ? null : a.getStatus().name(); a.setStatus(newValue == null ? null : AthleteStatus.valueOf(newValue)); }
            case "photoUrl" -> { oldValue = a.getPhotoUrl(); a.setPhotoUrl(blankToNull(newValue)); }
            case "photoLicense" -> { oldValue = a.getPhotoLicense(); a.setPhotoLicense(blankToNull(newValue)); }
            case "biography" -> { oldValue = a.getBiography(); a.setBiography(blankToNull(newValue)); }
            default -> throw new IllegalArgumentException("Campo não suportado para correção manual: " + field);
        }
        a.setUpdatedAt(Instant.now());
        athleteRepository.save(a);
        auditService.recordChange("Athlete", publicId, field, oldValue, blankToNull(newValue), req.reason(), req.actor(), true);
        return DtoMapper.toDto(a);
    }

    private ComparisonDto.ComparisonSummary buildSummary(Athlete a, Athlete b) {
        List<String> notes = new ArrayList<>();
        notes.add("Comparação baseada em dados cadastrados; campos ausentes não são tratados como zero.");
        if (a.getDivision() != null && b.getDivision() != null && !a.getDivision().equalsIgnoreCase(b.getDivision())) {
            notes.add("Atletas de categorias diferentes: a comparação é informativa.");
        }
        return new ComparisonDto.ComparisonSummary(
                advantage(a.getName(), a.getHeightCm(), b.getName(), b.getHeightCm(), "cm"),
                advantage(a.getName(), a.getReachCm(), b.getName(), b.getReachCm(), "cm"),
                youngerAdvantage(a, b),
                experienceAdvantage(a, b),
                notes
        );
    }

    private String advantage(String nameA, BigDecimal va, String nameB, BigDecimal vb, String unit) {
        if (va == null || vb == null) return "Indisponível (dado ausente)";
        int cmp = va.compareTo(vb);
        if (cmp == 0) return "Empate";
        BigDecimal diff = va.subtract(vb).abs();
        String winner = cmp > 0 ? nameA : nameB;
        return winner + " (+" + diff.stripTrailingZeros().toPlainString() + " " + unit + ")";
    }

    private String youngerAdvantage(Athlete a, Athlete b) {
        if (a.getBirthDate() == null || b.getBirthDate() == null) return "Indisponível (dado ausente)";
        if (a.getBirthDate().isEqual(b.getBirthDate())) return "Empate";
        return a.getBirthDate().isAfter(b.getBirthDate()) ? a.getName() : b.getName();
    }

    private String experienceAdvantage(Athlete a, Athlete b) {
        Integer ta = totalFights(a);
        Integer tb = totalFights(b);
        if (ta == null || tb == null) return "Indisponível (dado ausente)";
        if (ta.equals(tb)) return "Empate";
        return ta > tb ? a.getName() + " (" + ta + " lutas)" : b.getName() + " (" + tb + " lutas)";
    }

    private Integer totalFights(Athlete a) {
        if (a.getWins() == null && a.getLosses() == null && a.getDraws() == null && a.getNoContests() == null) return null;
        return nz(a.getWins()) + nz(a.getLosses()) + nz(a.getDraws()) + nz(a.getNoContests());
    }

    private int nz(Integer v) { return v == null ? 0 : v; }

    private Athlete findEntity(String publicId) {
        return athleteRepository.findByPublicId(publicId)
                .orElseThrow(() -> new ResourceNotFoundException("Atleta não encontrado: " + publicId));
    }

    private String blankToNull(String v) {
        return (v == null || v.isBlank()) ? null : v.trim();
    }
}
