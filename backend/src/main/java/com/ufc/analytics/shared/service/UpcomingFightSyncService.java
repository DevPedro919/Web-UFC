package com.ufc.analytics.shared.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ufc.analytics.shared.domain.Athlete;
import com.ufc.analytics.shared.domain.UpcomingFight;
import com.ufc.analytics.shared.repository.AthleteRepository;
import com.ufc.analytics.shared.repository.UpcomingFightRepository;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UpcomingFightSyncService {
    private static final Logger log = LoggerFactory.getLogger(UpcomingFightSyncService.class);
    private static final String SOURCE_NAME = "espn-ufc-schedule";
    private static final String SCOREBOARD_URL = "https://site.api.espn.com/apis/site/v2/sports/mma/ufc/scoreboard?dates=%s-%s";
    private static final String ESPN_HEADSHOT_CDN = "https://a.espncdn.com/i/headshots/mma/players/full/%s.png";
    private static final DateTimeFormatter ESPN_RANGE_FMT = DateTimeFormatter.BASIC_ISO_DATE;

    private final UpcomingFightRepository upcomingFightRepository;
    private final AthleteRepository athleteRepository;
    private final ObjectMapper objectMapper;
    private final AuditService auditService;

    public UpcomingFightSyncService(UpcomingFightRepository upcomingFightRepository, AthleteRepository athleteRepository, ObjectMapper objectMapper, AuditService auditService) {
        this.upcomingFightRepository = upcomingFightRepository;
        this.athleteRepository = athleteRepository;
        this.objectMapper = objectMapper;
        this.auditService = auditService;
    }

    @Transactional
    public Map<String, Object> syncUpcoming(int daysAhead) {
        LocalDate today = LocalDate.now();
        LocalDate to = today.plusDays(Math.max(7, Math.min(daysAhead, 180)));
        String url = String.format(SCOREBOARD_URL, today.minusDays(1).format(ESPN_RANGE_FMT), to.format(ESPN_RANGE_FMT));
        String json = fetchJson(url);
        List<UpcomingFight> parsed = parse(json, url);

        // also load optional manual tapology json
        List<UpcomingFight> manual = loadManualJson();
        parsed.addAll(manual);

        List<UpcomingFight> existing = new ArrayList<>();
        for (UpcomingFight f : upcomingFightRepository.findAll()) {
            existing.add(f);
        }

        // athlete photo/name resolution
        Map<String, Athlete> athletes = new HashMap<>();
        athleteRepository.findAll().forEach(a -> {
            if (a.getName() != null) athletes.put(norm(a.getName()), a);
        });

        int created = 0;
        int updated = 0;
        Instant now = Instant.now();
        for (UpcomingFight f : parsed) {
            // Same bout may arrive from ESPN and the manual JSON with event/date variants.
            UpcomingFight ex = findExisting(f, existing);
            enrichAthlete(f, true, athletes);
            enrichAthlete(f, false, athletes);
            if (ex == null) {
                f.setPublicId("upf_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12));
                f.setUpdatedAt(now);
                upcomingFightRepository.save(f);
                existing.add(f);
                created++;
            } else {
                boolean changed = merge(ex, f, now);
                if (changed) { upcomingFightRepository.save(ex); updated++; }
            }
        }

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("source", SOURCE_NAME);
        out.put("feedUrl", url);
        out.put("scanned", parsed.size());
        out.put("created", created);
        out.put("updated", updated);
        out.put("totalUpcoming", upcomingFightRepository.findByEventDateGreaterThanEqualOrderByEventDateAscBoutOrderAsc(today.minusDays(1)).size());
        return out;
    }

    private void enrichAthlete(UpcomingFight f, boolean aSide, Map<String, Athlete> athletes) {
        String name = aSide ? f.getFighterAName() : f.getFighterBName();
        Athlete ref = athletes.get(norm(name));
        if (ref == null) return;
        if (aSide) {
            if (f.getFighterAPublicId() == null) f.setFighterAPublicId(ref.getPublicId());
            if (isMissingPhoto(f.getFighterAPhotoUrl()) && !isMissingPhoto(ref.getPhotoUrl())) f.setFighterAPhotoUrl(ref.getPhotoUrl());
            if (f.getFighterAName() == null || f.getFighterAName().isBlank()) f.setFighterAName(ref.getName());
            backfillAthletePhoto(ref, f.getFighterAPhotoUrl());
        } else {
            if (f.getFighterBPublicId() == null) f.setFighterBPublicId(ref.getPublicId());
            if (isMissingPhoto(f.getFighterBPhotoUrl()) && !isMissingPhoto(ref.getPhotoUrl())) f.setFighterBPhotoUrl(ref.getPhotoUrl());
            if (f.getFighterBName() == null || f.getFighterBName().isBlank()) f.setFighterBName(ref.getName());
            backfillAthletePhoto(ref, f.getFighterBPhotoUrl());
        }
    }

    private boolean merge(UpcomingFight ex, UpcomingFight f, Instant now) {
        boolean c = false;
        if (ex.getEventPublicId() == null && f.getEventPublicId() != null) { ex.setEventPublicId(f.getEventPublicId()); c = true; }
        if (ex.getCity() == null && f.getCity() != null) { ex.setCity(f.getCity()); c = true; }
        if (ex.getCountry() == null && f.getCountry() != null) { ex.setCountry(f.getCountry()); c = true; }
        if (ex.getArenaName() == null && f.getArenaName() != null) { ex.setArenaName(f.getArenaName()); c = true; }
        if (ex.getDivision() == null && f.getDivision() != null) { ex.setDivision(f.getDivision()); c = true; }
        if (ex.getScheduledRounds() == null && f.getScheduledRounds() != null) { ex.setScheduledRounds(f.getScheduledRounds()); c = true; }
        if (ex.getBoutOrder() == null && f.getBoutOrder() != null) { ex.setBoutOrder(f.getBoutOrder()); c = true; }
        if (ex.getTitleFight() == null && f.getTitleFight() != null) { ex.setTitleFight(f.getTitleFight()); c = true; }
        if (ex.getFighterAPublicId() == null && f.getFighterAPublicId() != null) { ex.setFighterAPublicId(f.getFighterAPublicId()); c = true; }
        if (ex.getFighterBPublicId() == null && f.getFighterBPublicId() != null) { ex.setFighterBPublicId(f.getFighterBPublicId()); c = true; }
        if (isMissingPhoto(ex.getFighterAPhotoUrl()) && !isMissingPhoto(f.getFighterAPhotoUrl())) { ex.setFighterAPhotoUrl(f.getFighterAPhotoUrl()); c = true; }
        if (isMissingPhoto(ex.getFighterBPhotoUrl()) && !isMissingPhoto(f.getFighterBPhotoUrl())) { ex.setFighterBPhotoUrl(f.getFighterBPhotoUrl()); c = true; }
        if (c) ex.setUpdatedAt(now);
        return c;
    }

    public List<UpcomingFight> parse(String json, String sourceUrl) {
        List<UpcomingFight> out = new ArrayList<>();
        try {
            JsonNode root = objectMapper.readTree(json);
            JsonNode eventsNode = root.path("events");
            if (!eventsNode.isArray()) return out;
            for (JsonNode ev : eventsNode) {
                String name = text(ev, "name");
                LocalDate date = parseIsoDate(text(ev, "date"));
                if (name == null || date == null) continue;
                if (date.isBefore(LocalDate.now().minusDays(1))) continue;
                boolean completed = ev.path("status").path("type").path("completed").asBoolean(false);
                if (completed) continue; // only future/scheduled
                String arenaName = null, city = null, country = null;
                JsonNode venues = ev.path("venues");
                if (venues.isArray() && !venues.isEmpty()) {
                    JsonNode v = venues.get(0);
                    arenaName = text(v, "fullName");
                    city = text(v.path("address"), "city");
                    country = text(v.path("address"), "country");
                }
                String eventPublicId = "evt_" + Math.abs((name + "|" + date).hashCode());
                JsonNode comps = ev.path("competitions");
                if (!comps.isArray()) continue;
                int order = 0;
                for (JsonNode c : comps) {
                    JsonNode competitors = c.path("competitors");
                    if (!competitors.isArray() || competitors.size() < 2) continue;
                    JsonNode cA = competitors.get(0);
                    JsonNode cB = competitors.get(1);
                    String fighterA = text(cA.path("athlete"), "displayName");
                    String fighterB = text(cB.path("athlete"), "displayName");
                    if (fighterA == null || fighterB == null) continue;
                    // skip completed bouts
                    boolean compCompleted = c.path("status").path("type").path("completed").asBoolean(false);
                    if (compCompleted) continue;

                    UpcomingFight f = new UpcomingFight();
                    f.setEventPublicId(eventPublicId);
                    f.setEventName(name);
                    f.setEventDate(date);
                    f.setCity(city); f.setCountry(country); f.setArenaName(arenaName);
                    f.setFighterAName(fighterA);
                    f.setFighterBName(fighterB);
                    f.setFighterAPhotoUrl(espnHeadshotUrl(cA));
                    f.setFighterBPhotoUrl(espnHeadshotUrl(cB));
                    f.setDivision(text(c.path("type"), "abbreviation"));
                    Integer rounds = c.path("format").path("regulation").path("periods").isNumber() ? c.path("format").path("regulation").path("periods").asInt() : null;
                    f.setScheduledRounds(rounds);
                    f.setBoutOrder(order++);
                    // title fight heuristic
                    String headline = text(c, "headline");
                    f.setTitleFight(headline != null && headline.toLowerCase(Locale.ROOT).contains("title"));
                    f.setSourceName(SOURCE_NAME);
                    f.setSourceUrl(sourceUrl);
                    out.add(f);
                }
            }
        } catch (Exception e) {
            log.warn("Failed to parse upcoming scoreboard: {}", e.toString());
        }
        return out;
    }

    private List<UpcomingFight> loadManualJson() {
        List<UpcomingFight> out = new ArrayList<>();
        try (InputStream is = getClass().getClassLoader().getResourceAsStream("data/upcoming_fights.json")) {
            if (is == null) {
                // also try file system
                java.io.File f = new java.io.File("backend/data/upcoming_fights.json");
                if (!f.exists()) f = new java.io.File("data/upcoming_fights.json");
                if (!f.exists()) return out;
                try (InputStream fis = new java.io.FileInputStream(f)) { return parseManual(fis); }
            }
            return parseManual(is);
        } catch (Exception e) {
            log.info("No manual upcoming_fights.json loaded: {}", e.toString());
            return out;
        }
    }

    private List<UpcomingFight> parseManual(InputStream is) throws Exception {
        List<UpcomingFight> out = new ArrayList<>();
        JsonNode root = objectMapper.readTree(is);
        JsonNode events = root.isArray() ? root : root.path("events");
        if (!events.isArray()) return out;
        for (JsonNode ev : events) {
            String eventName = text(ev, "eventName"); if (eventName == null) eventName = text(ev, "name");
            LocalDate date = parseIsoDate(text(ev, "eventDate")); if (date == null) date = parseIsoDate(text(ev, "date"));
            String eventPublicId = text(ev, "eventPublicId");
            if (eventPublicId == null && eventName != null && date != null) eventPublicId = "evt_" + Math.abs((eventName + "|" + date).hashCode());
            String city = text(ev, "city"); String country = text(ev, "country"); String arena = text(ev, "arenaName");
            JsonNode fightsNode = ev.path("fights");
            if (!fightsNode.isArray()) continue;
            int order = 0;
            for (JsonNode n : fightsNode) {
                String a = text(n, "fighterAName"); String b = text(n, "fighterBName");
                if (a == null || b == null) continue;
                UpcomingFight f = new UpcomingFight();
                f.setEventPublicId(eventPublicId); f.setEventName(eventName); f.setEventDate(date);
                f.setCity(city); f.setCountry(country); f.setArenaName(arena);
                f.setFighterAName(a); f.setFighterBName(b);
                f.setFighterAPublicId(text(n, "fighterAPublicId")); f.setFighterBPublicId(text(n, "fighterBPublicId"));
                f.setFighterAPhotoUrl(text(n, "fighterAPhotoUrl")); f.setFighterBPhotoUrl(text(n, "fighterBPhotoUrl"));
                f.setDivision(text(n, "division"));
                f.setScheduledRounds(n.path("scheduledRounds").isNumber() ? n.path("scheduledRounds").asInt() : null);
                f.setBoutOrder(n.path("boutOrder").isNumber() ? n.path("boutOrder").asInt() : order++);
                f.setTitleFight(n.has("titleFight") ? n.path("titleFight").asBoolean(false) : null);
                f.setSourceName(text(ev, "sourceName") != null ? text(ev, "sourceName") : "tapology/manual");
                f.setSourceUrl(text(ev, "sourceUrl"));
                out.add(f);
            }
        }
        return out;
    }

    /** Same pairing (either corner order) on the same card, tolerating event/date variants. */
    private UpcomingFight findExisting(UpcomingFight f, List<UpcomingFight> existing) {
        String a = FightDedupeService.normalize(f.getFighterAName());
        String b = FightDedupeService.normalize(f.getFighterBName());
        for (UpcomingFight ex : existing) {
            String ea = FightDedupeService.normalize(ex.getFighterAName());
            String eb = FightDedupeService.normalize(ex.getFighterBName());
            boolean samePair = (a.equals(ea) && b.equals(eb)) || (a.equals(eb) && b.equals(ea));
            if (!samePair) continue;
            if (FightDedupeService.isSameBout(f.getFighterBName(), f.getEventDate(), f.getEventName(),
                    ex.getFighterBName(), ex.getEventDate(), ex.getEventName())
                    || FightDedupeService.isSameBout(f.getFighterBName(), f.getEventDate(), f.getEventName(),
                    ex.getFighterAName(), ex.getEventDate(), ex.getEventName())) {
                return ex;
            }
        }
        return null;
    }

    private String key(String event, LocalDate date, String a, String b) {
        String na = norm(a); String nb = norm(b);
        String first = na.compareTo(nb) <= 0 ? na : nb;
        String second = na.compareTo(nb) <= 0 ? nb : na;
        return norm(event) + "|" + date + "|" + first + "|" + second;
    }
    private String norm(String s) {
        if (s == null) return "";
        String n = java.text.Normalizer.normalize(s, java.text.Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        return n.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9 ]", " ").replaceAll("\\s+"," ").trim();
    }
    private String fetchJson(String url) {
        try {
            HttpURLConnection conn = (HttpURLConnection) URI.create(url).toURL().openConnection();
            conn.setRequestMethod("GET");
            conn.setConnectTimeout(8000);
            conn.setReadTimeout(12000);
            conn.setRequestProperty("Accept", "application/json");
            conn.setRequestProperty("User-Agent", "UFC-Analytics/1.0");
            int status = conn.getResponseCode();
            if (status >= 400) throw new IllegalStateException("HTTP " + status);
            try (InputStream in = conn.getInputStream()) { return new String(in.readAllBytes(), StandardCharsets.UTF_8); }
        } catch (Exception e) {
            log.warn("Upcoming fetch failed: {}", e.toString());
            return "{\"events\":[]}";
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
    private String espnHeadshotUrl(JsonNode competitor) {
        String href = text(competitor.path("athlete").path("headshot"), "href");
        if (href != null) return href;
        String id = text(competitor, "id");
        if (id == null || !id.chars().allMatch(Character::isDigit)) return null;
        return String.format(ESPN_HEADSHOT_CDN, id);
    }

    private boolean isMissingPhoto(String photoUrl) {
        return photoUrl == null || photoUrl.isBlank() || photoUrl.contains("placeholder");
    }

    /** Fill the athlete catalog photo from the ESPN headshot, respecting manual overrides. */
    private void backfillAthletePhoto(Athlete athlete, String espnPhotoUrl) {
        if (athlete == null || isMissingPhoto(espnPhotoUrl) || !espnPhotoUrl.contains("espncdn.com")) return;
        boolean missing = isMissingPhoto(athlete.getPhotoUrl())
                || athlete.getPhotoLicense() == null || athlete.getPhotoLicense().isBlank();
        if (!missing) return;
        if (auditService.isOverridden("Athlete", athlete.getPublicId(), "photoUrl")
                || auditService.isOverridden("Athlete", athlete.getPublicId(), "photoLicense")) return;
        String oldUrl = athlete.getPhotoUrl();
        athlete.setPhotoUrl(espnPhotoUrl);
        athlete.setPhotoLicense("ESPN CDN (uso pessoal)");
        athlete.setUpdatedAt(Instant.now());
        athleteRepository.save(athlete);
        auditService.recordChange("Athlete", athlete.getPublicId(), "photoUrl", oldUrl, espnPhotoUrl,
                "foto ESPN (sync de lutas futuras)", "ingestion", false);
    }
}


