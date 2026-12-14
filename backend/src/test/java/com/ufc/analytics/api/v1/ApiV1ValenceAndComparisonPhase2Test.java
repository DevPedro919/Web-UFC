package com.ufc.analytics.api.v1;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class ApiV1ValenceAndComparisonPhase2Test {

    @Autowired
    MockMvc mockMvc;

    @Test
    void valencesReturnAiLabeledScoresAndMethodologyVersion() throws Exception {
        mockMvc.perform(get("/api/v1/athletes/ath_pereira/valences"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.aiGenerated").value(true))
                .andExpect(jsonPath("$.data.methodologyVersion").value("v2.0-division-percentiles"))
                .andExpect(jsonPath("$.data.boxing", allOf(greaterThanOrEqualTo(0), lessThanOrEqualTo(100))))
                .andExpect(jsonPath("$.data.knockoutPower", greaterThan(50)));
    }

    @Test
    void athleteWithoutDataHasUnavailableValencesAndLowConfidence() throws Exception {
        String ingest = """
                {
                  "source": "junit-empty",
                  "athletes": [{"name": "No Stats Fighter", "nationality": "Brasil", "division": "Lightweight"}]
                }
                """;
        mockMvc.perform(post("/api/v1/ingestion/athletes").contentType(MediaType.APPLICATION_JSON).content(ingest))
                .andExpect(status().isOk());

        String listResp = mockMvc.perform(get("/api/v1/athletes").param("q", "No Stats Fighter"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String id = com.jayway.jsonpath.JsonPath.read(listResp, "$.data[0].publicId");

        mockMvc.perform(get("/api/v1/athletes/" + id + "/valences"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.confidence").value("LOW"))
                .andExpect(jsonPath("$.data.boxing").value(nullValue()))
                .andExpect(jsonPath("$.data.aiGenerated").value(true));
    }

    @Test
    void evolutionEndpointReturnsChronologicalTimelineAndValenceHistory() throws Exception {
        mockMvc.perform(get("/api/v1/athletes/ath_makhachev/valences"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/athletes/ath_makhachev/evolution"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.athletePublicId").value("ath_makhachev"))
                .andExpect(jsonPath("$.data.fightTimeline", hasSize(greaterThanOrEqualTo(5))))
                .andExpect(jsonPath("$.data.valenceHistory", hasSize(greaterThanOrEqualTo(1))));
    }

    @Test
    void advancedComparisonIncludesValencesStyleInteractionAndKeyFactors() throws Exception {
        mockMvc.perform(get("/api/v1/comparisons/athletes")
                        .param("a", "ath_pereira")
                        .param("b", "ath_makhachev"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.athleteA.publicId").value("ath_pereira"))
                .andExpect(jsonPath("$.data.athleteB.publicId").value("ath_makhachev"))
                .andExpect(jsonPath("$.data.valencesA.aiGenerated").value(true))
                .andExpect(jsonPath("$.data.valencesB.aiGenerated").value(true))
                .andExpect(jsonPath("$.data.recentFightsA", hasSize(5)))
                .andExpect(jsonPath("$.data.recentFightsB", hasSize(5)))
                .andExpect(jsonPath("$.data.styleInteraction.matchupType", not(emptyOrNullString())))
                .andExpect(jsonPath("$.data.keyFactors", hasSize(greaterThanOrEqualTo(1))));
    }
}
