package com.ufc.analytics.shared.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ufc.analytics.shared.domain.Arena;
import com.ufc.analytics.shared.domain.Athlete;
import com.ufc.analytics.shared.domain.DataProvenance;
import com.ufc.analytics.shared.domain.FightRecord;
import com.ufc.analytics.shared.domain.IngestionRun;
import com.ufc.analytics.shared.domain.RealEvent;
import com.ufc.analytics.shared.domain.enums.AthleteStatus;
import com.ufc.analytics.shared.domain.enums.FightMethod;
import com.ufc.analytics.shared.domain.enums.FightResult;
import com.ufc.analytics.shared.repository.ArenaRepository;
import com.ufc.analytics.shared.repository.AthleteRepository;
import com.ufc.analytics.shared.repository.FightRecordRepository;
import com.ufc.analytics.shared.repository.IngestionRunRepository;
import com.ufc.analytics.shared.repository.RealEventRepository;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Checks public UFC scoreboard JSON feed (ESPN public API, no anti-bot gate)
 * for recent completed events and incrementally syncs missing events, fights,
 * arenas and updated records (API-18, RNF-06).
 */
@Service
public class UfcLiveSyncService {
    private static final Logger log = LoggerFactory.getLogger(UfcLiveSyncService.class);
    private static final String SOURCE_NAME = "espn-ufc-live";
    private static final String SCOREBOARD_URL = "https://site.api.espn.com/apis/site/v2/sports/mma/ufc/scoreboard?dates=%s-%s";
    private static final DateTimeFormatter ESPN_RANGE_FMT = DateTimeFormatter.BASIC_ISO_DATE;

    private final RealEventRepository realEventRepository;
    private final ArenaRepository arenaRepository;
    private final AthleteRepository athleteRepository;
    private final FightRecordRepository fightRecordRepository;
    private final IngestionRunRepository runRepository;
    private final AuditService auditService;
    private final ObjectMapper objectMapper;
    private final FightDedupeService fightDedupeService;

    public UfcLiveSyncService(RealEventRepository realEventRepository,
                              ArenaRepository arenaRepository,
                              AthleteRepository athleteRepository,
                              FightRecordRepository fightRecordRepository,
                              IngestionRunRepository runRepository,
                              AuditService auditService,
                              ObjectMapper objectMapper,
                              FightDedupeService fightDedupeService) {
        this.realEventRepository = realEventRepository;
        this.arenaRepository = arenaRepository;
        this.athleteRepository = athleteRepository;
        this.fightRecordRepository = fightRecordRepository;
        this.runRepository = runRepository;
        this.auditService = auditService;
        this.objectMapper = objectMapper;
        this.fightDedupeService = fightDedupeService;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> checkUpdates() {
        LocalDate today = LocalDate.now();
        LocalDate from = today.minusDays(365);
        String url = String.format(SCOREBOARD_URL, from.format(ESPN_RANGE_FMT), today.format(ESPN_RANGE_FMT));
        List<RemoteEvent> remote = parseScoreboardEvents(fetchJson(url));
        Set<String> knownKeys = knownEventKeys();

        List<RemoteEvent> missing = remote.stream()
                .filter(RemoteEvent::completed)
                .filter(e -> !knownKeys.contains(eventKey(e.name(), e.date())))
                .toList();

        LocalDate latestInDb = realEventRepository.findAll().stream()
                .map(RealEvent::getEventDate)
                .filter(d -> d != null)
                .max(LocalDate::compareTo)
                .orElse(null);

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("source", SOURCE_NAME);
        out.put("feedUrl", url);
        out.put("latestEventDateInDb", latestInDb);
        out.put("remoteEventsScanned", remote.size());
        out.put("newEventsCount", missing.size());
        out.put("newEvents", missing.stream().map(e -> Map.of(
                "name", e.name(),
                "date", e.date() != null ? e.date().toString() : "",
                "fightsCount", e.fights().size(),
                "city", e.city() != null ? e.city() : "",
                "country", e.country() != null ? e.country() : ""
        )).toList());
        return out;
    }

    @Transactional
    public IngestionRun syncNewEvents(int maxEvents) {
        IngestionRun run = new IngestionRun();
        run.setSource(SOURCE_NAME);
        run.setStatus("RUNNING");

        try {
            LocalDate today = LocalDate.now();
            LocalDate from = today.minusDays(365);
            String url = String.format(SCOREBOARD_URL, from.format(ESPN_RANGE_FMT), today.format(ESPN_RANGE_FMT));
            List<RemoteEvent> remote = parseScoreboardEvents(fetchJson(url)).stream()
                    .filter(RemoteEvent::completed)
                    .limit(Math.max(1, Math.min(maxEvents, 100)))
                    .toList();

            run.setTotalRead(remote.size());

            Map<String, RealEvent> existingEvents = new HashMap<>();
            for (RealEvent e : realEventRepository.findAll()) {
                existingEvents.put(eventKey(e.getName(), e.getEventDate()), e);
            }

            Map<String, Athlete> athletesByName = new HashMap<>();
            for (Athlete a : athleteRepository.findAll()) {
                if (a.getName() != null) {
                    athletesByName.putIfAbsent(normalizeName(a.getName()), a);
                }
            }

            int eventsCreated = 0;
            int fightsCreated = 0;
            int athletesCreated = 0;
            int athletesUpdated = 0;
            Instant now = Instant.now();

            for (RemoteEvent re : remote) {
                String key = eventKey(re.name(), re.date());
                RealEvent eventEntity = existingEvents.get(key);
                if (eventEntity == null) {
                    Arena arena = resolveOrCreateArena(re.arenaName(), re.city(), re.country(), now);
                    eventEntity = new RealEvent();
                    eventEntity.setPublicId("evt_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12));
                    eventEntity.setName(re.name());
                    eventEntity.setEventDate(re.date());
                    eventEntity.setCity(re.city());
                    eventEntity.setCountry(re.country());
                    eventEntity.setArena(arena);
                    eventEntity.setSourceName(SOURCE_NAME);
                    eventEntity.setSourceUrl(url);
                    eventEntity.setCollectedAt(now);
                    eventEntity.setValidatedAt(now);
                    realEventRepository.save(eventEntity);
                    existingEvents.put(key, eventEntity);
                    eventsCreated++;
                }

                boolean isDwcs = FightIngestionService.isContenderEvent(re.name(), null);
                for (ParsedFight pf : re.fights()) {
                    Athlete a = athletesByName.get(normalizeName(pf.fighterA()));
                    if (a == null) {
                        a = createNewAthlete(pf.fighterA(), pf.division(), pf.recordA(), url, now);
                        athletesByName.put(normalizeName(pf.fighterA()), a);
                        athletesCreated++;
                    } else if (applyRecordIfChanged(a, pf.recordA(), now)) {
                        athleteRepository.save(a);
                        athletesUpdated++;
                    }

                    Athlete b = athletesByName.get(normalizeName(pf.fighterB()));
                    if (b == null) {
                        b = createNewAthlete(pf.fighterB(), pf.division(), pf.recordB(), url, now);
                        athletesByName.put(normalizeName(pf.fighterB()), b);
                        athletesCreated++;
                    } else if (applyRecordIfChanged(b, pf.recordB(), now)) {
                        athleteRepository.save(b);
                        athletesUpdated++;
                    }

                    FightResult resA = pf.isDraw() ? FightResult.DRAW : (pf.winnerIsA() ? FightResult.WIN : FightResult.LOSS);
                    FightResult resB = pf.isDraw() ? FightResult.DRAW : (pf.winnerIsA() ? FightResult.LOSS : FightResult.WIN);

                    fightsCreated += saveFightIfAbsent(a, b.getName(), re, pf, resA, isDwcs, url, now);
                    fightsCreated += saveFightIfAbsent(b, a.getName(), re, pf, resB, isDwcs, url, now);
                }
            }

            run.setCreatedCount(eventsCreated + fightsCreated + athletesCreated);
            run.setUpdatedCount(athletesUpdated);
            run.setSkippedCount(Math.max(0, remote.size() - eventsCreated));
            run.setConflictCount(0);
            run.setStatus("SUCCESS");
            run.setMessage(eventsCreated == 0 && fightsCreated == 0
                    ? "Base já está atualizada até " + today + " (" + remote.size() + " eventos verificados)."
                    : String.format("Atualizado: %d novos eventos, %d registros de luta, %d novos atletas, %d cartéis atualizados.",
                            eventsCreated, fightsCreated, athletesCreated, athletesUpdated));
            run.setFinishedAt(Instant.now());
            return runRepository.save(run);
        } catch (Exception e) {
            log.warn("Live sync failed: {}", e.toString());
            run.setStatus("FAILED");
            run.setMessage("Falha ao sincronizar eventos recentes: " + e.getMessage());
            run.setFinishedAt(Instant.now());
            return runRepository.save(run);
        }
    }

    public List<RemoteEvent> parseScoreboardEvents(String json) {
        try {
            JsonNode root = objectMapper.readTree(json);
            JsonNode eventsNode = root.path("events");
            if (!eventsNode.isArray()) return List.of();

            List<RemoteEvent> events = new ArrayList<>();
            for (JsonNode ev : eventsNode) {
                String name = text(ev, "name");
                LocalDate date = parseIsoDate(text(ev, "date"));
                boolean completed = ev.path("status").path("type").path("completed").asBoolean(false);

                String arenaName = null;
                String city = null;
                String country = null;
                JsonNode venues = ev.path("venues");
                if (venues.isArray() && !venues.isEmpty()) {
                    JsonNode v = venues.get(0);
                    arenaName = text(v, "fullName");
                    city = text(v.path("address"), "city");
                    country = text(v.path("address"), "country");
                }

                List<ParsedFight> fights = new ArrayList<>();
                JsonNode comps = ev.path("competitions");
                if (comps.isArray()) {
                    for (JsonNode c : comps) {
                        if (!c.path("status").path("type").path("completed").asBoolean(completed)) continue;
                        JsonNode competitors = c.path("competitors");
                        if (!competitors.isArray() || competitors.size() < 2) continue;

                        JsonNode cA = competitors.get(0);
                        JsonNode cB = competitors.get(1);
                        String fighterA = text(cA.path("athlete"), "displayName");
                        String fighterB = text(cB.path("athlete"), "displayName");
                        if (fighterA == null || fighterB == null) continue;

                        boolean winA = cA.path("winner").asBoolean(false);
                        boolean winB = cB.path("winner").asBoolean(false);
                        boolean isDraw = !winA && !winB;

                        String division = text(c.path("type"), "abbreviation");
                        Integer round = c.path("status").path("period").isNumber() ? c.path("status").path("period").asInt() : null;
                        String time = text(c.path("status"), "displayClock");
                        FightMethod method = inferMethodFromDetails(c.path("details"));
                        String recA = extractRecordSummary(cA.path("records"));
                        String recB = extractRecordSummary(cB.path("records"));

                        fights.add(new ParsedFight(fighterA, fighterB, winA, isDraw, division, method, round, time, recA, recB));
                    }
                }
                if (name != null) {
                    events.add(new RemoteEvent(name, date, completed, arenaName, city, country, fights));
                }
            }
            return events;
        } catch (Exception e) {
            throw new IllegalStateException("Erro ao interpretar JSON do scoreboard: " + e.getMessage(), e);
        }
    }

    private FightMethod inferMethodFromDetails(JsonNode details) {
        if (!details.isArray()) return null;
        for (JsonNode d : details) {
            String t = d.path("type").path("text").asText("").toLowerCase(Locale.ROOT);
            if (t.contains("kotko") || t.contains("ko/tko") || t.contains("knockout")) return FightMethod.TECHNICAL_KNOCKOUT;
            if (t.contains("submission")) return FightMethod.SUBMISSION;
            if (t.contains("unanimous")) return FightMethod.DECISION_UNANIMOUS;
            if (t.contains("split")) return FightMethod.DECISION_SPLIT;
            if (t.contains("majority")) return FightMethod.DECISION_MAJORITY;
            if (t.contains("decision")) return FightMethod.DECISION_UNANIMOUS;
        }
        return null;
    }

    @Transactional
    public Map<String, Object> syncDwcs2026() {
        Instant now = Instant.now();
        int athletesCreated = 0;
        int athletesActivated = 0;
        int fightsCreated = 0;
        int eventsCreated = 0;

        try (InputStream is = getClass().getClassLoader().getResourceAsStream("data/dwcs_2026_fights.json")) {
            if (is == null) {
                throw new IllegalStateException("Arquivo data/dwcs_2026_fights.json não encontrado.");
            }
            JsonNode root = objectMapper.readTree(is);
            Map<String, Athlete> byName = new HashMap<>();
            for (Athlete a : athleteRepository.findAll()) {
                if (a.getName() != null) byName.putIfAbsent(normalizeName(a.getName()), a);
            }
            Map<String, RealEvent> existingEvents = new HashMap<>();
            for (RealEvent e : realEventRepository.findAll()) {
                existingEvents.put(eventKey(e.getName(), e.getEventDate()), e);
            }
            Arena apex = resolveOrCreateArena("UFC Apex", "Las Vegas", "United States", now);

            for (JsonNode item : root) {
                int week = item.path("week").asInt(0);
                String dateStr = item.path("date").asText("");
                LocalDate date = dateStr.isBlank() ? LocalDate.of(2026, 8, 11) : LocalDate.parse(dateStr);
                String division = item.path("division").asText("Catchweight").trim();
                String winnerName = item.path("winner").asText("").trim();
                String loserName = item.path("loser").asText("").trim();
                String methodText = item.path("method").asText("");
                Integer round = item.path("round").asInt(0) > 0 ? item.path("round").asInt() : null;
                String time = item.path("time").asText("");
                if (winnerName.isBlank() || loserName.isBlank()) continue;

                String evName = "Dana White's Contender Series 2026 - Week " + week;
                String evKey = eventKey(evName, date);
                RealEvent ev = existingEvents.get(evKey);
                if (ev == null) {
                    ev = new RealEvent();
                    ev.setPublicId("evt_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12));
                    ev.setName(evName);
                    ev.setEventDate(date);
                    ev.setArena(apex);
                    ev.setCity("Las Vegas");
                    ev.setCountry("United States");
                    ev.setSourceName("dwcs-2026-season-10");
                    ev.setSourceUrl("https://en.wikipedia.org/wiki/Dana_White%27s_Contender_Series_season_10");
                    ev.setCollectedAt(now);
                    ev.setValidatedAt(now);
                    ev = realEventRepository.save(ev);
                    existingEvents.put(evKey, ev);
                    eventsCreated++;
                }

                Athlete winner = byName.get(normalizeName(winnerName));
                if (winner == null) {
                    winner = createNewAthlete(winnerName, division, "1-0-0", "https://en.wikipedia.org/wiki/Dana_White%27s_Contender_Series_season_10", now);
                    byName.put(normalizeName(winnerName), winner);
                    athletesCreated++;
                } else {
                    boolean changed = false;
                    if (winner.getStatus() != AthleteStatus.ACTIVE) { winner.setStatus(AthleteStatus.ACTIVE); changed = true; }
                    if (winner.getDivision() == null || winner.getDivision().isBlank()) { winner.setDivision(division); changed = true; }
                    if (changed) { athleteRepository.save(winner); athletesActivated++; }
                }

                Athlete loser = byName.get(normalizeName(loserName));
                if (loser == null) {
                    loser = createNewAthlete(loserName, division, "0-1-0", "https://en.wikipedia.org/wiki/Dana_White%27s_Contender_Series_season_10", now);
                    byName.put(normalizeName(loserName), loser);
                    athletesCreated++;
                } else {
                    boolean changed = false;
                    if (loser.getStatus() != AthleteStatus.ACTIVE) { loser.setStatus(AthleteStatus.ACTIVE); changed = true; }
                    if (loser.getDivision() == null || loser.getDivision().isBlank()) { loser.setDivision(division); changed = true; }
                    if (changed) { athleteRepository.save(loser); athletesActivated++; }
                }

                FightMethod fm = parseDwcsMethod(methodText);
                RemoteEvent re = new RemoteEvent(evName, date, true, "UFC Apex", "Las Vegas", "United States", List.of());
                ParsedFight pf = new ParsedFight(winnerName, loserName, true, false, division, fm, round, time, null, null);
                fightsCreated += saveFightIfAbsent(winner, loser.getName(), re, pf, FightResult.WIN, true, "https://en.wikipedia.org/wiki/Dana_White%27s_Contender_Series_season_10", now);
                fightsCreated += saveFightIfAbsent(loser, winner.getName(), re, pf, FightResult.LOSS, true, "https://en.wikipedia.org/wiki/Dana_White%27s_Contender_Series_season_10", now);
            }
        } catch (Exception e) {
            throw new IllegalStateException("Erro ao sincronizar DWCS 2026: " + e.getMessage(), e);
        }

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("eventsCreated", eventsCreated);
        out.put("athletesCreated", athletesCreated);
        out.put("athletesActivated", athletesActivated);
        out.put("fightsCreated", fightsCreated);
        return out;
    }

    private FightMethod parseDwcsMethod(String text) {
        String t = text == null ? "" : text.toLowerCase(Locale.ROOT);
        if (t.contains("tko")) return FightMethod.TECHNICAL_KNOCKOUT;
        if (t.contains("ko")) return FightMethod.KNOCKOUT;
        if (t.contains("submission")) return FightMethod.SUBMISSION;
        if (t.contains("split")) return FightMethod.DECISION_SPLIT;
        if (t.contains("majority")) return FightMethod.DECISION_MAJORITY;
        if (t.contains("decision")) return FightMethod.DECISION_UNANIMOUS;
        return null;
    }

    private String normalizeName(String raw) {
        if (raw == null) return "";
        String nfd = java.text.Normalizer.normalize(raw, java.text.Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        return nfd.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9\\s]", " ").replaceAll("\\s+", " ").trim();
    }

    private String extractRecordSummary(JsonNode records) {
        if (!records.isArray() || records.isEmpty()) return null;
        return text(records.get(0), "summary");
    }

    private Arena resolveOrCreateArena(String arenaName, String city, String country, Instant now) {
        if (arenaName == null || arenaName.isBlank()) return null;
        if (city != null && country != null && arenaRepository.existsByNameIgnoreCaseAndCityIgnoreCaseAndCountryIgnoreCase(arenaName, city, country)) {
            return arenaRepository.findFirstByCityIgnoreCaseAndCountryIgnoreCase(city, country).orElse(null);
        }
        Arena a = new Arena();
        a.setPublicId("arn_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12));
        a.setName(arenaName);
        a.setCity(city);
        a.setCountry(country);
        a.setProvenance(new DataProvenance(SOURCE_NAME, null, now, now));
        a.setUpdatedAt(now);
        return arenaRepository.save(a);
    }

    private int saveFightIfAbsent(Athlete athlete, String opponentName, RemoteEvent re,
                                  ParsedFight pf, FightResult result, boolean isDwcs, String url, Instant now) {
        if (fightDedupeService.existsDuplicate(athlete.getId(), opponentName, re.date(), re.name())) {
            return 0;
        }
        FightRecord f = new FightRecord();
        f.setPublicId("fgt_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12));
        f.setAthlete(athlete);
        f.setOpponentName(opponentName);
        f.setEventName(re.name());
        f.setEventDate(re.date());
        f.setDivision(pf.division());
        f.setPromotion(isDwcs ? "DWCS" : "UFC");
        f.setResult(result);
        f.setMethod(pf.method());
        f.setRoundEnded(pf.round());
        f.setTimeEnded(pf.time());
        f.setIsUfcFight(!isDwcs);
        f.setContenderSeries(isDwcs);
        f.setTitleFight(false);
        f.setInterimTitle(false);
        f.setSourceName(SOURCE_NAME);
        f.setSourceUrl(url);
        f.setCollectedAt(now);
        f.setValidatedAt(now);
        fightRecordRepository.save(f);
        return 1;
    }

    private Athlete createNewAthlete(String name, String division, String recordSummary, String url, Instant now) {
        Athlete a = new Athlete();
        a.setPublicId("ath_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12));
        a.setName(name);
        a.setDivision(division);
        a.setStatus(AthleteStatus.ACTIVE);
        applyRecordParts(a, recordSummary);
        a.setProvenance(new DataProvenance(SOURCE_NAME, url, now, now));
        return athleteRepository.save(a);
    }

    private boolean applyRecordIfChanged(Athlete a, String recordSummary, Instant now) {
        if (recordSummary == null || recordSummary.isBlank()) return false;
        if (auditService.isOverridden("Athlete", a.getPublicId(), "wins")) return false;
        int[] parsed = parseRecord(recordSummary);
        if (parsed == null) return false;
        boolean changed = !Integer.valueOf(parsed[0]).equals(a.getWins())
                || !Integer.valueOf(parsed[1]).equals(a.getLosses())
                || !Integer.valueOf(parsed[2]).equals(a.getDraws());
        if (changed) {
            a.setWins(parsed[0]);
            a.setLosses(parsed[1]);
            a.setDraws(parsed[2]);
            a.setUpdatedAt(now);
        }
        return changed;
    }

    private void applyRecordParts(Athlete a, String recordSummary) {
        int[] parsed = parseRecord(recordSummary);
        if (parsed == null) return;
        a.setWins(parsed[0]);
        a.setLosses(parsed[1]);
        a.setDraws(parsed[2]);
    }

    private int[] parseRecord(String summary) {
        if (summary == null || summary.isBlank()) return null;
        String[] parts = summary.trim().split("-");
        if (parts.length < 2) return null;
        try {
            int w = Integer.parseInt(parts[0].trim());
            int l = Integer.parseInt(parts[1].trim());
            int d = parts.length >= 3 ? Integer.parseInt(parts[2].trim().replaceAll("[^0-9].*", "")) : 0;
            return new int[]{w, l, d};
        } catch (Exception e) {
            return null;
        }
    }

    private Set<String> knownEventKeys() {
        Set<String> keys = new HashSet<>();
        for (RealEvent e : realEventRepository.findAll()) {
            keys.add(eventKey(e.getName(), e.getEventDate()));
        }
        return keys;
    }

    private String eventKey(String name, LocalDate date) {
        String n = name == null ? "" : name.trim().toLowerCase(Locale.ROOT).replace(".", "");
        return n + "|" + (date != null ? date.toString() : "");
    }

    private String fetchJson(String url) {
        try {
            HttpURLConnection conn = (HttpURLConnection) URI.create(url).toURL().openConnection();
            conn.setRequestMethod("GET");
            conn.setConnectTimeout(8000);
            conn.setReadTimeout(12000);
            conn.setInstanceFollowRedirects(true);
            conn.setRequestProperty("Accept", "application/json");
            conn.setRequestProperty("User-Agent", "UFC-Analytics/1.0");
            int status = conn.getResponseCode();
            if (status >= 400) {
                throw new IllegalStateException("HTTP " + status + " em " + url);
            }
            try (InputStream in = conn.getInputStream()) {
                return new String(in.readAllBytes(), StandardCharsets.UTF_8);
            }
        } catch (Exception e) {
            throw new IllegalStateException("Erro ao acessar " + url + ": " + e.getMessage(), e);
        }
    }

    private String text(JsonNode node, String field) {
        if (node == null || node.isMissingNode()) return null;
        JsonNode val = node.path(field);
        if (val.isMissingNode() || val.isNull()) return null;
        String s = val.asText("").trim();
        return s.isEmpty() ? null : s;
    }

    private LocalDate parseIsoDate(String iso) {
        if (iso == null || iso.isBlank()) return null;
        try { return OffsetDateTime.parse(iso).toLocalDate(); }
        catch (Exception ignored) {
            try { return LocalDate.parse(iso.substring(0, Math.min(10, iso.length()))); }
            catch (Exception e) { return null; }
        }
    }

    public record RemoteEvent(String name, LocalDate date, boolean completed,
                              String arenaName, String city, String country, List<ParsedFight> fights) {}
    public record ParsedFight(String fighterA, String fighterB, boolean winnerIsA, boolean isDraw,
                              String division, FightMethod method, Integer round, String time,
                              String recordA, String recordB) {}
}
