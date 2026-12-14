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
class ApiV1QualityTest {

    @Autowired
    MockMvc mockMvc;

    @Test
    void photoWithoutLicenseUsesGenericPlaceholder() throws Exception {
        mockMvc.perform(post("/api/v1/athletes/ath_prochazka/corrections")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"field\":\"photoUrl\",\"value\":\"http://example.com/p.jpg\",\"reason\":\"t\",\"actor\":\"junit\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.photoUrl").value("/assets/athlete-placeholder.svg"));

        mockMvc.perform(post("/api/v1/athletes/ath_prochazka/corrections")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"field\":\"photoLicense\",\"value\":\"CC-BY\",\"reason\":\"t\",\"actor\":\"junit\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.photoUrl").value("http://example.com/p.jpg"));
    }

    @Test
    void lowerPrecedenceSourceRegistersConflictAndDoesNotOverwrite() throws Exception {
        String create = "{\"source\":\"official-ufcstats\",\"athletes\":[{\"name\":\"Test Precedence\",\"nationality\":\"Testland\",\"division\":\"Peso-Leve\"}]}";
        mockMvc.perform(post("/api/v1/ingestion/athletes").contentType(MediaType.APPLICATION_JSON).content(create))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.createdCount").value(1));

        String conflict = "{\"source\":\"wikipedia\",\"athletes\":[{\"name\":\"Test Precedence\",\"nationality\":\"Testland\",\"division\":\"Peso-Medio\"}]}";
        mockMvc.perform(post("/api/v1/ingestion/athletes").contentType(MediaType.APPLICATION_JSON).content(conflict))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/quality/conflicts").param("status", "OPEN"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[*].fieldName", hasItem("division")))
                .andExpect(jsonPath("$.data[*].incomingSource", hasItem("wikipedia")));

        mockMvc.perform(get("/api/v1/athletes").param("q", "Test Precedence"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].division").value("Peso-Leve"));
    }

    @Test
    void consistencyReportEndpointReturnsPayload() throws Exception {
        mockMvc.perform(get("/api/v1/quality/consistency"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalFights", greaterThanOrEqualTo(0)))
                .andExpect(jsonPath("$.data.mirroredResultMismatches", greaterThanOrEqualTo(0)));
    }
}
