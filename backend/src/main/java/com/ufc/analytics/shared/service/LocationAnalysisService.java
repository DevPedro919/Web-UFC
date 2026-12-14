package com.ufc.analytics.shared.service;

import com.ufc.analytics.api.v1.dto.AnalysisWeightsDto;
import com.ufc.analytics.shared.domain.Arena;
import com.ufc.analytics.shared.domain.Athlete;
import com.ufc.analytics.shared.exception.ResourceNotFoundException;
import com.ufc.analytics.shared.repository.ArenaRepository;
import com.ufc.analytics.shared.repository.AthleteRepository;
import com.ufc.analytics.shared.repository.RealEventRepository;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Location & Arena evaluation using Section 4.2 weights (RF-21).
 */
@Service
@Transactional(readOnly = true)
public class LocationAnalysisService {
    private final ArenaRepository arenaRepository;
    private final RealEventRepository realEventRepository;
    private final AthleteRepository athleteRepository;

    public LocationAnalysisService(ArenaRepository arenaRepository,
                                   RealEventRepository realEventRepository,
                                   AthleteRepository athleteRepository) {
        this.arenaRepository = arenaRepository;
        this.realEventRepository = realEventRepository;
        this.athleteRepository = athleteRepository;
    }

    public LocationEvaluation evaluate(String arenaPublicId, String country, String city, List<String> fighterPublicIds) {
        Arena arena = null;
        if (arenaPublicId != null && !arenaPublicId.isBlank()) {
            arena = arenaRepository.findByPublicId(arenaPublicId.trim())
                    .orElseThrow(() -> new ResourceNotFoundException("Arena não encontrada: " + arenaPublicId));
        }

        String effCountry = (country != null && !country.isBlank()) ? country.trim() : (arena != null ? arena.getCountry() : null);
        String effCity = (city != null && !city.isBlank()) ? city.trim() : (arena != null ? arena.getCity() : null);

        long cityEvents = (effCity != null && !effCity.isBlank())
                ? realEventRepository.findByCityIgnoreCaseOrderByEventDateDesc(effCity).size()
                : 0L;
        int arenaEvents = arena != null && arena.getUfcEventsCount() != null ? arena.getUfcEventsCount() : 0;
        double regionalHistory = clamp(40.0 + Math.min(40.0, cityEvents * 2.5) + Math.min(20.0, arenaEvents * 1.5));

        Integer cap = arena != null ? arena.getCapacity() : null;
        double capacityScore = cap == null ? 55.0
                : (cap >= 18000 ? 94.0 : cap >= 12000 ? 82.0 : cap >= 5000 ? 68.0 : 48.0);
        if (arena != null && arena.getStructure() != null && !arena.getStructure().isBlank()) {
            capacityScore = clamp(capacityScore + 4.0);
        }

        double marketImportance = computeMarketScore(effCountry, effCity);
        double audiencePotential = clamp(0.55 * capacityScore + 0.45 * marketImportance);
        double fighterGeoRelevance = computeFighterGeoRelevance(effCountry, effCity, fighterPublicIds);
        double atmosphere = clamp(0.50 * capacityScore + 0.30 * regionalHistory + 0.20 * fighterGeoRelevance);

        Map<String, Integer> weights = AnalysisWeightsDto.defaults().locationWeights();
        Map<String, FightAnalysisService.CriterionScore> criteria = new LinkedHashMap<>();
        criteria.put("ufcRegionalHistory", new FightAnalysisService.CriterionScore("Histórico do UFC na região", weights.get("ufcRegionalHistory"), round1(regionalHistory)));
        criteria.put("arenaCapacityAndStructure", new FightAnalysisService.CriterionScore("Capacidade e estrutura da arena", weights.get("arenaCapacityAndStructure"), round1(capacityScore)));
        criteria.put("marketImportance", new FightAnalysisService.CriterionScore("Importância do mercado", weights.get("marketImportance"), round1(marketImportance)));
        criteria.put("audiencePotential", new FightAnalysisService.CriterionScore("Potencial de público", weights.get("audiencePotential"), round1(audiencePotential)));
        criteria.put("fighterGeographicRelevance", new FightAnalysisService.CriterionScore("Relevância geográfica para os lutadores", weights.get("fighterGeographicRelevance"), round1(fighterGeoRelevance)));
        criteria.put("atmosphere", new FightAnalysisService.CriterionScore("Atmosfera", weights.get("atmosphere"), round1(atmosphere)));

        double sumW = criteria.values().stream().mapToInt(FightAnalysisService.CriterionScore::weight).sum();
        double score = round1(criteria.values().stream().mapToDouble(c -> c.score() * c.weight()).sum() / Math.max(1.0, sumW));

        String summary = String.format("Localização %s (%s) avaliada em %.1f/100 com base em %d eventos históricos na cidade e capacidade %s.",
                effCity != null ? effCity : "não informada",
                effCountry != null ? effCountry : "-",
                score,
                cityEvents,
                cap != null ? cap + " lugares" : "não informada");

        return new LocationEvaluation(
                arena != null ? arena.getPublicId() : null,
                arena != null ? arena.getName() : null,
                effCountry, effCity, score, criteria, summary
        );
    }

    private double computeMarketScore(String country, String city) {
        if (country == null) return 55.0;
        String c = country.toLowerCase(Locale.ROOT);
        if (c.contains("united states") || c.contains("usa") || c.contains("estados unidos")) {
            if (city != null && (city.equalsIgnoreCase("Las Vegas") || city.equalsIgnoreCase("New York"))) return 95.0;
            return 85.0;
        }
        if (c.contains("brazil") || c.contains("brasil") || c.contains("uk") || c.contains("united kingdom")
                || c.contains("canada") || c.contains("australia") || c.contains("uae") || c.contains("united arab emirates")) {
            return 86.0;
        }
        return 70.0;
    }

    private double computeFighterGeoRelevance(String country, String city, List<String> fighterPublicIds) {
        if (country == null || fighterPublicIds == null || fighterPublicIds.isEmpty()) return 55.0;
        String cLow = country.toLowerCase(Locale.ROOT);
        int localCount = 0;
        int checked = 0;
        for (String id : fighterPublicIds) {
            Athlete a = athleteRepository.findByPublicId(id).orElse(null);
            if (a == null) continue;
            checked++;
            String nat = a.getNationality() == null ? "" : a.getNationality().toLowerCase(Locale.ROOT);
            String bp = a.getBirthplace() == null ? "" : a.getBirthplace().toLowerCase(Locale.ROOT);
            if ((!nat.isBlank() && (nat.contains(cLow) || cLow.contains(nat)))
                    || (city != null && !city.isBlank() && bp.contains(city.toLowerCase(Locale.ROOT)))) {
                localCount++;
            }
        }
        if (checked == 0) return 55.0;
        return clamp(50.0 + (localCount * 100.0 / checked) * 0.5);
    }

    private static double clamp(double v) { return Math.max(0.0, Math.min(100.0, v)); }
    private static double round1(double v) { return Math.round(v * 10.0) / 10.0; }

    public record LocationEvaluation(
            String arenaPublicId,
            String arenaName,
            String country,
            String city,
            double score,
            Map<String, FightAnalysisService.CriterionScore> criteria,
            String summary
    ) {}
}
