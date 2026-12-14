package com.ufc.analytics.api.v1;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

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
class ApiV1CardVersioningPhase5Test {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    ObjectMapper objectMapper;

    @Test
    void updatingCardPreservesVersionSnapshotsAndComputesDiff() throws Exception {
        String v1Body = """
                {
                  "name": "UFC Versionamento",
                  "type": "NUMERADO",
                  "eventDate": "2026-12-29",
                  "country": "Estados Unidos",
                  "city": "Las Vegas",
                  "arenaPublicId": "arn_tmobile",
                  "fights": [
                    {
                      "fighterAPublicId": "ath_pereira",
                      "fighterBPublicId": "ath_prochazka",
                      "boutType": "MAIN_EVENT",
                      "orderIndex": 1,
                      "scheduledRounds": 5,
                      "division": "Light Heavyweight",
                      "titleFight": true,
                      "fightStatus": "CONFIRMED",
                      "isBackup": false
                    }
                  ]
                }
                """;
        MvcResult created = mockMvc.perform(post("/api/v1/event-cards")
                        .contentType(MediaType.APPLICATION_JSON).content(v1Body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.version").value(1))
                .andExpect(jsonPath("$.data.fights[0].titleFight").value(true))
                .andExpect(jsonPath("$.data.fights[0].fightStatus").value("CONFIRMED"))
                .andReturn();
        String cardId = objectMapper.readTree(created.getResponse().getContentAsString()).path("data").path("publicId").asText();

        String v2Body = """
                {
                  "name": "UFC Versionamento",
                  "type": "NUMERADO",
                  "eventDate": "2026-12-29",
                  "country": "Brasil",
                  "city": "São Paulo",
                  "arenaPublicId": "arn_msg",
                  "fights": [
                    {
                      "fighterAPublicId": "ath_pereira",
                      "fighterBPublicId": "ath_prochazka",
                      "boutType": "MAIN_EVENT",
                      "orderIndex": 1,
                      "scheduledRounds": 5,
                      "division": "Light Heavyweight",
                      "titleFight": true,
                      "fightStatus": "CONFIRMED",
                      "isBackup": false
                    },
                    {
                      "fighterAPublicId": "ath_makhachev",
                      "fighterBPublicId": "ath_oliveira",
                      "boutType": "CO_MAIN_EVENT",
                      "orderIndex": 2,
                      "scheduledRounds": 5,
                      "division": "Lightweight",
                      "titleFight": false,
                      "fightStatus": "SPECULATED",
                      "isBackup": true,
                      "backupPriority": "HIGH"
                    }
                  ]
                }
                """;
        mockMvc.perform(put("/api/v1/event-cards/" + cardId)
                        .contentType(MediaType.APPLICATION_JSON).content(v2Body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.version").value(2));

        mockMvc.perform(get("/api/v1/event-cards/" + cardId + "/versions"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(2)))
                .andExpect(jsonPath("$.data[0].versionNumber").value(2))
                .andExpect(jsonPath("$.data[1].versionNumber").value(1));

        mockMvc.perform(get("/api/v1/event-cards/" + cardId + "/versions/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.snapshot.fights", hasSize(1)))
                .andExpect(jsonPath("$.data.overallScore", greaterThan(0.0)));

        mockMvc.perform(get("/api/v1/event-cards/" + cardId + "/versions/compare")
                        .param("from", "1").param("to", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.locationChanged").value(true))
                .andExpect(jsonPath("$.data.addedFights", hasSize(1)))
                .andExpect(jsonPath("$.data.removedFights", hasSize(0)));
    }
}
