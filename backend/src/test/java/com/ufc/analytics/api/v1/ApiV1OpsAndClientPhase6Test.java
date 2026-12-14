package com.ufc.analytics.api.v1;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
class ApiV1OpsAndClientPhase6Test {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    ObjectMapper objectMapper;

    @Test
    void opsHealthAndAlertsReturnMetricsAndRateLimitHeaders() throws Exception {
        mockMvc.perform(get("/api/v1/ops/health"))
                .andExpect(status().isOk())
                .andExpect(header().exists("X-RateLimit-Limit"))
                .andExpect(jsonPath("$.data.status").value("UP"))
                .andExpect(jsonPath("$.data.athletes", greaterThanOrEqualTo(4)));

        mockMvc.perform(get("/api/v1/ops/alerts"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.alertLevel", anyOf(is("OK"), is("WARNING"))));
    }

    @Test
    void backupAndRestoreVerificationRoundtripSucceeds() throws Exception {
        Path tempDir = Files.createTempDirectory("ufc-backup-test");
        MvcResult backupRes = mockMvc.perform(post("/api/v1/ops/backup")
                        .param("dir", tempDir.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("OK"))
                .andExpect(jsonPath("$.data.sizeBytes", greaterThan(100)))
                .andReturn();

        String filePath = objectMapper.readTree(backupRes.getResponse().getContentAsString())
                .path("data").path("filePath").asText();

        mockMvc.perform(post("/api/v1/ops/backup/verify-restore")
                        .param("filePath", filePath))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("RESTORE_VERIFIED"))
                .andExpect(jsonPath("$.data.restoredAthletes", greaterThanOrEqualTo(4)));
    }

    @Test
    void independentExternalClientConsumesPublishedOpenApiAndDataServices() throws Exception {
        // Simulates a separate module/client consuming only published /api-docs + /api/v1/*
        MvcResult openApi = mockMvc.perform(get("/api-docs"))
                .andExpect(status().isOk())
                .andReturn();
        assertTrue(openApi.getResponse().getContentAsString().contains("/api/v1/athletes"));

        MvcResult athletes = mockMvc.perform(get("/api/v1/athletes").param("size", "2"))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode root = objectMapper.readTree(athletes.getResponse().getContentAsString());
        assertTrue(root.path("data").isArray());
        assertTrue(root.path("data").size() >= 2);
        String firstId = root.path("data").get(0).path("publicId").asText();

        mockMvc.perform(get("/api/v1/athletes/" + firstId + "/profile"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.athlete.publicId").value(firstId));
    }
}
