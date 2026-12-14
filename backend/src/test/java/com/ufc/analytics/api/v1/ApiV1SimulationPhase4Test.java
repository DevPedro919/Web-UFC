package com.ufc.analytics.api.v1;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
class ApiV1SimulationPhase4Test {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    ObjectMapper objectMapper;

    @Test
    void sameSeedProducesIdenticalFightSimulationResults() throws Exception {
        String body = "{\"fighterAPublicId\":\"ath_pereira\",\"fighterBPublicId\":\"ath_prochazka\",\"scheduledRounds\":5,\"iterations\":1000,\"seed\":123456}";

        MvcResult r1 = mockMvc.perform(post("/api/v1/simulations/fight")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.iterations").value(1000))
                .andExpect(jsonPath("$.data.seed").value(123456))
                .andExpect(jsonPath("$.data.aiGenerated").value(true))
                .andReturn();

        MvcResult r2 = mockMvc.perform(post("/api/v1/simulations/fight")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk())
                .andReturn();

        JsonNode d1 = objectMapper.readTree(r1.getResponse().getContentAsString()).path("data");
        JsonNode d2 = objectMapper.readTree(r2.getResponse().getContentAsString()).path("data");
        assertEquals(d1.path("winsA").asInt(), d2.path("winsA").asInt());
        assertEquals(d1.path("winsB").asInt(), d2.path("winsB").asInt());
        assertEquals(d1.path("methodDistribution"), d2.path("methodDistribution"));
    }

    @Test
    void asyncCardSimulationCompletesWithProgressAndResult() throws Exception {
        String cardBody = """
                {
                  "name": "UFC Simulação Fase 4",
                  "type": "NUMERADO",
                  "eventDate": "2026-12-30",
                  "country": "Brasil",
                  "city": "São Paulo",
                  "arenaPublicId": "arn_tmobile",
                  "fights": [
                    {
                      "fighterAPublicId": "ath_pereira",
                      "fighterBPublicId": "ath_prochazka",
                      "boutType": "MAIN_EVENT",
                      "orderIndex": 1,
                      "scheduledRounds": 5
                    }
                  ]
                }
                """;
        MvcResult created = mockMvc.perform(post("/api/v1/event-cards")
                        .contentType(MediaType.APPLICATION_JSON).content(cardBody))
                .andExpect(status().isCreated())
                .andReturn();
        String cardId = objectMapper.readTree(created.getResponse().getContentAsString()).path("data").path("publicId").asText();

        MvcResult started = mockMvc.perform(post("/api/v1/simulations/event-cards/" + cardId)
                        .param("iterations", "1000")
                        .param("seed", "999"))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.data.jobId", startsWith("sim_")))
                .andReturn();
        String jobId = objectMapper.readTree(started.getResponse().getContentAsString()).path("data").path("jobId").asText();

        String status = "PENDING";
        String lastJson = "";
        for (int i = 0; i < 30; i++) {
            MvcResult poll = mockMvc.perform(get("/api/v1/simulations/jobs/" + jobId))
                    .andExpect(status().isOk())
                    .andReturn();
            lastJson = poll.getResponse().getContentAsString();
            status = objectMapper.readTree(lastJson).path("data").path("status").asText();
            if ("COMPLETED".equals(status) || "FAILED".equals(status)) break;
            Thread.sleep(100);
        }
        assertEquals("COMPLETED", status, "Job output: " + lastJson);
        JsonNode jobData = objectMapper.readTree(lastJson).path("data");
        assertEquals(100, jobData.path("progressPct").asInt());
        assertEquals(1, jobData.path("result").path("fights").size());
    }

    @Test
    void backtestEndpointReturnsHistoricalCalibrationReport() throws Exception {
        mockMvc.perform(get("/api/v1/simulations/backtest").param("limit", "20"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.fightsEvaluated", greaterThanOrEqualTo(0)))
                .andExpect(jsonPath("$.data.accuracyPct", greaterThanOrEqualTo(0.0)));
    }
}
