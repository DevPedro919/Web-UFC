package com.ufc.analytics.shared.service;

import com.ufc.analytics.shared.domain.Athlete;
import com.ufc.analytics.shared.domain.DataProvenance;
import com.ufc.analytics.shared.domain.FightRecord;
import com.ufc.analytics.shared.domain.enums.AthleteStatus;
import com.ufc.analytics.shared.domain.enums.FightMethod;
import com.ufc.analytics.shared.domain.enums.FightResult;
import com.ufc.analytics.shared.repository.AthleteRepository;
import com.ufc.analytics.shared.repository.FightRecordRepository;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UfcStatsImportService {
    private static final Logger log = LoggerFactory.getLogger(UfcStatsImportService.class);
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("MMMM d, yyyy", Locale.ENGLISH);
    private final AthleteRepository athleteRepository;
    private final FightRecordRepository fightRecordRepository;
    private final FightDedupeService fightDedupeService;

    public UfcStatsImportService(AthleteRepository athleteRepository, FightRecordRepository fightRecordRepository,
                                 FightDedupeService fightDedupeService) {
        this.athleteRepository = athleteRepository;
        this.fightRecordRepository = fightRecordRepository;
        this.fightDedupeService = fightDedupeService;
    }

    @Transactional
    public Map<String, Object> importBundled() {
        Map<String, LocalDate> eventDates = loadEventDates();
        Map<String, Athlete> byUrl = loadAthletes();
        int fights = loadFights(byUrl, eventDates);
        Map<String, Object> out = new HashMap<>();
        out.put("athletes", byUrl.size());
        out.put("fightRecords", fights);
        out.put("source", "ufcstats.com (Greco1899/scrape_ufc_stats)");
        out.put("importedAt", Instant.now().toString());
        return out;
    }

    private Map<String, LocalDate> loadEventDates() {
        Map<String, LocalDate> map = new HashMap<>();
        try (BufferedReader br = new BufferedReader(new InputStreamReader(new ClassPathResource("data/ufc_event_details.csv").getInputStream(), StandardCharsets.UTF_8))) {
            br.readLine();
            String line;
            while ((line = br.readLine()) != null) {
                List<String> c = parseCsv(line);
                if (c.size() < 3) continue;
                String event = c.get(0).trim();
                String dateRaw = c.get(2).trim();
                try { map.put(event, LocalDate.parse(dateRaw, DATE)); } catch (Exception ignored) {}
            }
        } catch (Exception e) { log.warn("Event date import failed: {}", e.toString()); }
        log.info("Event dates loaded: {}", map.size());
        return map;
    }

    private Map<String, Athlete> loadAthletes() {
        Map<String, Athlete> byUrl = new HashMap<>();
        try (BufferedReader br = new BufferedReader(new InputStreamReader(new ClassPathResource("data/ufc_fighter_details.csv").getInputStream(), StandardCharsets.UTF_8))) {
            br.readLine();
            String line;
            Instant now = Instant.now();
            int count = 0;
            while ((line = br.readLine()) != null) {
                List<String> c = parseCsv(line);
                if (c.size() < 4) continue;
                String first = c.get(0).trim();
                String last = c.get(1).trim();
                String nick = blank(c.get(2));
                String url = c.get(3).trim();
                if (url.isBlank()) continue;
                String name = (first + " " + last).trim();
                if (name.isBlank()) name = nick != null ? nick : "Desconhecido";
                String publicId = "ath_" + url.substring(url.lastIndexOf('/') + 1).trim();
                Athlete a = athleteRepository.findByPublicId(publicId).orElseGet(Athlete::new);
                a.setPublicId(publicId);
                a.setName(name);
                if (nick != null) a.setNickname(nick);
                if (a.getStatus() == null) a.setStatus(AthleteStatus.INACTIVE);
                if (a.getProvenance() == null) a.setProvenance(new DataProvenance("ufcstats.com", url, now, now));
                else { a.getProvenance().setSourceName("ufcstats.com"); a.getProvenance().setSourceUrl(url); a.getProvenance().setCollectedAt(now); if (a.getProvenance().getValidatedAt()==null) a.getProvenance().setValidatedAt(now); }
                a.setUpdatedAt(now);
                athleteRepository.save(a);
                byUrl.put(url, a);
                count++;
                if (count % 500 == 0) { athleteRepository.flush(); log.info("Imported athletes: {}", count); }
            }
            log.info("Athletes imported: {}", byUrl.size());
        } catch (Exception e) {
            log.warn("Athlete import failed: {}", e.toString());
        }
        return byUrl;
    }

    private int loadFights(Map<String, Athlete> byUrl, Map<String, LocalDate> eventDates) {
        Map<String, Athlete> byName = new HashMap<>();
        for (Athlete a : byUrl.values()) byName.put(norm(a.getName()), a);

        if (fightRecordRepository.count() > 10000) {
            log.info("Fight records already present ({}), skipping reimport", fightRecordRepository.count());
            return (int) fightRecordRepository.count();
        }

        int inserted = 0;
        try (BufferedReader br = new BufferedReader(new InputStreamReader(new ClassPathResource("data/ufc_fight_results.csv").getInputStream(), StandardCharsets.UTF_8))) {
            br.readLine();
            String line;
            Instant now = Instant.now();
            while ((line = br.readLine()) != null) {
                List<String> c = parseCsv(line);
                if (c.size() < 11) continue;
                String event = c.get(0).trim();
                String bout = c.get(1).trim();
                String outcome = c.get(2).trim();
                String weightClass = c.get(3).trim().replace(" Bout", "").replace(" Title", "").trim();
                String methodRaw = c.get(4).trim();
                Integer round = parseInt(c.get(5));
                String time = blank(c.get(6));
                String url = c.get(10).trim();

                String[] names = splitBout(bout);
                if (names == null) continue;
                FightResult resA = mapResult(outcome, true);
                FightResult resB = mapResult(outcome, false);
                FightMethod method = FightMethodLabel.fromUfcStats(methodRaw);
                LocalDate date = eventDates.get(event);

                Athlete a = byName.get(norm(names[0]));
                Athlete b = byName.get(norm(names[1]));
                if (a != null) { inserted += saveFight(a, names[1], event, date, weightClass, resA, method, round, time, url, now); markActiveIfRecent(a, event); }
                if (b != null) { inserted += saveFight(b, names[0], event, date, weightClass, resB, method, round, time, url, now); markActiveIfRecent(b, event); }

                if (inserted % 2000 == 0 && inserted > 0) { fightRecordRepository.flush(); log.info("Fight records imported: {}", inserted); }
            }
        } catch (Exception e) {
            log.warn("Fight import failed after {}: {}", inserted, e.toString());
        }
        athleteRepository.flush();
        log.info("Fight records imported: {}", inserted);
        return inserted;
    }

    private int saveFight(Athlete a, String opponent, String event, LocalDate date, String division, FightResult result,
                          FightMethod method, Integer round, String time, String sourceUrl, Instant now) {
        if (fightDedupeService.existsDuplicate(a.getId(), opponent, date, event)) return 0;
        String publicId = "fgt_" + Math.abs((a.getPublicId() + "|" + sourceUrl).hashCode()) + "_" + Math.abs((opponent + event).hashCode());
        FightRecord f = new FightRecord();
        f.setPublicId(publicId);
        f.setAthlete(a);
        f.setOpponentName(opponent);
        f.setEventName(event);
        f.setEventDate(date);
        f.setDivision(blank(division));
        f.setResult(result == null ? FightResult.NO_CONTEST : result);
        f.setMethod(method);
        f.setRoundEnded(round);
        f.setTimeEnded(time);
        f.setIsUfcFight(true);
        f.setSourceName("ufcstats.com");
        f.setSourceUrl(sourceUrl);
        f.setCollectedAt(now);
        f.setValidatedAt(now);
        try { fightRecordRepository.save(f); return 1; } catch (Exception e) { return 0; }
    }

    private void markActiveIfRecent(Athlete a, String event) {
        if (event != null && (event.contains("2025") || event.contains("2026"))) {
            if (a.getStatus() != AthleteStatus.ACTIVE) a.setStatus(AthleteStatus.ACTIVE);
        }
    }

    private FightResult mapResult(String outcome, boolean first) {
        if (outcome == null) return null;
        String o = outcome.trim();
        if (o.equals("W/L")) return first ? FightResult.WIN : FightResult.LOSS;
        if (o.equals("L/W")) return first ? FightResult.LOSS : FightResult.WIN;
        if (o.equals("D/D")) return FightResult.DRAW;
        if (o.equals("NC/NC")) return FightResult.NO_CONTEST;
        return null;
    }

    private String[] splitBout(String bout) {
        if (bout == null) return null;
        String[] parts = bout.split("\\s+vs\\.\\s+");
        if (parts.length < 2) return null;
        return new String[]{parts[0].trim(), parts[1].trim()};
    }

    private Integer parseInt(String s) { try { return (s==null||s.isBlank())?null:Integer.parseInt(s.trim()); } catch(Exception e){ return null; } }
    private String blank(String s) { return (s == null || s.isBlank() || s.equals("--")) ? null : s.trim(); }
    private String norm(String s) { return s == null ? "" : s.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9 ]","").replaceAll("\\s+"," ").trim(); }

    private List<String> parseCsv(String line) {
        List<String> out = new ArrayList<>();
        if (line == null) return out;
        StringBuilder cur = new StringBuilder();
        boolean q = false;
        for (int i=0;i<line.length();i++) {
            char ch = line.charAt(i);
            if (ch=='"') { q = !q; }
            else if (ch==',' && !q) { out.add(cur.toString()); cur.setLength(0); }
            else cur.append(ch);
        }
        out.add(cur.toString());
        return out;
    }
}
