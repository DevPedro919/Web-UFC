package com.ufc.analytics.shared.service;

import com.ufc.analytics.api.v1.dto.DtoMapper;
import com.ufc.analytics.api.v1.dto.ValenceDto;
import com.ufc.analytics.shared.domain.AthleteValence;
import com.ufc.analytics.shared.domain.FightRecord;
import com.ufc.analytics.shared.domain.FightRoundStat;
import com.ufc.analytics.shared.exception.ResourceNotFoundException;
import com.ufc.analytics.shared.repository.AthleteRepository;
import com.ufc.analytics.shared.repository.AthleteValenceRepository;
import com.ufc.analytics.shared.repository.FightRecordRepository;
import com.ufc.analytics.shared.repository.FightRoundStatRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Tracks chronological statistical and valence evolution along an athlete's career (RF-15, RF-16, API-28).
 */
@Service
@Transactional(readOnly = true)
public class AthleteEvolutionService {
    private final AthleteRepository athleteRepository;
    private final FightRecordRepository fightRecordRepository;
    private final FightRoundStatRepository roundStatRepository;
    private final AthleteValenceRepository valenceRepository;

    public AthleteEvolutionService(AthleteRepository athleteRepository,
                                   FightRecordRepository fightRecordRepository,
                                   FightRoundStatRepository roundStatRepository,
                                   AthleteValenceRepository valenceRepository) {
        this.athleteRepository = athleteRepository;
        this.fightRecordRepository = fightRecordRepository;
        this.roundStatRepository = roundStatRepository;
        this.valenceRepository = valenceRepository;
    }

    public EvolutionReport getEvolution(String athletePublicId) {
        athleteRepository.findByPublicId(athletePublicId)
                .orElseThrow(() -> new ResourceNotFoundException("Atleta não encontrado: " + athletePublicId));

        List<FightRecord> fights = fightRecordRepository.findByAthletePublicIdOrderByEventDateDesc(
                athletePublicId, PageRequest.of(0, 100));
        List<FightRoundStat> rounds = roundStatRepository.findByFightRecordAthletePublicId(athletePublicId);

        Map<Long, List<FightRoundStat>> roundsByFight = new LinkedHashMap<>();
        for (FightRoundStat r : rounds) {
            if (r.getFightRecord() != null) {
                roundsByFight.computeIfAbsent(r.getFightRecord().getId(), k -> new ArrayList<>()).add(r);
            }
        }

        // Chronological order (oldest -> newest) for evolution charts
        List<FightRecord> chronological = new ArrayList<>(fights);
        chronological.sort(Comparator.comparing(FightRecord::getEventDate, Comparator.nullsFirst(Comparator.naturalOrder())));

        List<FightPoint> fightTimeline = new ArrayList<>();
        for (FightRecord f : chronological) {
            List<FightRoundStat> fr = roundsByFight.getOrDefault(f.getId(), List.of());
            Integer sigLanded = sumInt(fr.stream().map(FightRoundStat::getSignificantStrikesLanded).toList());
            Integer sigAttempted = sumInt(fr.stream().map(FightRoundStat::getSignificantStrikesAttempted).toList());
            Integer tdLanded = sumInt(fr.stream().map(FightRoundStat::getTakedownsLanded).toList());
            Integer tdAttempted = sumInt(fr.stream().map(FightRoundStat::getTakedownsAttempted).toList());
            Integer ctrlSec = sumInt(fr.stream().map(FightRoundStat::getControlSeconds).toList());
            Integer subAtt = sumInt(fr.stream().map(FightRoundStat::getSubmissionAttempts).toList());

            fightTimeline.add(new FightPoint(
                    f.getPublicId(),
                    f.getEventDate(),
                    f.getEventName(),
                    f.getOpponentName(),
                    f.getResult() != null ? f.getResult().name() : null,
                    f.getMethod() != null ? f.getMethod().name() : null,
                    sigLanded,
                    ratioPct(sigLanded, sigAttempted),
                    tdLanded,
                    ratioPct(tdLanded, tdAttempted),
                    ctrlSec,
                    subAtt
            ));
        }

        List<AthleteValence> valenceEntities = valenceRepository.findByAthletePublicIdOrderByCalculatedAtAsc(athletePublicId);
        List<ValenceDto> valenceHistory = valenceEntities.stream().map(DtoMapper::toDto).toList();

        return new EvolutionReport(athletePublicId, fightTimeline, valenceHistory);
    }

    private Integer sumInt(List<Integer> vals) {
        boolean any = false;
        int sum = 0;
        for (Integer v : vals) {
            if (v != null) { any = true; sum += v; }
        }
        return any ? sum : null;
    }

    private BigDecimal ratioPct(Integer num, Integer den) {
        if (num == null || den == null || den == 0) return null;
        return BigDecimal.valueOf(num * 100.0 / den).setScale(2, RoundingMode.HALF_UP);
    }

    public record FightPoint(
            String fightPublicId,
            LocalDate eventDate,
            String eventName,
            String opponentName,
            String result,
            String method,
            Integer significantStrikesLanded,
            BigDecimal strikingAccuracyPct,
            Integer takedownsLanded,
            BigDecimal takedownAccuracyPct,
            Integer controlSeconds,
            Integer submissionAttempts
    ) {}

    public record EvolutionReport(
            String athletePublicId,
            List<FightPoint> fightTimeline,
            List<ValenceDto> valenceHistory
    ) {}
}
