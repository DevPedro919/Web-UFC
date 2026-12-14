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
class ApiV1ContractTest {

    @Autowired
    MockMvc mockMvc;

    @Test
    void athleteSearchReturnsPagedEnvelope() throws Exception {
        mockMvc.perform(get("/api/v1/athletes").param("size", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").isArray())
                .andExpect(jsonPath("$.data", hasSize(2)))
                .andExpect(jsonPath("$.meta.page").value(0))
                .andExpect(jsonPath("$.meta.size").value(2))
                .andExpect(jsonPath("$.meta.totalElements", greaterThanOrEqualTo(4)))
                .andExpect(jsonPath("$.data[0].publicId", not(emptyOrNullString())));
    }

    @Test
    void comparisonRejectsSameAthlete() throws Exception {
        mockMvc.perform(get("/api/v1/athletes/compare").param("a", "ath_pereira").param("b", "ath_pereira"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message", containsString("diferentes")));
    }

    @Test
    void manualCorrectionCreatesAuditAndBlocksOverwrite() throws Exception {
        mockMvc.perform(post("/api/v1/athletes/ath_pereira/corrections")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"field\":\"nickname\",\"value\":\"Poatan Teste\",\"reason\":\"teste\",\"actor\":\"junit\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.nickname").value("Poatan Teste"));

        mockMvc.perform(get("/api/v1/athletes/ath_pereira/audit"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].field").value("nickname"))
                .andExpect(jsonPath("$.data[0].newValue").value("Poatan Teste"));

        String ingest = "{\"source\":\"junit-import\",\"athletes\":[{\"name\":\"Alex Pereira\",\"nationality\":\"Brasil\",\"nickname\":\"NAO_SOBRESCREVER\",\"division\":\"Light Heavyweight\"}]}";
        mockMvc.perform(post("/api/v1/ingestion/athletes").contentType(MediaType.APPLICATION_JSON).content(ingest))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status", anyOf(is("SUCCESS"), is("PARTIAL"))));

        mockMvc.perform(get("/api/v1/athletes/ath_pereira"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.nickname").value("Poatan Teste"));
    }

    @Test
    void ingestionReportsConflictForHomonymWithoutNationality() throws Exception {
        String ingest = "{\"source\":\"junit-import\",\"athletes\":[{\"name\":\"Alex Pereira\",\"division\":\"Peso-Medio\"}]}";
        mockMvc.perform(post("/api/v1/ingestion/athletes").contentType(MediaType.APPLICATION_JSON).content(ingest))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.conflictCount").value(1))
                .andExpect(jsonPath("$.data.status").value("PARTIAL"));
    }

    @Test
    void completenessEndpointsReturnIndicator() throws Exception {
        mockMvc.perform(get("/api/v1/athletes/ath_pereira/completeness"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.entityType").value("athlete"))
                .andExpect(jsonPath("$.data.totalFields", greaterThan(0)))
                .andExpect(jsonPath("$.data.completenessPct", greaterThanOrEqualTo(0.0)));

        mockMvc.perform(get("/api/v1/ingestion/quality/athletes"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalAthletes", greaterThan(0)))
                .andExpect(jsonPath("$.data.completenessPct", greaterThanOrEqualTo(0.0)));
    }
}
