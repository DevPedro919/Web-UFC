package com.ufc.analytics.api.v1;

import static org.hamcrest.Matchers.*;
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
class ApiV1AnalysisPhase3Test {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    ObjectMapper objectMapper;

    @Test
    void fightAnalysisAndMatchmakingReturnScoredCriteriaAndRealism() throws Exception {
        mockMvc.perform(get("/api/v1/analysis/weights"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.sportsScoreBasePoints").value(90))
                .andExpect(jsonPath("$.data.fightWeights.technicalQuality").value(20));

        mockMvc.perform(post("/api/v1/analysis/fight")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fighterAPublicId\":\"ath_pereira\",\"fighterBPublicId\":\"ath_prochazka\",\"titleFight\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.aiGenerated").value(true))
                .andExpect(jsonPath("$.data.score", allOf(greaterThan(0.0), lessThanOrEqualTo(100.0))))
                .andExpect(jsonPath("$.data.criteria.technicalQuality.weight").value(20));

        mockMvc.perform(post("/api/v1/analysis/matchmaking")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fighterAPublicId\":\"ath_pereira\",\"fighterBPublicId\":\"ath_prochazka\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.realismLevel", not(emptyOrNullString())))
                .andExpect(jsonPath("$.data.matchmakingScore", greaterThan(0.0)));
    }

    @Test
    void cardAnalysisSeparatesSportingScoreFromOverallScoreWithLocation() throws Exception {
        String cardBody = """
                {
                  "name": "UFC Análise Fase 3",
                  "type": "NUMERADO",
                  "eventDate": "2026-12-28",
                  "country": "Estados Unidos",
                  "city": "Las Vegas",
                  "arenaPublicId": "arn_tmobile",
                  "fights": [
                    {
                      "fighterAPublicId": "ath_pereira",
                      "fighterBPublicId": "ath_prochazka",
                      "boutType": "MAIN_EVENT",
                      "orderIndex": 1,
                      "scheduledRounds": 5
                    },
                    {
                      "fighterAPublicId": "ath_makhachev",
                      "fighterBPublicId": "ath_oliveira",
                      "boutType": "CO_MAIN_EVENT",
                      "orderIndex": 2,
                      "scheduledRounds": 5
                    }
                  ]
                }
                """;
        MvcResult created = mockMvc.perform(post("/api/v1/event-cards")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cardBody))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode root = objectMapper.readTree(created.getResponse().getContentAsString());
        String cardId = root.path("data").path("publicId").asText();

        mockMvc.perform(post("/api/v1/analysis/event-cards/" + cardId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.overallScore", greaterThan(0.0)))
                .andExpect(jsonPath("$.data.sportingScore", greaterThan(0.0)))
                .andExpect(jsonPath("$.data.locationScore", greaterThan(0.0)))
                .andExpect(jsonPath("$.data.bestFight", not(emptyOrNullString())))
                .andExpect(jsonPath("$.data.fights", hasSize(2)));
    }
}
