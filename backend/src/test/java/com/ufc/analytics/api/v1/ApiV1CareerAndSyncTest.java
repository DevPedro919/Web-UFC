package com.ufc.analytics.api.v1;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.ufc.analytics.shared.service.UfcLiveSyncService;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class ApiV1CareerAndSyncTest {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    UfcLiveSyncService liveSyncService;

    @Test
    void careerFightsIngestSupportsNonUfcAndScopeFiltering() throws Exception {
        String payload = """
                {
                  "source": "sherdog-career",
                  "fights": [
                    {
                      "athletePublicId": "ath_pereira",
                      "opponentName": "Thomas Powell",
                      "eventName": "LFA 95",
                      "eventDate": "2020-11-20",
                      "division": "Middleweight",
                      "promotion": "LFA",
                      "result": "WIN",
                      "method": "KNOCKOUT",
                      "roundEnded": 1,
                      "timeEnded": "4:04",
                      "ufcFight": false
                    }
                  ]
                }
                """;
        mockMvc.perform(post("/api/v1/ingestion/fights")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("SUCCESS"))
                .andExpect(jsonPath("$.data.createdCount").value(1));

        mockMvc.perform(get("/api/v1/athletes/ath_pereira/fights")
                        .param("limit", "50")
                        .param("scope", "NON_UFC"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[*].promotion", hasItem("LFA")))
                .andExpect(jsonPath("$.data[*].ufcFight", hasItem(false)));

        mockMvc.perform(get("/api/v1/athletes/ath_pereira/fights")
                        .param("limit", "50")
                        .param("scope", "UFC"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[*].opponentName", not(hasItem("Thomas Powell"))));
    }

    @Test
    void cleanupNonUfcRemovesIneligibleButKeepsDwcs() throws Exception {
        // 1. Ingest two athletes without UFC fights
        String ingest = """
                {
                  "source": "test-roster",
                  "athletes": [
                    {"name": "Regional Only Fighter", "nationality": "Brasil", "division": "Lightweight"},
                    {"name": "DWCS Prospect", "nationality": "Brasil", "division": "Lightweight"}
                  ]
                }
                """;
        mockMvc.perform(post("/api/v1/ingestion/athletes")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(ingest))
                .andExpect(status().isOk());

        // Find DWCS Prospect publicId
        String dwcsResp = mockMvc.perform(get("/api/v1/athletes").param("q", "DWCS Prospect"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String dwcsId = com.jayway.jsonpath.JsonPath.read(dwcsResp, "$.data[0].publicId");

        // 2. Give DWCS Prospect a Contender Series fight (no UFC fight)
        String dwcsFight = """
                {
                  "source": "ufcstats",
                  "fights": [
                    {
                      "athletePublicId": "%s",
                      "opponentName": "Opponent X",
                      "eventName": "Dana White's Contender Series 70",
                      "eventDate": "2026-09-10",
                      "division": "Lightweight",
                      "result": "WIN",
                      "method": "KNOCKOUT",
                      "ufcFight": false,
                      "contenderSeries": true
                    }
                  ]
                }
                """.formatted(dwcsId);
        mockMvc.perform(post("/api/v1/ingestion/fights")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(dwcsFight))
                .andExpect(status().isOk());

        // 3. Run cleanup
        mockMvc.perform(post("/api/v1/ingestion/cleanup-non-ufc").param("dryRun", "false"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.ineligibleRemovedOrPending", greaterThanOrEqualTo(1)));

        // Regional Only Fighter must be removed; DWCS Prospect must remain
        mockMvc.perform(get("/api/v1/athletes").param("q", "Regional Only Fighter"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(0)));

        mockMvc.perform(get("/api/v1/athletes/" + dwcsId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name").value("DWCS Prospect"));
    }

    @Test
    void liveSyncParserExtractsEventsAndFightsFromScoreboardJson() {
        String json = """
                {
                  "events": [
                    {
                      "name": "UFC 336: Test vs. Sample",
                      "date": "2026-12-19T22:00Z",
                      "status": { "type": { "completed": true } },
                      "venues": [{ "fullName": "T-Mobile Arena", "address": { "city": "Las Vegas", "country": "USA" } }],
                      "competitions": [
                        {
                          "type": { "abbreviation": "Lightweight" },
                          "status": { "period": 2, "displayClock": "1:45", "type": { "completed": true } },
                          "details": [{ "type": { "text": "Unofficial Winner Kotko" } }],
                          "competitors": [
                            { "winner": true, "athlete": { "displayName": "Fighter One" }, "records": [{ "summary": "20-2-0" }] },
                            { "winner": false, "athlete": { "displayName": "Fighter Two" }, "records": [{ "summary": "18-4-0" }] }
                          ]
                        }
                      ]
                    }
                  ]
                }
                """;
        List<UfcLiveSyncService.RemoteEvent> events = liveSyncService.parseScoreboardEvents(json);
        assertEquals(1, events.size());
        assertEquals("UFC 336: Test vs. Sample", events.get(0).name());
        assertEquals(LocalDate.of(2026, 12, 19), events.get(0).date());
        assertEquals(1, events.get(0).fights().size());
        assertEquals("Fighter One", events.get(0).fights().get(0).fighterA());
        assertTrue(events.get(0).fights().get(0).winnerIsA());
    }

    @Test
    void photoBatchIngestionUpdatesLicensedPhotosAndRejectsMissingLicense() throws Exception {
        String valid = """
                {
                  "source": "wikimedia-commons",
                  "photos": [
                    {
                      "athletePublicId": "ath_makhachev",
                      "photoUrl": "https://upload.wikimedia.org/wikipedia/commons/example.jpg",
                      "photoLicense": "CC-BY-SA-4.0"
                    }
                  ]
                }
                """;
        mockMvc.perform(post("/api/v1/ingestion/photos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(valid))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("SUCCESS"))
                .andExpect(jsonPath("$.data.updatedCount").value(1));

        mockMvc.perform(get("/api/v1/athletes/ath_makhachev"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.photoUrl").value("https://upload.wikimedia.org/wikipedia/commons/example.jpg"))
                .andExpect(jsonPath("$.data.photoLicense").value("CC-BY-SA-4.0"));

        String missingLicense = """
                {
                  "source": "wikimedia-commons",
                  "photos": [
                    { "athletePublicId": "ath_makhachev", "photoUrl": "https://example.com/a.jpg", "photoLicense": "" }
                  ]
                }
                """;
        mockMvc.perform(post("/api/v1/ingestion/photos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(missingLicense))
                .andExpect(status().isBadRequest());
    }
}
