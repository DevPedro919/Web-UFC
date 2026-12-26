package com.ufc.analytics.shared.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ufc.analytics.api.v1.dto.PhotoIngestRequest;
import com.ufc.analytics.shared.domain.Athlete;
import com.ufc.analytics.shared.domain.IngestionRun;
import com.ufc.analytics.shared.repository.AthleteRepository;
import com.ufc.analytics.shared.repository.IngestionRunRepository;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Batch photo ingestion enforcing API-25 (license required) and API-24 (respect manual overrides).
 */
@Service
public class PhotoIngestionService {
    private static final Logger log = LoggerFactory.getLogger(PhotoIngestionService.class);
    private static final String ESPN_SEARCH = "https://site.web.api.espn.com/apis/common/v3/search?query=%s&limit=10&type=player";
    private static final String ESPN_HEADSHOT_CDN = "https://a.espncdn.com/i/headshots/mma/players/full/%s.png";
    private static final String ESPN_LICENSE = "ESPN CDN (uso pessoal)";

    private final AthleteRepository athleteRepository;
    private final IngestionRunRepository runRepository;
    private final AuditService auditService;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public PhotoIngestionService(AthleteRepository athleteRepository,
                                 IngestionRunRepository runRepository,
                                 AuditService auditService) {
        this.athleteRepository = athleteRepository;
        this.runRepository = runRepository;
        this.auditService = auditService;
    }

    @Transactional
    public IngestionRun ingestPhotos(String source, List<PhotoIngestRequest.PhotoRow> rows) {
        IngestionRun run = new IngestionRun();
        run.setSource(source);
        run.setStatus("RUNNING");
        run.setTotalRead(rows == null ? 0 : rows.size());

        int updated = 0;
        int skipped = 0;
        int conflicts = 0;
        Instant now = Instant.now();

        if (rows != null) {
            for (PhotoIngestRequest.PhotoRow row : rows) {
                Optional<Athlete> opt = athleteRepository.findByPublicId(row.athletePublicId().trim());
                if (opt.isEmpty()) {
                    conflicts++;
                    continue;
                }
                Athlete a = opt.get();
                if (auditService.isOverridden("Athlete", a.getPublicId(), "photoUrl")
                        || auditService.isOverridden("Athlete", a.getPublicId(), "photoLicense")) {
                    skipped++;
                    continue;
                }
                String url = row.photoUrl().trim();
                String license = row.photoLicense().trim();
                if (url.equals(a.getPhotoUrl()) && license.equals(a.getPhotoLicense())) {
                    skipped++;
                    continue;
                }
                String oldUrl = a.getPhotoUrl();
                a.setPhotoUrl(url);
                a.setPhotoLicense(license);
                a.setUpdatedAt(now);
                athleteRepository.save(a);
                auditService.recordChange("Athlete", a.getPublicId(), "photoUrl", oldUrl, url,
                        "ingestão de mídia licenciada (" + source + ")", "ingestion", false);
                updated++;
            }
        }

        run.setCreatedCount(0);
        run.setUpdatedCount(updated);
        run.setSkippedCount(skipped);
        run.setConflictCount(conflicts);
        run.setStatus(conflicts > 0 ? "PARTIAL" : "SUCCESS");
        run.setMessage(String.format("Fotos processadas: %d atualizadas, %d ignoradas, %d atletas não encontrados.",
                updated, skipped, conflicts));
        run.setFinishedAt(Instant.now());
        return runRepository.save(run);
    }

    /**
     * System-wide backfill: every athlete still missing a usable photo
     * (no URL, placeholder, or no license so DtoMapper hides it) gets the
     * front-facing ESPN headshot, matched by exact accent-insensitive name.
     * Manual overrides are respected and every change is audited.
     */
    @Transactional
    public IngestionRun backfillMissingEspnPhotos(int limit) {
        int cap = Math.max(1, Math.min(limit, 3000));
        List<Athlete> everyone = new ArrayList<>(athleteRepository.findAll());
        everyone.sort((x, y) -> Integer.compare(photoPriority(y), photoPriority(x)));
        List<Athlete> targets = new ArrayList<>();
        for (Athlete a : everyone) {
            if (isMissingPhoto(a.getPhotoUrl()) || isBlank(a.getPhotoLicense())) {
                targets.add(a);
                if (targets.size() >= cap) break;
            }
        }

        IngestionRun run = new IngestionRun();
        run.setSource("espn-headshots-backfill");
        run.setStatus("RUNNING");
        run.setTotalRead(targets.size());

        // Fetch phase (parallel, no DB writes): exact ESPN match + image must exist.
        List<Future<String>> lookups = new ArrayList<>();
        ExecutorService pool = Executors.newFixedThreadPool(8);
        try {
            for (Athlete a : targets) {
                String name = a.getName();
                String currentUrl = a.getPhotoUrl();
                lookups.add(pool.submit(() -> {
                    if (!isMissingPhoto(currentUrl) && currentUrl.contains("espncdn.com")) return currentUrl;
                    return findEspnHeadshot(name);
                }));
            }
        } finally {
            pool.shutdown();
        }

        int updated = 0;
        int skipped = 0;
        int notFound = 0;
        Instant now = Instant.now();
        for (int i = 0; i < targets.size(); i++) {
            Athlete a = targets.get(i);
            String url;
            try {
                url = lookups.get(i).get();
            } catch (Exception e) {
                url = null;
            }
            if (url == null) {
                notFound++;
                continue;
            }
            if (auditService.isOverridden("Athlete", a.getPublicId(), "photoUrl")
                    || auditService.isOverridden("Athlete", a.getPublicId(), "photoLicense")) {
                skipped++;
                continue;
            }
            if (url.equals(a.getPhotoUrl()) && ESPN_LICENSE.equals(a.getPhotoLicense())) {
                skipped++;
                continue;
            }
            String oldUrl = a.getPhotoUrl();
            a.setPhotoUrl(url);
            a.setPhotoLicense(ESPN_LICENSE);
            a.setUpdatedAt(now);
            athleteRepository.save(a);
            auditService.recordChange("Athlete", a.getPublicId(), "photoUrl", oldUrl, url,
                    "foto ESPN/Wikipedia (backfill de fotos faltantes)", "ingestion", false);
            updated++;
        }

        run.setCreatedCount(0);
        run.setUpdatedCount(updated);
        run.setSkippedCount(skipped);
        run.setConflictCount(notFound);
        run.setStatus(notFound > 0 ? "PARTIAL" : "SUCCESS");
        run.setMessage(String.format(
                "Backfill ESPN: %d atletas sem foto verificados, %d fotos preenchidas, %d ignorados (override/já ok), %d sem match exato na ESPN.",
                targets.size(), updated, skipped, notFound));
        run.setFinishedAt(Instant.now());
        return runRepository.save(run);
    }

    private int photoPriority(Athlete a) {
        int score = 0;
        if (a.getStatus() != null && "ACTIVE".equals(a.getStatus().name())) score += 4;
        if (Boolean.TRUE.equals(a.getChampion())) score += 3;
        if (a.getRankingPosition() != null) score += 2;
        return score;
    }

    /** Name variants ESPN may use: full, without suffix, first+last. */
    private List<String> nameVariants(String name) {
        java.util.LinkedHashSet<String> variants = new java.util.LinkedHashSet<>();
        String clean = name.trim().replaceAll("(?i)\\b(jr\\.?|junior|sr\\.?|ii|iii|iv)\\b", "").replaceAll("\\s+", " ").trim();
        variants.add(name.trim());
        variants.add(clean);
        String[] parts = clean.split(" ");
        if (parts.length > 2) variants.add(parts[0] + " " + parts[parts.length - 1]);
        return new ArrayList<>(variants);
    }

    private String findEspnHeadshot(String name) {
        if (isBlank(name)) return null;
        for (String variant : nameVariants(name)) {
            String found = findEspnHeadshotExact(variant);
            if (found != null) return found;
        }
        return findWikipediaPhoto(name);
    }


    /**
     * Fallback for fighters ESPN has no headshot for (mostly historical):
     * Wikipedia page image, exact title match only, disambiguation rejected.
     */
    private String findWikipediaPhoto(String name) {
        try {
            String title = URLEncoder.encode(name.trim().replace(" ", "_"), StandardCharsets.UTF_8);
            String json = fetch("https://en.wikipedia.org/api/rest_v1/page/summary/" + title, "GET");
            if (json == null) json = fetch("https://pt.wikipedia.org/api/rest_v1/page/summary/" + title, "GET");
            if (json == null) return null;
            JsonNode root = objectMapper.readTree(json);
            if ("disambiguation".equals(text(root, "type"))) return null;
            String pageTitle = text(root, "title");
            if (pageTitle == null || !normalize(pageTitle).equals(normalize(name))) return null;
            String extract = text(root, "extract");
            if (extract == null) return null;
            String lower = extract.toLowerCase(Locale.ROOT);
            boolean fighter = lower.contains("mixed martial") || lower.contains("ufc")
                    || lower.contains("martial artist") || lower.contains("fighter")
                    || lower.contains("artes marciais") || lower.contains("lutador");
            if (!fighter) return null;
            String thumb = text(root.path("thumbnail"), "source");
            if (thumb != null && fetch(thumb, "HEAD") != null) return thumb;
        } catch (Exception e) {
            log.warn("Wikipedia photo lookup failed for {}: {}", name, e.toString());
        }
        return null;
    }

    private String findEspnHeadshotExact(String name) {
        try {
            String url = String.format(ESPN_SEARCH, URLEncoder.encode(name.trim(), StandardCharsets.UTF_8));
            String json = fetch(url, "GET");
            if (json == null) return null;
            JsonNode items = objectMapper.readTree(json).path("items");
            if (!items.isArray()) return null;
            String wanted = normalize(name);
            for (JsonNode item : items) {
                if (!"mma".equals(text(item, "sport"))) continue;
                if (!wanted.equals(normalize(text(item, "displayName")))) continue;
                String href = text(item.path("headshot"), "href");
                String id = text(item, "id");
                String photo = href != null ? href
                        : (id != null && id.chars().allMatch(Character::isDigit)
                                ? String.format(ESPN_HEADSHOT_CDN, id) : null);
                if (photo != null && fetch(photo, "HEAD") != null) return photo;
                return null;
            }
        } catch (Exception e) {
            log.warn("ESPN headshot lookup failed for {}: {}", name, e.toString());
        }
        return null;
    }

    /** Returns body for GET, empty string for a successful HEAD, null on any failure. */
    private String fetch(String url, String method) {
        try {
            HttpURLConnection conn = (HttpURLConnection) URI.create(url).toURL().openConnection();
            conn.setRequestMethod(method);
            conn.setConnectTimeout(6000);
            conn.setReadTimeout(8000);
            conn.setRequestProperty("Accept", "application/json");
            conn.setRequestProperty("User-Agent", url.contains("wikipedia.org") || url.contains("wikimedia.org")
                    ? "UFC-Analytics/1.0 (personal project; photo backfill)"
                    : "Mozilla/5.0 (Windows NT 10.0; Win64; x64) UFC-Analytics/1.0");
            int status = conn.getResponseCode();
            if (status >= 400) return null;
            if ("HEAD".equals(method)) return "";
            try (var in = conn.getInputStream()) {
                return new String(in.readAllBytes(), StandardCharsets.UTF_8);
            }
        } catch (Exception e) {
            return null;
        }
    }

    private boolean isMissingPhoto(String photoUrl) {
        return isBlank(photoUrl) || photoUrl.contains("placeholder") || photoUrl.startsWith("data:");
    }

    private boolean isBlank(String s) {
        return s == null || s.isBlank();
    }

    private String normalize(String s) {
        if (s == null) return "";
        String n = Normalizer.normalize(s, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        return n.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9 ]", " ").replaceAll("\\s+", " ").trim();
    }

    private String text(JsonNode node, String field) {
        if (node == null || node.isMissingNode()) return null;
        JsonNode val = node.path(field);
        if (val.isMissingNode() || val.isNull()) return null;
        String s = val.asText("").trim();
        return s.isEmpty() ? null : s;
    }
}
