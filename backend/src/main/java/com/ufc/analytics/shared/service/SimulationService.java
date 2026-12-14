package com.ufc.analytics.shared.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ufc.analytics.api.v1.dto.ValenceDto;
import com.ufc.analytics.modules.cardcreator.domain.BoutType;
import com.ufc.analytics.modules.cardcreator.domain.UserEventCard;
import com.ufc.analytics.modules.cardcreator.domain.UserEventFight;
import com.ufc.analytics.modules.cardcreator.repository.UserEventCardRepository;
import com.ufc.analytics.shared.domain.Athlete;
import com.ufc.analytics.shared.domain.FightRecord;
import com.ufc.analytics.shared.domain.SimulationJob;
import com.ufc.analytics.shared.exception.ResourceNotFoundException;
import com.ufc.analytics.shared.repository.AthleteRepository;
import com.ufc.analytics.shared.repository.FightRecordRepository;
import com.ufc.analytics.shared.repository.SimulationJobRepository;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ThreadLocalRandom;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Orchestrates single-fight and asynchronous full-card Monte Carlo simulations (API-33, RNF-04).
 */
@Service
public class SimulationService {
    private final AthleteRepository athleteRepository;
    private final FightRecordRepository fightRecordRepository;
    private final UserEventCardRepository cardRepository;
    private final SimulationJobRepository jobRepository;
    private final ValenceCalculationService valenceService;
    private final FightSimulationEngine engine;
    private final ObjectMapper objectMapper;

    public SimulationService(AthleteRepository athleteRepository,
                             FightRecordRepository fightRecordRepository,
                             UserEventCardRepository cardRepository,
                             SimulationJobRepository jobRepository,
                             ValenceCalculationService valenceService,
                             FightSimulationEngine engine,
                             ObjectMapper objectMapper) {
        this.athleteRepository = athleteRepository;
        this.fightRecordRepository = fightRecordRepository;
        this.cardRepository = cardRepository;
        this.jobRepository = jobRepository;
        this.valenceService = valenceService;
        this.engine = engine;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public FightSimulationEngine.FightSimulationResult simulateFight(String fighterAId, String fighterBId,
                                                                     int rounds, int iterations, Long seedOpt) {
        if (fighterAId.equals(fighterBId)) {
            throw new IllegalArgumentException("Selecione dois lutadores diferentes para simulação.");
        }
        Athlete a = athleteRepository.findByPublicId(fighterAId)
                .orElseThrow(() -> new ResourceNotFoundException("Atleta não encontrado: " + fighterAId));
        Athlete b = athleteRepository.findByPublicId(fighterBId)
                .orElseThrow(() -> new ResourceNotFoundException("Atleta não encontrado: " + fighterBId));

        long seed = seedOpt != null ? seedOpt : ThreadLocalRandom.current().nextLong(1, Long.MAX_VALUE);
        ValenceDto va = valenceService.getOrCalculate(a.getPublicId());
        ValenceDto vb = valenceService.getOrCalculate(b.getPublicId());
        List<FightRecord> fa = fightRecordRepository.findByAthletePublicIdOrderByEventDateDesc(a.getPublicId(), PageRequest.of(0, 15));
        List<FightRecord> fb = fightRecordRepository.findByAthletePublicIdOrderByEventDateDesc(b.getPublicId(), PageRequest.of(0, 15));

        return engine.simulate(a, b, va, vb, fa, fb, rounds, iterations, seed);
    }

    @Transactional
    public SimulationJobDto startCardSimulation(String cardPublicId, int iterations, Long seedOpt) {
        UserEventCard card = cardRepository.findDetailedByPublicId(cardPublicId)
                .orElseThrow(() -> new ResourceNotFoundException("Card não encontrado: " + cardPublicId));

        int runs = Math.max(1, Math.min(iterations, 5000));
        long seed = seedOpt != null ? seedOpt : ThreadLocalRandom.current().nextLong(1, Long.MAX_VALUE);

        SimulationJob job = new SimulationJob();
        job.setPublicId("sim_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12));
        job.setTargetType("EVENT_CARD");
        job.setTargetPublicId(card.getPublicId());
        job.setIterations(runs);
        job.setSeed(seed);
        job.setStatus("PENDING");
        job.setProgressPct(0);
        job.setMethodologyVersion(FightSimulationEngine.METHODOLOGY_VERSION);
        job = jobRepository.save(job);

        final String jobId = job.getPublicId();
        CompletableFuture.runAsync(() -> executeCardSimulation(jobId, card.getPublicId(), runs, seed));
        return toDto(job);
    }

    @Transactional(readOnly = true)
    public SimulationJobDto getJob(String jobId) {
        SimulationJob job = jobRepository.findByPublicId(jobId)
                .orElseThrow(() -> new ResourceNotFoundException("Simulação não encontrada: " + jobId));
        return toDto(job);
    }

    protected void executeCardSimulation(String jobId, String cardPublicId, int runs, long baseSeed) {
        SimulationJob job = jobRepository.findByPublicId(jobId).orElse(null);
        if (job == null) return;
        try {
            job.setStatus("RUNNING");
            jobRepository.save(job);

            UserEventCard card = cardRepository.findDetailedByPublicId(cardPublicId)
                    .orElseThrow(() -> new ResourceNotFoundException("Card não encontrado: " + cardPublicId));
            List<UserEventFight> fights = card.getFights() == null ? List.of() : card.getFights();
            int total = Math.max(1, fights.size());
            List<CardFightSimulation> results = new ArrayList<>();

            for (int i = 0; i < fights.size(); i++) {
                UserEventFight f = fights.get(i);
                Athlete a = f.getFighterA();
                Athlete b = f.getFighterB();
                ValenceDto va = valenceService.getOrCalculate(a.getPublicId());
                ValenceDto vb = valenceService.getOrCalculate(b.getPublicId());
                List<FightRecord> fa = fightRecordRepository.findByAthletePublicIdOrderByEventDateDesc(a.getPublicId(), PageRequest.of(0, 15));
                List<FightRecord> fb = fightRecordRepository.findByAthletePublicIdOrderByEventDateDesc(b.getPublicId(), PageRequest.of(0, 15));

                int rounds = f.getScheduledRounds() != null ? f.getScheduledRounds() : (f.getBoutType() == BoutType.MAIN_EVENT ? 5 : 3);
                long fightSeed = baseSeed + i * 31L;
                FightSimulationEngine.FightSimulationResult res = engine.simulate(a, b, va, vb, fa, fb, rounds, runs, fightSeed);
                results.add(new CardFightSimulation(f.getPublicId(), f.getBoutType(), f.getOrderIndex(), res));

                job.setProgressPct((int) Math.round(((i + 1) * 100.0) / total));
                jobRepository.save(job);
            }

            CardSimulationResult payload = new CardSimulationResult(
                    card.getPublicId(), card.getName(), card.getVersion(),
                    runs, baseSeed, results, FightSimulationEngine.DISCLAIMER,
                    FightSimulationEngine.METHODOLOGY_VERSION
            );
            job.setResultJson(objectMapper.writeValueAsString(payload));
            job.setProgressPct(100);
            job.setStatus("COMPLETED");
            job.setFinishedAt(Instant.now());
            jobRepository.save(job);
        } catch (Exception e) {
            job.setStatus("FAILED");
            job.setErrorMessage(e.getMessage());
            job.setFinishedAt(Instant.now());
            jobRepository.save(job);
        }
    }

    private SimulationJobDto toDto(SimulationJob job) {
        JsonNode resultNode = null;
        if (job.getResultJson() != null) {
            try { resultNode = objectMapper.readTree(job.getResultJson()); } catch (Exception ignored) {}
        }
        return new SimulationJobDto(
                job.getPublicId(), job.getTargetType(), job.getTargetPublicId(),
                job.getIterations(), job.getSeed(), job.getStatus(), job.getProgressPct(),
                job.getMethodologyVersion(), resultNode, job.getErrorMessage(),
                job.getCreatedAt(), job.getFinishedAt()
        );
    }

    public record CardFightSimulation(
            String fightPublicId, BoutType boutType, Integer orderIndex,
            FightSimulationEngine.FightSimulationResult simulation
    ) {}

    public record CardSimulationResult(
            String cardPublicId, String cardName, Integer cardVersion,
            int iterations, long seed, List<CardFightSimulation> fights,
            String disclaimer, String methodologyVersion
    ) {}

    public record SimulationJobDto(
            String jobId, String targetType, String targetPublicId,
            Integer iterations, Long seed, String status, Integer progressPct,
            String methodologyVersion, JsonNode result, String errorMessage,
            Instant createdAt, Instant finishedAt
    ) {}
}
