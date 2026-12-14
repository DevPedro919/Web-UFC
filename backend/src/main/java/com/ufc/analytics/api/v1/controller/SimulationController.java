package com.ufc.analytics.api.v1.controller;

import com.ufc.analytics.api.v1.dto.ApiResponse;
import com.ufc.analytics.shared.service.FightSimulationEngine;
import com.ufc.analytics.shared.service.SimulationBacktestService;
import com.ufc.analytics.shared.service.SimulationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/simulations")
@Tag(name = "Simulações", description = "Simulação Monte Carlo reproduzível por semente, execução assíncrona com progresso e backtesting histórico (API-33, RN-07..10)")
public class SimulationController {
    private final SimulationService simulationService;
    private final SimulationBacktestService backtestService;

    public SimulationController(SimulationService simulationService, SimulationBacktestService backtestService) {
        this.simulationService = simulationService;
        this.backtestService = backtestService;
    }

    @PostMapping("/fight")
    @Operation(summary = "Simula uma luta (1 a 5.000 execuções, reproduzível com seed)")
    public ApiResponse<FightSimulationEngine.FightSimulationResult> simulateFight(@Valid @RequestBody FightSimRequest req) {
        int rounds = req.scheduledRounds() != null ? req.scheduledRounds() : 3;
        int iterations = req.iterations() != null ? req.iterations() : 1000;
        return ApiResponse.of(simulationService.simulateFight(
                req.fighterAPublicId(), req.fighterBPublicId(), rounds, iterations, req.seed()));
    }

    @PostMapping("/event-cards/{cardPublicId}")
    @ResponseStatus(HttpStatus.ACCEPTED)
    @Operation(summary = "Inicia simulação assíncrona de um card completo (padrão 1.000 execuções)")
    public ApiResponse<SimulationService.SimulationJobDto> startCardSimulation(
            @PathVariable String cardPublicId,
            @RequestParam(defaultValue = "1000") int iterations,
            @RequestParam(required = false) Long seed) {
        return ApiResponse.of(simulationService.startCardSimulation(cardPublicId, iterations, seed));
    }

    @GetMapping("/jobs/{jobId}")
    @Operation(summary = "Consulta progresso e resultado de uma simulação assíncrona")
    public ApiResponse<SimulationService.SimulationJobDto> getJob(@PathVariable String jobId) {
        return ApiResponse.of(simulationService.getJob(jobId));
    }

    @GetMapping("/backtest")
    @Operation(summary = "Executa backtesting histórico usando apenas dados anteriores a cada luta (RN-10)")
    public ApiResponse<SimulationBacktestService.BacktestReport> backtest(@RequestParam(defaultValue = "100") int limit) {
        return ApiResponse.of(backtestService.runBacktest(limit));
    }

    public record FightSimRequest(
            @NotBlank String fighterAPublicId,
            @NotBlank String fighterBPublicId,
            Integer scheduledRounds,
            Integer iterations,
            Long seed
    ) {}
}
