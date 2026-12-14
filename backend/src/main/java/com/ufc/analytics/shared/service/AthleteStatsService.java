package com.ufc.analytics.shared.service;

import com.ufc.analytics.api.v1.dto.AthleteStatsDto;
import com.ufc.analytics.api.v1.dto.DtoMapper;
import com.ufc.analytics.api.v1.dto.FightRoundStatDto;
import com.ufc.analytics.shared.domain.AthleteCareerStat;
import com.ufc.analytics.shared.domain.FightRoundStat;
import com.ufc.analytics.shared.exception.ResourceNotFoundException;
import com.ufc.analytics.shared.repository.AthleteCareerStatRepository;
import com.ufc.analytics.shared.repository.AthleteRepository;
import com.ufc.analytics.shared.repository.FightRoundStatRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class AthleteStatsService {
    private final AthleteRepository athleteRepository;
    private final FightRoundStatRepository roundStatRepository;
    private final AthleteCareerStatRepository careerStatRepository;

    public AthleteStatsService(AthleteRepository athleteRepository,
                               FightRoundStatRepository roundStatRepository,
                               AthleteCareerStatRepository careerStatRepository) {
        this.athleteRepository = athleteRepository;
        this.roundStatRepository = roundStatRepository;
        this.careerStatRepository = careerStatRepository;
    }

    public AthleteStatsDto getStats(String athletePublicId) {
        athleteRepository.findByPublicId(athletePublicId)
                .orElseThrow(() -> new ResourceNotFoundException("Atleta não encontrado: " + athletePublicId));

        List<FightRoundStat> rounds = roundStatRepository.findByFightRecordAthletePublicId(athletePublicId);
        // aggregate from per-round/per-fight stored rounds (API-16)
        long fights = rounds.stream().map(r -> r.getFightRecord().getId()).distinct().count();

        Integer sigLanded = sum(rounds.stream().map(FightRoundStat::getSignificantStrikesLanded).toList());
        Integer sigAttempted = sum(rounds.stream().map(FightRoundStat::getSignificantStrikesAttempted).toList());
        Integer totalLanded = sum(rounds.stream().map(FightRoundStat::getTotalStrikesLanded).toList());
        Integer knockdowns = sum(rounds.stream().map(FightRoundStat::getKnockdowns).toList());
        Integer tdLanded = sum(rounds.stream().map(FightRoundStat::getTakedownsLanded).toList());
        Integer tdAttempted = sum(rounds.stream().map(FightRoundStat::getTakedownsAttempted).toList());
        Integer subAttempts = sum(rounds.stream().map(FightRoundStat::getSubmissionAttempts).toList());
        Integer controlSeconds = sum(rounds.stream().map(FightRoundStat::getControlSeconds).toList());

        BigDecimal sigAccuracy = ratio(sigLanded, sigAttempted);
        BigDecimal tdAccuracy = ratio(tdLanded, tdAttempted);
        BigDecimal strikeDefAvg = avg(rounds.stream().map(FightRoundStat::getStrikeDefensePct).toList());
        BigDecimal tdDefAvg = avg(rounds.stream().map(FightRoundStat::getTakedownDefensePct).toList());

        List<FightRoundStatDto> byRound = rounds.stream().map(DtoMapper::toDto).toList();
        AthleteStatsDto.CareerDto career = careerStatRepository.findByAthletePublicId(athletePublicId)
                .map(AthleteStatsService::toCareerDto)
                .orElse(null);

        return new AthleteStatsDto(
                athletePublicId,
                fights,
                new AthleteStatsDto.StrikingDto(sigAccuracy, sigLanded, sigAttempted, totalLanded, knockdowns, strikeDefAvg),
                new AthleteStatsDto.GrapplingDto(tdLanded, tdAttempted, tdAccuracy, tdDefAvg, subAttempts, controlSeconds),
                career,
                byRound
        );
    }

    private static AthleteStatsDto.CareerDto toCareerDto(AthleteCareerStat c) {
        return new AthleteStatsDto.CareerDto(
                c.getSigStrikesPerMin(),
                toPct(c.getStrikingAccuracy()),
                c.getStrikesAbsorbedPerMin(),
                toPct(c.getStrikingDefense()),
                c.getTakedownsPer15(),
                toPct(c.getTakedownAccuracy()),
                toPct(c.getTakedownDefense()),
                c.getSubmissionsPer15(),
                c.getKnockdownsPer15(),
                c.getControlPerFight(),
                c.getAvgFightTimeMin()
        );
    }

    private static BigDecimal toPct(BigDecimal value) {
        if (value == null) return null;
        return value.multiply(BigDecimal.valueOf(100)).setScale(2, RoundingMode.HALF_UP);
    }

    private Integer sum(List<Integer> values) {
        boolean any = false;
        int total = 0;
        for (Integer v : values) {
            if (v != null) { any = true; total += v; }
        }
        return any ? total : null; // missing stays null, never invented as 0
    }

    private BigDecimal ratio(Integer num, Integer den) {
        if (num == null || den == null || den == 0) return null;
        return BigDecimal.valueOf(num * 100.0 / den).setScale(2, RoundingMode.HALF_UP);
    }

    private BigDecimal avg(List<BigDecimal> values) {
        BigDecimal sum = BigDecimal.ZERO;
        int count = 0;
        for (BigDecimal v : values) {
            if (v != null) { sum = sum.add(v); count++; }
        }
        if (count == 0) return null;
        return sum.divide(BigDecimal.valueOf(count), 2, RoundingMode.HALF_UP);
    }
}
