package com.ufc.analytics.shared.service;

import com.ufc.analytics.shared.domain.Athlete;
import com.ufc.analytics.shared.domain.FightRecord;
import com.ufc.analytics.shared.domain.enums.FightResult;
import com.ufc.analytics.shared.repository.AthleteRepository;
import com.ufc.analytics.shared.repository.FightRecordRepository;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Historical backtesting (RN-10): evaluates the simulation model on past real UFC fights
 * using ONLY fight history strictly prior to each fight's date (zero future leakage).
 */
@Service
@Transactional(readOnly = true)
public class SimulationBacktestService {
    private final FightRecordRepository fightRecordRepository;
    private final AthleteRepository athleteRepository;
    private final FightSimulationEngine engine;

    public SimulationBacktestService(FightRecordRepository fightRecordRepository,
                                     AthleteRepository athleteRepository,
                                     FightSimulationEngine engine) {
        this.fightRecordRepository = fightRecordRepository;
        this.athleteRepository = athleteRepository;
        this.engine = engine;
    }

    public BacktestReport runBacktest(int maxFights) {
        int limit = Math.max(10, Math.min(maxFights, 300));
        List<FightRecord> all = fightRecordRepository.findAll(PageRequest.of(0, 2000)).getContent();

        Map<String, Athlete> byName = new HashMap<>();
        for (Athlete a : athleteRepository.findAll()) {
            byName.putIfAbsent(a.getName().trim().toLowerCase(), a);
        }

        Map<Long, List<FightRecord>> historyByAthlete = new HashMap<>();
        for (FightRecord f : all) {
            if (f.getAthlete() != null) {
                historyByAthlete.computeIfAbsent(f.getAthlete().getId(), k -> new java.util.ArrayList<>()).add(f);
            }
        }

        int evaluated = 0;
        int correct = 0;
        double brierSum = 0.0;

        for (FightRecord fight : all) {
            if (evaluated >= limit) break;
            if (fight.getEventDate() == null || fight.getResult() != FightResult.WIN) continue;
            Athlete winner = fight.getAthlete();
            Athlete loser = fight.getOpponentName() == null ? null : byName.get(fight.getOpponentName().trim().toLowerCase());
            if (winner == null || loser == null || winner.getId().equals(loser.getId())) continue;

            LocalDate cutoff = fight.getEventDate();
            List<FightRecord> priorA = priorFights(historyByAthlete.getOrDefault(winner.getId(), List.of()), cutoff);
            List<FightRecord> priorB = priorFights(historyByAthlete.getOrDefault(loser.getId(), List.of()), cutoff);
            if (priorA.isEmpty() || priorB.isEmpty()) continue;

            FightSimulationEngine.FightSimulationResult sim = engine.simulate(
                    winner, loser, null, null, priorA, priorB, 3, 200, 42L + evaluated);
            double probWinner = sim.probabilityA() / 100.0;
            if (probWinner >= 0.5) correct++;
            brierSum += Math.pow(1.0 - probWinner, 2);
            evaluated++;
        }

        double accuracyPct = evaluated == 0 ? 0.0 : Math.round((correct * 1000.0) / evaluated) / 10.0;
        double brierScore = evaluated == 0 ? 0.0 : Math.round((brierSum / evaluated) * 10000.0) / 10000.0;

        return new BacktestReport(
                evaluated, correct, accuracyPct, brierScore,
                FightSimulationEngine.METHODOLOGY_VERSION,
                "Backtesting executado estritamente com lutas anteriores à data de cada confronto (RN-10)."
        );
    }

    private List<FightRecord> priorFights(List<FightRecord> list, LocalDate cutoff) {
        return list.stream()
                .filter(f -> f.getEventDate() != null && f.getEventDate().isBefore(cutoff))
                .sorted((x, y) -> y.getEventDate().compareTo(x.getEventDate()))
                .limit(10)
                .toList();
    }

    public record BacktestReport(
            int fightsEvaluated,
            int correctPredictions,
            double accuracyPct,
            double brierScore,
            String methodologyVersion,
            String note
    ) {}
}
