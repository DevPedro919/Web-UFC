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
class ApiV1ConsistencyPhase1Test {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    ObjectMapper objectMapper;

    @Test
    void athletesSupportSortingAndChampionFilter() throws Exception {
        mockMvc.perform(get("/api/v1/athletes")
                        .param("champion", "true")
                        .param("sort", "wins")
                        .param("dir", "desc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(greaterThanOrEqualTo(2))))
                .andExpect(jsonPath("$.data[0].champion").value(true));
    }

    @Test
    void invalidSortOrDirectionReturns400WithStandardError() throws Exception {
        mockMvc.perform(get("/api/v1/athletes").param("sort", "nonExistentField"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message", containsString("ordenação inválido")));

        mockMvc.perform(get("/api/v1/arenas").param("dir", "sideways"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message", containsString("Direção de ordenação inválida")));
    }

    @Test
    void malformedJsonAndMissingParamReturn400() throws Exception {
        mockMvc.perform(post("/api/v1/arenas")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{invalid json"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message", containsString("JSON")));

        mockMvc.perform(get("/api/v1/comparisons/athletes").param("a", "ath_pereira"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message", containsString("b")));
    }

    @Test
    void rankingsAndDivisionsEndpointsReturnStructuredData() throws Exception {
        mockMvc.perform(get("/api/v1/rankings").param("division", "Lightweight"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(greaterThanOrEqualTo(2))))
                .andExpect(jsonPath("$.data[0].division").value("Lightweight"))
                .andExpect(jsonPath("$.meta.totalElements", greaterThanOrEqualTo(2)));

        mockMvc.perform(get("/api/v1/divisions"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[*].division", hasItems("Lightweight", "Light Heavyweight")))
                .andExpect(jsonPath("$.data[0].totalAthletes", greaterThanOrEqualTo(1)));
    }

    @Test
    void arenaHistoryAndEventLocationsReturnFactualSeparation() throws Exception {
        mockMvc.perform(get("/api/v1/arenas/arn_tmobile/history"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.arena.publicId").value("arn_tmobile"))
                .andExpect(jsonPath("$.data.arenaEventsCount", greaterThanOrEqualTo(2)))
                .andExpect(jsonPath("$.data.cityEventsCount", greaterThanOrEqualTo(2)));

        mockMvc.perform(get("/api/v1/events/locations"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(greaterThanOrEqualTo(1))))
                .andExpect(jsonPath("$.data[0].eventsCount", greaterThanOrEqualTo(1)));

        mockMvc.perform(get("/api/v1/events").param("city", "Las Vegas").param("sort", "eventDate").param("dir", "asc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(greaterThanOrEqualTo(2))));
    }

    @Test
    void eventCardCrudSupportsFilteringAndReturns204OnDelete() throws Exception {
        String body = """
                {
                  "name": "UFC Teste Fase 1",
                  "type": "NUMERADO",
                  "eventDate": "2026-12-20",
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
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.publicId", startsWith("card_")))
                .andReturn();

        JsonNode root = objectMapper.readTree(created.getResponse().getContentAsString());
        String cardId = root.path("data").path("publicId").asText();

        mockMvc.perform(get("/api/v1/event-cards").param("q", "Fase 1").param("type", "NUMERADO").param("sort", "name"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[*].publicId", hasItem(cardId)));

        mockMvc.perform(delete("/api/v1/event-cards/" + cardId))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/v1/event-cards/" + cardId))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void consistencyReportIncludesExpandedMetrics() throws Exception {
        mockMvc.perform(get("/api/v1/quality/consistency"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status", anyOf(is("OK"), is("ATTENTION"))))
                .andExpect(jsonPath("$.data.totalAthletes", greaterThanOrEqualTo(4)))
                .andExpect(jsonPath("$.data.duplicateFights", greaterThanOrEqualTo(0)))
                .andExpect(jsonPath("$.data.invalidPhysicalMeasurements", greaterThanOrEqualTo(0)))
                .andExpect(jsonPath("$.data.invalidDates", greaterThanOrEqualTo(0)))
                .andExpect(jsonPath("$.data.recordMismatches", greaterThanOrEqualTo(0)));
    }
}
