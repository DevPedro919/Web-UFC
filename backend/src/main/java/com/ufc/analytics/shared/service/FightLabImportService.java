package com.ufc.analytics.shared.service;

import com.ufc.analytics.shared.domain.Athlete;
import com.ufc.analytics.shared.domain.AthleteCareerStat;
import com.ufc.analytics.shared.domain.DataProvenance;
import com.ufc.analytics.shared.domain.FightRecord;
import com.ufc.analytics.shared.domain.FightRoundStat;
import com.ufc.analytics.shared.domain.RealEvent;
import com.ufc.analytics.shared.domain.RankingEntry;
import com.ufc.analytics.shared.domain.enums.AthleteStatus;
import com.ufc.analytics.shared.domain.enums.FightMethod;
import com.ufc.analytics.shared.domain.enums.FightResult;
import com.ufc.analytics.shared.domain.enums.RankingType;
import com.ufc.analytics.shared.repository.AthleteCareerStatRepository;
import com.ufc.analytics.shared.repository.AthleteRepository;
import com.ufc.analytics.shared.repository.FightRecordRepository;
import com.ufc.analytics.shared.repository.FightRoundStatRepository;
import com.ufc.analytics.shared.repository.RankingEntryRepository;
import com.ufc.analytics.shared.repository.RealEventRepository;
import java.io.File;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.Statement;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Imports the rich historical dataset from the FightLab SQLite database into the
 * shared UFC Analytics store. Missing values stay null (API-22); nothing is invented.
 */
@Service
public class FightLabImportService {
    private static final Logger log = LoggerFactory.getLogger(FightLabImportService.class);
    private static final String SOURCE_NAME = "haddad-github/UFC-Stats";
    private static final String SOURCE_URL = "https://github.com/haddad-github/UFC-Stats";
    private static final BigDecimal LBS_TO_KG = new BigDecimal("0.45359237");

    private final AthleteRepository athleteRepository;
    private final FightRecordRepository fightRecordRepository;
    private final FightRoundStatRepository roundStatRepository;
    private final RealEventRepository realEventRepository;
    private final RankingEntryRepository rankingEntryRepository;
    private final AthleteCareerStatRepository careerStatRepository;

    public FightLabImportService(AthleteRepository athleteRepository,
                                 FightRecordRepository fightRecordRepository,
                                 FightRoundStatRepository roundStatRepository,
                                 RealEventRepository realEventRepository,
                                 RankingEntryRepository rankingEntryRepository,
                                 AthleteCareerStatRepository careerStatRepository) {
        this.athleteRepository = athleteRepository;
        this.fightRecordRepository = fightRecordRepository;
        this.roundStatRepository = roundStatRepository;
        this.realEventRepository = realEventRepository;
        this.rankingEntryRepository = rankingEntryRepository;
        this.careerStatRepository = careerStatRepository;
    }

    public boolean isAlreadyImported() {
        return fightRecordRepository.countBySourceName(SOURCE_NAME) > 100
                && rankingEntryRepository.count() > 0;
    }

    public static String resolveSqlitePath(String configured) {
        File direct = new File(configured);
        if (direct.exists()) return direct.getAbsolutePath();
        String stripped = configured.startsWith("./") ? configured.substring(2) : configured;
        File fromBackend = new File("backend", stripped);
        if (fromBackend.exists()) return fromBackend.getAbsolutePath();
        File fromParent = new File("..", configured);
        if (fromParent.exists()) return fromParent.getAbsolutePath();
        return direct.getAbsolutePath();
    }

    @Transactional
    public Map<String, Object> importFromSqlite(String configuredPath) {
        String path = resolveSqlitePath(configuredPath);
        File file = new File(path);
        if (!file.exists()) {
            throw new IllegalStateException("FightLab SQLite database not found: " + path);
        }
        Map<String, Object> out = new LinkedHashMap<>();
        Instant now = Instant.now();
        log.info("Starting FightLab import from {}", path);
        try {
            Class.forName("org.sqlite.JDBC");
        } catch (ClassNotFoundException e) {
            throw new IllegalStateException("sqlite-jdbc driver not on the classpath", e);
        }
        try (Connection db = DriverManager.getConnection("jdbc:sqlite:" + path)) {
            Map<Integer, String> divisions = loadDivisions(db);
            out.put("divisions", divisions.size());

            Map<String, Athlete> byPublicId = new HashMap<>();
            for (Athlete a : athleteRepository.findAll()) byPublicId.put(a.getPublicId(), a);
            Map<String, Athlete> byLabId = new HashMap<>();
            int created = loadFighters(db, now, divisions, byPublicId, byLabId);
            out.put("fightersCreated", created);
            out.put("fightersInStore", byPublicId.size());

            Map<Integer, RealEvent> events = loadEvents(db, now);
            out.put("events", events.size());

            long removedRounds = roundStatRepository.count();
            long removedFights = fightRecordRepository.count();
            roundStatRepository.deleteAllInBatch();
            fightRecordRepository.deleteAllInBatch();
            out.put("removedLegacyRoundStats", removedRounds);
            out.put("removedLegacyFightRecords", removedFights);

            Map<String, FightRecord> recordsByKey = new HashMap<>();
            int[] fightStats = loadFights(db, now, divisions, byLabId, events, recordsByKey);
            out.put("fightRecords", fightStats[0]);
            out.put("fightsSkippedWithoutWinner", fightStats[1]);
            out.put("fightsSkippedMissingAthlete", fightStats[2]);
            out.put("fightsSkippedDuplicates", fightStats[3]);

            out.put("roundStats", loadRoundStats(db, recordsByKey));
            int[] rankingStats = loadRankings(db, now, divisions, byPublicId);
            out.put("rankings", rankingStats[0]);
            out.put("currentChampions", rankingStats[1]);
            out.put("careerStats", loadCareerStats(db, now, byLabId));

            out.put("source", SOURCE_NAME);
            out.put("importedAt", now.toString());
        } catch (Exception e) {
            log.error("FightLab import failed: {}", e.toString(), e);
            throw new IllegalStateException("FightLab import failed", e);
        }
        log.info("FightLab import finished: {}", out);
        return out;
    }

    private Map<Integer, String> loadDivisions(Connection db) throws Exception {
        Map<Integer, String> divisions = new HashMap<>();
        try (Statement st = db.createStatement();
             ResultSet rs = st.executeQuery("select id, name from divisions")) {
            while (rs.next()) {
                divisions.put(rs.getInt("id"), rs.getString("name"));
            }
        }
        return divisions;
    }

    private int loadFighters(Connection db, Instant now, Map<Integer, String> divisions,
                             Map<String, Athlete> byPublicId,
                             Map<String, Athlete> byLabId) throws Exception {
        int created = 0;
        List<Athlete> buffer = new ArrayList<>();
        String sql = "select id, name, nickname, date_of_birth, height, weight, reach, stance, "
                + "country, city, team, style, profile_image, status, "
                + "wins, losses, draws, no_contests, external_id, division_id from fighters";
        try (Statement st = db.createStatement(); ResultSet rs = st.executeQuery(sql)) {
            while (rs.next()) {
                String labId = trim(rs.getString("id"));
                if (labId == null) continue;
                String externalId = trim(rs.getString("external_id"));
                String publicId = externalId != null ? "ath_" + externalId : "ath_" + labId;

                Athlete a = byPublicId.get(publicId);
                if (a == null) {
                    a = new Athlete();
                    a.setPublicId(publicId);
                    a.setStatus(AthleteStatus.INACTIVE);
                    a.setCreatedAt(now);
                    created++;
                }
                if (isBlank(a.getName())) a.setName(trim(rs.getString("name")));
                if (isBlank(a.getNickname())) a.setNickname(trim(rs.getString("nickname")));
                if (a.getBirthDate() == null) a.setBirthDate(parseDate(rs.getString("date_of_birth")));
                if (a.getHeightCm() == null) a.setHeightCm(scale1(number(rs, "height")));
                if (a.getWeightKg() == null) {
                    BigDecimal lbs = number(rs, "weight");
                    if (lbs != null) a.setWeightKg(lbs.multiply(LBS_TO_KG).setScale(1, RoundingMode.HALF_UP));
                }
                if (a.getReachCm() == null) a.setReachCm(scale1(number(rs, "reach")));
                if (isBlank(a.getStance())) a.setStance(trim(rs.getString("stance")));
                if (isBlank(a.getNationality())) a.setNationality(trim(rs.getString("country")));
                if (isBlank(a.getBirthplace())) a.setBirthplace(trim(rs.getString("city")));
                if (isBlank(a.getTeam())) a.setTeam(trim(rs.getString("team")));
                if (isBlank(a.getFightingStyle())) a.setFightingStyle(trim(rs.getString("style")));
                if (isBlank(a.getPhotoUrl())) a.setPhotoUrl(trim(rs.getString("profile_image")));
                Integer divisionId = integer(rs, "division_id");
                if (isBlank(a.getDivision()) && divisionId != null) {
                    a.setDivision(divisions.get(divisionId));
                }
                AthleteStatus status = statusOf(rs.getString("status"));
                if (status != null) a.setStatus(status);
                if (a.getWins() == null) a.setWins(integer(rs, "wins"));
                if (a.getLosses() == null) a.setLosses(integer(rs, "losses"));
                if (a.getDraws() == null) a.setDraws(integer(rs, "draws"));
                if (a.getNoContests() == null) a.setNoContests(integer(rs, "no_contests"));
                if (a.getProvenance() == null) {
                    a.setProvenance(new DataProvenance(SOURCE_NAME, SOURCE_URL, now, now));
                } else if (isBlank(a.getProvenance().getSourceName())) {
                    a.getProvenance().setSourceName(SOURCE_NAME);
                } else if (a.getProvenance().getValidatedAt() == null) {
                    a.getProvenance().setValidatedAt(now);
                }
                a.setUpdatedAt(now);

                byPublicId.put(publicId, a);
                byLabId.put(labId, a);
                buffer.add(a);
                if (buffer.size() >= 500) {
                    athleteRepository.saveAll(buffer);
                    athleteRepository.flush();
                    buffer.clear();
                }
            }
        }
        if (!buffer.isEmpty()) {
            athleteRepository.saveAll(buffer);
            athleteRepository.flush();
        }
        return created;
    }

    private Map<Integer, RealEvent> loadEvents(Connection db, Instant now) throws Exception {
        Map<String, RealEvent> existing = new HashMap<>();
        for (RealEvent e : realEventRepository.findAll()) existing.put(e.getPublicId(), e);
        Map<Integer, RealEvent> byLabId = new HashMap<>();
        List<RealEvent> buffer = new ArrayList<>();
        String sql = "select id, name, date, location from events";
        try (Statement st = db.createStatement(); ResultSet rs = st.executeQuery(sql)) {
            while (rs.next()) {
                int labId = rs.getInt("id");
                String publicId = "evt_" + labId;
                RealEvent e = existing.get(publicId);
                if (e == null) {
                    e = new RealEvent();
                    e.setPublicId(publicId);
                }
                e.setName(trimLimit(rs.getString("name"), 160));
                e.setEventDate(parseDate(rs.getString("date")));
                String location = trim(rs.getString("location"));
                if (isBlank(e.getCity()) || isBlank(e.getCountry())) {
                    CityCountry parsed = parseLocation(location);
                    if (isBlank(e.getCity())) e.setCity(parsed.city());
                    if (isBlank(e.getCountry())) e.setCountry(parsed.country());
                }
                if (isBlank(e.getSourceName())) e.setSourceName(SOURCE_NAME);
                if (isBlank(e.getSourceUrl())) e.setSourceUrl(SOURCE_URL);
                if (e.getCollectedAt() == null) e.setCollectedAt(now);
                e.setValidatedAt(now);
                byLabId.put(labId, e);
                buffer.add(e);
            }
        }
        if (!buffer.isEmpty()) {
            realEventRepository.saveAll(buffer);
            realEventRepository.flush();
        }
        return byLabId;
    }

    private int[] loadFights(Connection db, Instant now, Map<Integer, String> divisions,
                             Map<String, Athlete> byLabId, Map<Integer, RealEvent> events,
                             Map<String, FightRecord> recordsByKey) throws Exception {
        int inserted = 0;
        int skippedNoWinner = 0;
        int skippedMissing = 0;
        int skippedDuplicates = 0;
        Map<String, FightRecord> seenBouts = new HashMap<>();
        List<FightRecord> buffer = new ArrayList<>();
        String sql = "select id, event_id, fighter_a_id, fighter_b_id, winner_id, division_id, method, "
                + "round, time, is_title_fight, is_interim_title from fights";
        try (Statement st = db.createStatement(); ResultSet rs = st.executeQuery(sql)) {
            while (rs.next()) {
                int labFightId = rs.getInt("id");
                String aId = trim(rs.getString("fighter_a_id"));
                String bId = trim(rs.getString("fighter_b_id"));
                String winnerId = trim(rs.getString("winner_id"));
                if (winnerId == null) { skippedNoWinner++; continue; }
                Athlete a = aId == null ? null : byLabId.get(aId);
                Athlete b = bId == null ? null : byLabId.get(bId);
                if (a == null || b == null) { skippedMissing++; continue; }

                RealEvent event = events.get(integer(rs, "event_id"));
                String eventName = event != null ? trimLimit(event.getName(), 160) : null;
                LocalDate eventDate = event != null ? event.getEventDate() : null;
                Integer divisionId = integer(rs, "division_id");
                String division = divisionId != null ? divisions.get(divisionId) : null;
                FightMethod method = FightMethodLabel.fromUfcStats(rs.getString("method"));
                Integer round = integer(rs, "round");
                String time = trimLimit(rs.getString("time"), 20);
                boolean title = integer(rs, "is_title_fight") != null && integer(rs, "is_title_fight") == 1;
                boolean interim = integer(rs, "is_interim_title") != null && integer(rs, "is_interim_title") == 1;

                FightResult resultA;
                FightResult resultB;
                if (winnerId.equals(aId)) {
                    resultA = FightResult.WIN;
                    resultB = FightResult.LOSS;
                } else if (winnerId.equals(bId)) {
                    resultA = FightResult.LOSS;
                    resultB = FightResult.WIN;
                } else {
                    skippedMissing++;
                    continue;
                }

                FightRecord fa = buildFight(labFightId, "a", a, b.getName(), eventName, eventDate, division,
                        resultA, method, round, time, title, interim, now);
                FightRecord fb = buildFight(labFightId, "b", b, a.getName(), eventName, eventDate, division,
                        resultB, method, round, time, title, interim, now);
                // Same bout imported twice in the source DB: keep one row per athlete,
                // but still map this lab fight to the keeper so round stats attach to it.
                String keyA = a.getPublicId() + "|" + FightDedupeService.normalize(b.getName())
                        + "|" + eventDate + "|" + FightDedupeService.eventCore(eventName);
                String keyB = b.getPublicId() + "|" + FightDedupeService.normalize(a.getName())
                        + "|" + eventDate + "|" + FightDedupeService.eventCore(eventName);
                FightRecord keepA = seenBouts.putIfAbsent(keyA, fa);
                FightRecord keepB = seenBouts.putIfAbsent(keyB, fb);
                recordsByKey.put(labFightId + "|" + aId, keepA != null ? keepA : fa);
                recordsByKey.put(labFightId + "|" + bId, keepB != null ? keepB : fb);
                if (keepA == null) { buffer.add(fa); inserted++; } else { skippedDuplicates++; }
                if (keepB == null) { buffer.add(fb); inserted++; } else { skippedDuplicates++; }
                if (buffer.size() >= 1000) {
                    fightRecordRepository.saveAll(buffer);
                    fightRecordRepository.flush();
                    buffer.clear();
                }
            }
        }
        if (!buffer.isEmpty()) {
            fightRecordRepository.saveAll(buffer);
            fightRecordRepository.flush();
        }
        return new int[]{inserted, skippedNoWinner, skippedMissing, skippedDuplicates};
    }

    private FightRecord buildFight(int labFightId, String side, Athlete athlete, String opponent,
                                   String eventName, LocalDate eventDate, String division,
                                   FightResult result, FightMethod method, Integer round, String time,
                                   boolean title, boolean interim, Instant now) {
        FightRecord f = new FightRecord();
        f.setPublicId("fgt_" + labFightId + "_" + side);
        f.setAthlete(athlete);
        f.setOpponentName(trimLimit(opponent, 160));
        f.setEventName(eventName);
        f.setEventDate(eventDate);
        f.setDivision(trimLimit(division, 80));
        f.setResult(result);
        f.setMethod(method);
        f.setRoundEnded(round);
        f.setTimeEnded(time);
        f.setIsUfcFight(true);
        f.setTitleFight(title);
        f.setInterimTitle(interim);
        f.setSourceName(SOURCE_NAME);
        f.setSourceUrl(SOURCE_URL);
        f.setCollectedAt(now);
        f.setValidatedAt(now);
        f.setCreatedAt(now);
        return f;
    }

    private int loadRoundStats(Connection db, Map<String, FightRecord> recordsByKey) throws Exception {
        int inserted = 0;
        List<FightRoundStat> buffer = new ArrayList<>();
        String sql = "select fight_id, fighter_id, round_number, significant_strikes_landed, "
                + "significant_strikes_attempted, total_strikes_landed, total_strikes_attempted, "
                + "takedowns_landed, takedowns_attempted, submission_attempts, control_time from round_stats";
        try (Statement st = db.createStatement(); ResultSet rs = st.executeQuery(sql)) {
            while (rs.next()) {
                Integer fightId = integer(rs, "fight_id");
                String fighterId = trim(rs.getString("fighter_id"));
                if (fightId == null || fighterId == null) continue;
                FightRecord record = recordsByKey.get(fightId + "|" + fighterId);
                if (record == null) continue;

                FightRoundStat s = new FightRoundStat();
                s.setFightRecord(record);
                Integer round = integer(rs, "round_number");
                s.setRoundNumber(round == null ? 0 : round);
                Integer sigLanded = integer(rs, "significant_strikes_landed");
                Integer sigAttempted = integer(rs, "significant_strikes_attempted");
                s.setSignificantStrikesLanded(sigLanded);
                s.setSignificantStrikesAttempted(sigAttempted);
                s.setSignificantStrikeAccuracy(ratio(sigLanded, sigAttempted));
                s.setTotalStrikesLanded(integer(rs, "total_strikes_landed"));
                s.setTotalStrikesAttempted(integer(rs, "total_strikes_attempted"));
                s.setTakedownsLanded(integer(rs, "takedowns_landed"));
                s.setTakedownsAttempted(integer(rs, "takedowns_attempted"));
                s.setSubmissionAttempts(integer(rs, "submission_attempts"));
                s.setControlSeconds(integer(rs, "control_time"));
                buffer.add(s);
                inserted++;
                if (buffer.size() >= 2000) {
                    roundStatRepository.saveAll(buffer);
                    roundStatRepository.flush();
                    buffer.clear();
                }
            }
        }
        if (!buffer.isEmpty()) {
            roundStatRepository.saveAll(buffer);
            roundStatRepository.flush();
        }
        return inserted;
    }

    private int[] loadRankings(Connection db, Instant now, Map<Integer, String> divisions,
                               Map<String, Athlete> byPublicId) throws Exception {
        LocalDate latest = null;
        try (Statement st = db.createStatement();
             ResultSet rs = st.executeQuery("select max(ranking_date) from rankings")) {
            if (rs.next()) latest = parseDate(rs.getString(1));
        }
        Map<String, Integer> latestPosition = new HashMap<>();
        Map<String, Boolean> latestChampion = new HashMap<>();
        Map<String, String> latestDivision = new HashMap<>();
        Set<String> formerChampions = new HashSet<>();
        int inserted = 0;
        int champions = 0;
        List<RankingEntry> buffer = new ArrayList<>();

        String sql = "select r.division_id, r.ranking, r.ranking_date, r.is_champion, f.external_id, f.id as fighter_id "
                + "from rankings r join fighters f on f.id = r.fighter_id";
        try (Statement st = db.createStatement(); ResultSet rs = st.executeQuery(sql)) {
            while (rs.next()) {
                String externalId = trim(rs.getString("external_id"));
                String labFighterId = trim(rs.getString("fighter_id"));
                String publicId = externalId != null ? "ath_" + externalId : "ath_" + labFighterId;
                Athlete athlete = byPublicId.get(publicId);
                if (athlete == null) continue;
                Integer divisionId = integer(rs, "division_id");
                String division = divisionId != null ? divisions.get(divisionId) : null;
                Integer position = integer(rs, "ranking");
                LocalDate date = parseDate(rs.getString("ranking_date"));
                boolean champion = integer(rs, "is_champion") != null && integer(rs, "is_champion") == 1;

                RankingEntry entry = new RankingEntry();
                entry.setAthlete(athlete);
                entry.setType(RankingType.DIVISION);
                entry.setDivision(division);
                entry.setPosition(position);
                entry.setChampion(champion);
                entry.setFormerChampion(false);
                entry.setEffectiveDate(date);
                entry.setSourceName(SOURCE_NAME);
                entry.setSourceUrl(SOURCE_URL);
                entry.setCollectedAt(now);
                entry.setValidatedAt(now);
                buffer.add(entry);
                inserted++;

                if (latest != null && latest.equals(date)) {
                    latestPosition.put(publicId, position);
                    latestChampion.put(publicId, champion);
                    if (division != null) latestDivision.put(publicId, division);
                    if (champion) champions++;
                } else if (champion) {
                    formerChampions.add(publicId);
                }
                if (buffer.size() >= 500) {
                    rankingEntryRepository.saveAll(buffer);
                    rankingEntryRepository.flush();
                    buffer.clear();
                }
            }
        }
        if (!buffer.isEmpty()) {
            rankingEntryRepository.saveAll(buffer);
            rankingEntryRepository.flush();
        }

        List<Athlete> touched = new ArrayList<>();
        for (Map.Entry<String, Athlete> e : byPublicId.entrySet()) {
            String publicId = e.getKey();
            Athlete a = e.getValue();
            Boolean champion = latestChampion.get(publicId);
            if (champion != null) {
                a.setChampion(champion);
                if (!champion && formerChampions.contains(publicId)) {
                    a.setFormerChampion(true);
                }
            }
            Integer position = latestPosition.get(publicId);
            if (position != null) a.setRankingPosition(position > 0 ? position : null);
            String division = latestDivision.get(publicId);
            if (division != null && isBlank(a.getDivision())) a.setDivision(division);
            touched.add(a);
        }
        athleteRepository.saveAll(touched);
        athleteRepository.flush();
        return new int[]{inserted, champions};
    }

    private int loadCareerStats(Connection db, Instant now, Map<String, Athlete> byLabId) throws Exception {
        Map<String, AthleteCareerStat> existing = new HashMap<>();
        for (AthleteCareerStat s : careerStatRepository.findAll()) existing.put(s.getAthlete().getPublicId(), s);
        int inserted = 0;
        List<AthleteCareerStat> buffer = new ArrayList<>();
        String sql = "select fighter_id, sig_strikes_per_min, striking_accuracy, strikes_absorbed_per_min, "
                + "striking_defense, takedowns_per_15, takedown_accuracy, takedown_defense, submissions_per_15, "
                + "knockdowns_per_15, control_per_fight, avg_fight_time_min from fighter_stats";
        try (Statement st = db.createStatement(); ResultSet rs = st.executeQuery(sql)) {
            while (rs.next()) {
                String labId = trim(rs.getString("fighter_id"));
                Athlete athlete = labId == null ? null : byLabId.get(labId);
                if (athlete == null) continue;
                String publicId = athlete.getPublicId();
                AthleteCareerStat s = existing.get(publicId);
                if (s == null) {
                    s = new AthleteCareerStat();
                    s.setAthlete(athlete);
                }
                s.setSigStrikesPerMin(number(rs, "sig_strikes_per_min"));
                s.setStrikingAccuracy(number(rs, "striking_accuracy"));
                s.setStrikesAbsorbedPerMin(number(rs, "strikes_absorbed_per_min"));
                s.setStrikingDefense(number(rs, "striking_defense"));
                s.setTakedownsPer15(number(rs, "takedowns_per_15"));
                s.setTakedownAccuracy(number(rs, "takedown_accuracy"));
                s.setTakedownDefense(number(rs, "takedown_defense"));
                s.setSubmissionsPer15(number(rs, "submissions_per_15"));
                s.setKnockdownsPer15(number(rs, "knockdowns_per_15"));
                s.setControlPerFight(number(rs, "control_per_fight"));
                s.setAvgFightTimeMin(number(rs, "avg_fight_time_min"));
                s.setSourceName(SOURCE_NAME);
                s.setCollectedAt(now);
                s.setUpdatedAt(now);
                buffer.add(s);
                inserted++;
                if (buffer.size() >= 500) {
                    careerStatRepository.saveAll(buffer);
                    careerStatRepository.flush();
                    buffer.clear();
                }
            }
        }
        if (!buffer.isEmpty()) {
            careerStatRepository.saveAll(buffer);
            careerStatRepository.flush();
        }
        return inserted;
    }

    private static AthleteStatus statusOf(String raw) {
        if (raw == null) return null;
        String s = raw.trim().toLowerCase(Locale.ROOT);
        return switch (s) {
            case "active" -> AthleteStatus.ACTIVE;
            case "retired" -> AthleteStatus.RETIRED;
            case "inactive" -> AthleteStatus.INACTIVE;
            default -> null;
        };
    }

    private static CityCountry parseLocation(String location) {
        if (isBlank(location)) return new CityCountry(null, null);
        String[] parts = location.split(",");
        String city = parts.length > 0 ? trim(parts[0]) : null;
        String country = parts.length > 1 ? trim(parts[parts.length - 1]) : null;
        return new CityCountry(city, country);
    }

    private record CityCountry(String city, String country) {}

    private static LocalDate parseDate(String raw) {
        String s = trim(raw);
        if (s == null || s.length() < 10 || s.startsWith("0000")) return null;
        try {
            return LocalDate.parse(s.substring(0, 10));
        } catch (Exception ignored) {
            return null;
        }
    }

    private static BigDecimal number(ResultSet rs, String column) throws Exception {
        Object value = rs.getObject(column);
        if (value == null) return null;
        if (value instanceof BigDecimal bd) return bd;
        if (value instanceof Number n) return new BigDecimal(n.toString());
        String s = value.toString();
        if (s.isBlank()) return null;
        try { return new BigDecimal(s); } catch (Exception ignored) { return null; }
    }

    private static BigDecimal scale1(BigDecimal value) {
        return value == null ? null : value.setScale(1, RoundingMode.HALF_UP);
    }

    private static Integer integer(ResultSet rs, String column) throws Exception {
        Object value = rs.getObject(column);
        if (value == null) return null;
        if (value instanceof Number n) return n.intValue();
        String s = value.toString();
        if (s.isBlank()) return null;
        try { return (int) Math.round(Double.parseDouble(s)); } catch (Exception ignored) { return null; }
    }

    private static BigDecimal ratio(Integer numerator, Integer denominator) {
        if (numerator == null || denominator == null || denominator == 0) return null;
        return BigDecimal.valueOf(numerator * 100.0 / denominator).setScale(2, RoundingMode.HALF_UP);
    }

    private static String trim(String value) {
        if (value == null) return null;
        String s = value.trim();
        return s.isEmpty() ? null : s;
    }

    private static String trimLimit(String value, int max) {
        String s = trim(value);
        if (s == null) return null;
        return s.length() <= max ? s : s.substring(0, max);
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
