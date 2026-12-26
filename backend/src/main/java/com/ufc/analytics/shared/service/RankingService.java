package com.ufc.analytics.shared.service;

import com.ufc.analytics.api.v1.dto.ApiResponse;
import com.ufc.analytics.api.v1.dto.DtoMapper;
import com.ufc.analytics.shared.domain.Athlete;
import com.ufc.analytics.shared.domain.AthleteValence;
import com.ufc.analytics.shared.domain.RankingEntry;
import com.ufc.analytics.shared.domain.enums.RankingType;
import com.ufc.analytics.shared.repository.AthleteRepository;
import com.ufc.analytics.shared.repository.AthleteValenceRepository;
import com.ufc.analytics.shared.repository.FightRecordRepository;
import com.ufc.analytics.shared.repository.RankingEntryRepository;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.text.Normalizer;
import java.time.Duration;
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
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class RankingService {
    public static final String SOURCE_META = "UFC Analytics Meta Engine";
    private static final Set<String> ALLOWED_SORTS = Set.of("position", "effectiveDate", "division");

    private final RankingEntryRepository rankingRepository;
    private final AthleteRepository athleteRepository;
    private final AthleteValenceRepository valenceRepository;
    private final FightRecordRepository fightRecordRepository;

    public RankingService(RankingEntryRepository rankingRepository,
                          AthleteRepository athleteRepository,
                          AthleteValenceRepository valenceRepository,
                          FightRecordRepository fightRecordRepository) {
        this.rankingRepository = rankingRepository;
        this.athleteRepository = athleteRepository;
        this.valenceRepository = valenceRepository;
        this.fightRecordRepository = fightRecordRepository;
    }

    public Page<RankingRowDto> search(RankingType type, String source, String division, LocalDate asOfDate,
                                      boolean latestOnly, int page, int size, String sort, String dir) {
        String sourceFilter = normalizeSourceFilter(source);
        LocalDate effectiveDate = latestOnly
                ? rankingRepository.findLatestEffectiveDateFiltered(type, sourceFilter, asOfDate)
                : asOfDate;
        String safeSort = (sort != null && ALLOWED_SORTS.contains(sort)) ? sort : "position";
        Sort.Direction direction = "desc".equalsIgnoreCase(dir) ? Sort.Direction.DESC : Sort.Direction.ASC;
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), 500);
        Pageable pageable = PageRequest.of(safePage, safeSize, Sort.by(direction, safeSort));
        return rankingRepository.searchFiltered(type, sourceFilter, blankToNull(division), effectiveDate, pageable)
                .map(this::toDto);
    }

    private String normalizeSourceFilter(String source) {
        if (source == null || source.isBlank()) return null;
        String s = source.trim().toUpperCase(Locale.ROOT);
        if ("META".equals(s) || "MEDIA".equals(s)) return s;
        return null;
    }

    @Transactional
    @CacheEvict(value = {"divisions"}, allEntries = true)
    public Map<String, Object> syncOfficialRankings() {
        final String url = "https://www.ufc.com.br/rankings";
        final String sourceName = "UFC.com.br Official Rankings";
        String html;
        try {
            HttpClient client = HttpClient.newBuilder()
                    .connectTimeout(Duration.ofSeconds(12))
                    .followRedirects(HttpClient.Redirect.NORMAL)
                    .build();
            HttpRequest req = HttpRequest.newBuilder(URI.create(url))
                    .timeout(Duration.ofSeconds(15))
                    .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36")
                    .GET()
                    .build();
            HttpResponse<String> resp = client.send(req, HttpResponse.BodyHandlers.ofString());
            if (resp.statusCode() >= 400 || resp.body() == null) {
                throw new IllegalStateException("HTTP " + resp.statusCode());
            }
            html = resp.body();
        } catch (Exception e) {
            throw new IllegalStateException("Falha ao buscar rankings em " + url + ": " + e.getMessage(), e);
        }

        Map<String, Athlete> athletesByName = new HashMap<>();
        Map<Long, Athlete> touchedAthletes = new LinkedHashMap<>();
        for (Athlete a : athleteRepository.findAll()) {
            if (Boolean.TRUE.equals(a.getChampion()) || a.getRankingPosition() != null) {
                if (Boolean.TRUE.equals(a.getChampion())) a.setFormerChampion(true);
                a.setChampion(false);
                a.setRankingPosition(null);
                touchedAthletes.put(a.getId(), a);
            }
            if (a.getName() != null) {
                athletesByName.putIfAbsent(normalizeName(a.getName()), a);
            }
        }

        LocalDate today = LocalDate.now();
        Instant now = Instant.now();
        rankingRepository.deleteMediaByEffectiveDate(today);
        rankingRepository.deleteMetaByEffectiveDate(today);

        Set<String> seenMediaDivisions = new HashSet<>();
        Set<String> seenMetaDivisions = new HashSet<>();
        List<RankingEntry> toSave = new ArrayList<>();
        List<RankingEntry> metaToSave = new ArrayList<>();
        List<String> unmatchedNamesList = new ArrayList<>();
        int divisionEntries = 0;
        int p4pEntries = 0;
        int metaDivisionEntries = 0;
        int metaP4pEntries = 0;
        int unmatched = 0;

        String[] groups = html.split("<div class=\"view-grouping\">");
        Pattern headerPat = Pattern.compile("<div class=\"view-grouping-header\">(.*?)</div>", Pattern.DOTALL);
        Pattern champPat = Pattern.compile("rankings--athlete--champion.*?<h5>\\s*<a[^>]*>(.*?)</a>", Pattern.DOTALL);
        Pattern mediaRowPat = Pattern.compile("views-field-weight-class-rank[^>]*>\\s*(\\d+)\\s*</td>.*?views-field-title[^>]*>\\s*<a[^>]*>(.*?)</a>", Pattern.DOTALL);
        Pattern metaRowPat = Pattern.compile("views-field-meta-weight-class-rank[^>]*>\\s*(\\d+)\\s*</td>.*?views-field-title[^>]*>\\s*<a[^>]*>(.*?)</a>", Pattern.DOTALL);

        for (int i = 1; i < groups.length; i++) {
            String group = groups[i];
            Matcher hm = headerPat.matcher(group);
            if (!hm.find()) continue;
            String rawTitle = stripTags(hm.group(1));
            String canonical = canonicalDivision(rawTitle);
            if (canonical == null) continue;

            boolean isMetaGroup = group.contains("views-field-meta-weight-class-rank");
            if (isMetaGroup) {
                if (!seenMetaDivisions.add(canonical)) continue;
            } else {
                if (!seenMediaDivisions.add(canonical)) continue;
            }

            boolean isP4p = canonical.contains("Pound-for-Pound");
            RankingType type = isP4p ? RankingType.POUND_FOR_POUND : RankingType.DIVISION;
            String entrySource = isMetaGroup ? SOURCE_META : sourceName;

            if (!isP4p) {
                Matcher cm = champPat.matcher(group);
                if (cm.find()) {
                    String champRaw = stripTags(cm.group(1));
                    Athlete champ = findAthlete(champRaw, athletesByName);
                    if (champ != null) {
                        RankingEntry entry = buildEntry(champ, type, canonical, 0, true, today, entrySource, url, now);
                        if (isMetaGroup) {
                            metaToSave.add(entry);
                            metaDivisionEntries++;
                        } else {
                            toSave.add(entry);
                            champ.setChampion(true);
                            champ.setRankingPosition(0);
                            champ.setDivision(canonical);
                            touchedAthletes.put(champ.getId(), champ);
                            divisionEntries++;
                        }
                    } else {
                        unmatched++;
                        unmatchedNamesList.add(champRaw);
                    }
                }
            }

            Matcher rm = (isMetaGroup ? metaRowPat : mediaRowPat).matcher(group);
            while (rm.find()) {
                int pos;
                try {
                    pos = Integer.parseInt(rm.group(1).trim());
                } catch (NumberFormatException ex) {
                    continue;
                }
                if (pos < 1 || pos > 15) continue;

                String nameRaw = stripTags(rm.group(2));
                Athlete a = findAthlete(nameRaw, athletesByName);
                if (a == null) {
                    unmatched++;
                    unmatchedNamesList.add(nameRaw);
                    continue;
                }
                RankingEntry entry = buildEntry(a, type, canonical, pos, false, today, entrySource, url, now);
                if (isMetaGroup) {
                    metaToSave.add(entry);
                    if (isP4p) metaP4pEntries++; else metaDivisionEntries++;
                } else {
                    toSave.add(entry);
                    if (isP4p) {
                        p4pEntries++;
                        // Also provide official P4P under Meta view so P4P Men & Women works in both tabs
                        metaToSave.add(buildEntry(a, type, canonical, pos, false, today, SOURCE_META, url, now));
                        metaP4pEntries++;
                    } else {
                        divisionEntries++;
                        if (!Boolean.TRUE.equals(a.getChampion())) {
                            a.setRankingPosition(pos);
                        }
                        a.setDivision(canonical);
                        touchedAthletes.put(a.getId(), a);
                    }
                }
            }
        }

        if (!toSave.isEmpty()) {
            rankingRepository.saveAll(toSave);
        }
        if (!metaToSave.isEmpty()) {
            rankingRepository.saveAll(metaToSave);
        }
        if (!touchedAthletes.isEmpty()) {
            athleteRepository.saveAll(touchedAthletes.values());
        }

        if (metaDivisionEntries == 0) {
            Set<Long> officialRankedIds = new HashSet<>();
            Set<Long> officialFemaleIds = new HashSet<>();
            for (RankingEntry re : toSave) {
                if (re.getAthlete() != null) {
                    officialRankedIds.add(re.getAthlete().getId());
                    if (re.getDivision() != null && re.getDivision().startsWith("Women's")) {
                        officialFemaleIds.add(re.getAthlete().getId());
                    }
                }
            }
            int[] fallbackMeta = rebuildMetaRankings(today, now, athletesByName.values(), officialRankedIds, officialFemaleIds);
            metaDivisionEntries = fallbackMeta[0];
            metaP4pEntries = fallbackMeta[1];
        }

        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("effectiveDate", today.toString());
        summary.put("divisionEntries", divisionEntries);
        summary.put("p4pEntries", p4pEntries);
        summary.put("metaDivisionEntries", metaDivisionEntries);
        summary.put("metaP4pEntries", metaP4pEntries);
        summary.put("totalSaved", toSave.size() + metaToSave.size());
        summary.put("unmatchedNames", unmatched);
        summary.put("unmatchedSample", unmatchedNamesList.stream().distinct().limit(25).toList());
        summary.put("divisionsCount", seenMediaDivisions.size());
        return summary;
    }

    private int[] rebuildMetaRankings(LocalDate today, Instant now, java.util.Collection<Athlete> allAthletes,
                                      Set<Long> officialRankedIds, Set<Long> officialFemaleIds) {
        rankingRepository.deleteMetaByEffectiveDate(today);

        Map<Long, AthleteValence> valencesByAthleteId = new HashMap<>();
        for (AthleteValence v : valenceRepository.findAll()) {
            if (v.getAthlete() != null) {
                valencesByAthleteId.put(v.getAthlete().getId(), v);
            }
        }

        LocalDate activeCutoff = today.minusMonths(24);
        Map<Long, LocalDate> latestUfcFight = new HashMap<>();
        Map<Long, int[]> ufcStats = new HashMap<>(); // [ufcWins, ufcLosses, recent5Wins, recent5Losses, recent5Count]
        for (Object[] row : fightRecordRepository.findAllUfcFightResultsOrdered()) {
            if (!(row[0] instanceof Number idNum)) continue;
            long aid = idNum.longValue();
            LocalDate dt = row[2] instanceof LocalDate d ? d : null;
            if (dt != null) latestUfcFight.putIfAbsent(aid, dt);
            String res = row[1] != null ? row[1].toString() : "";
            int[] st = ufcStats.computeIfAbsent(aid, k -> new int[5]);
            if ("WIN".equalsIgnoreCase(res)) {
                st[0]++;
                if (st[4] < 5) { st[2]++; st[4]++; }
            } else if ("LOSS".equalsIgnoreCase(res)) {
                st[1]++;
                if (st[4] < 5) { st[3]++; st[4]++; }
            }
        }

        Set<Long> femaleIds = new HashSet<>(officialFemaleIds);
        femaleIds.addAll(fightRecordRepository.findFemaleAthleteIdsByFightDivision());

        List<String> targetDivisions = List.of(
                "Flyweight", "Bantamweight", "Featherweight", "Lightweight",
                "Welterweight", "Middleweight", "Light Heavyweight", "Heavyweight",
                "Women's Strawweight", "Women's Flyweight", "Women's Bantamweight"
        );

        Map<String, List<Athlete>> byDiv = new LinkedHashMap<>();
        for (String d : targetDivisions) byDiv.put(d, new ArrayList<>());

        Map<Long, Double> scores = new HashMap<>();
        for (Athlete a : allAthletes) {
            if (a.getStatus() != null && !"ACTIVE".equalsIgnoreCase(a.getStatus().name())) continue;
            LocalDate lastFight = latestUfcFight.get(a.getId());
            boolean recentlyActive = lastFight != null && !lastFight.isBefore(activeCutoff);
            if (!officialRankedIds.contains(a.getId()) && !recentlyActive) continue;

            if (a.getDivision() == null || a.getDivision().isBlank()) continue;
            String canon = canonicalDivision(a.getDivision());
            if (canon == null) continue;

            // Enforce gender separation so female fighters never enter male divisions
            if (femaleIds.contains(a.getId()) && !canon.startsWith("Women's")) {
                if ("Flyweight".equals(canon) || "Bantamweight".equals(canon) || "Featherweight".equals(canon)) {
                    canon = "Women's " + canon;
                } else {
                    continue;
                }
            }
            if (!byDiv.containsKey(canon)) continue;
            byDiv.get(canon).add(a);
            scores.put(a.getId(), computeMetaScore(a, valencesByAthleteId.get(a.getId()), ufcStats.get(a.getId())));
        }

        List<RankingEntry> metaEntries = new ArrayList<>();
        List<Athlete> menPool = new ArrayList<>();
        List<Athlete> womenPool = new ArrayList<>();
        int metaDivCount = 0;

        for (Map.Entry<String, List<Athlete>> e : byDiv.entrySet()) {
            String div = e.getKey();
            List<Athlete> list = e.getValue();
            list.sort((x, y) -> Double.compare(scores.getOrDefault(y.getId(), 0.0), scores.getOrDefault(x.getId(), 0.0)));
            int limit = Math.min(15, list.size());
            for (int i = 0; i < limit; i++) {
                Athlete a = list.get(i);
                int pos = i + 1;
                boolean isChamp = Boolean.TRUE.equals(a.getChampion());
                metaEntries.add(buildEntry(a, RankingType.DIVISION, div, pos, isChamp, today, SOURCE_META, "local://meta-engine", now));
                metaDivCount++;
                if (div.startsWith("Women's")) {
                    womenPool.add(a);
                } else {
                    menPool.add(a);
                }
            }
        }

        menPool.sort((x, y) -> Double.compare(scores.getOrDefault(y.getId(), 0.0), scores.getOrDefault(x.getId(), 0.0)));
        womenPool.sort((x, y) -> Double.compare(scores.getOrDefault(y.getId(), 0.0), scores.getOrDefault(x.getId(), 0.0)));

        int metaP4pCount = 0;
        for (int i = 0; i < Math.min(15, menPool.size()); i++) {
            Athlete a = menPool.get(i);
            metaEntries.add(buildEntry(a, RankingType.POUND_FOR_POUND, "Men's Pound-for-Pound", i + 1, Boolean.TRUE.equals(a.getChampion()), today, SOURCE_META, "local://meta-engine", now));
            metaP4pCount++;
        }
        for (int i = 0; i < Math.min(15, womenPool.size()); i++) {
            Athlete a = womenPool.get(i);
            metaEntries.add(buildEntry(a, RankingType.POUND_FOR_POUND, "Women's Pound-for-Pound", i + 1, Boolean.TRUE.equals(a.getChampion()), today, SOURCE_META, "local://meta-engine", now));
            metaP4pCount++;
        }

        if (!metaEntries.isEmpty()) {
            rankingRepository.saveAll(metaEntries);
        }
        return new int[]{metaDivCount, metaP4pCount};
    }

    private double computeMetaScore(Athlete a, AthleteValence v, int[] ufc) {
        double valAvg = 55.0;
        if (v != null) {
            valAvg = (nz(v.getBoxing()) + nz(v.getMuayThai()) + nz(v.getWrestling()) + nz(v.getJiuJitsu())
                    + nz(v.getTakedownDefense()) + nz(v.getStamina()) + nz(v.getStrikingDefense()) + nz(v.getKnockoutPower())) / 8.0;
        }
        int ufcWins = ufc != null ? ufc[0] : (a.getWins() != null ? a.getWins() : 0);
        int ufcLosses = ufc != null ? ufc[1] : (a.getLosses() != null ? a.getLosses() : 0);
        int recent5W = ufc != null ? ufc[2] : 0;
        int recent5L = ufc != null ? ufc[3] : 0;
        int totalUfc = Math.max(1, ufcWins + ufcLosses);
        double ufcWinRate = (double) ufcWins / totalUfc;

        double score = (valAvg * 0.45)
                + (ufcWinRate * 16.0)
                + (Math.min(ufcWins, 16) * 0.65)
                - (ufcLosses * 1.4)
                + (recent5W * 2.8)
                - (recent5L * 3.4);

        if (Boolean.TRUE.equals(a.getChampion())) score += 42.0;
        else if (Boolean.TRUE.equals(a.getFormerChampion())) score += 7.0;

        if (a.getRankingPosition() != null && a.getRankingPosition() >= 1 && a.getRankingPosition() <= 15) {
            score += (16 - a.getRankingPosition()) * 2.2;
        }
        return score;
    }

    private int nz(Integer v) {
        return v != null ? v : 55;
    }

    private String stripTags(String s) {
        return s == null ? "" : s.replaceAll("<[^>]+>", " ").replace("&amp;", "&").replace("&#039;", "'").replaceAll("\\s+", " ").trim();
    }

    private RankingEntry buildEntry(Athlete a, RankingType type, String division, int pos, boolean champ,
                                    LocalDate date, String sourceName, String sourceUrl, Instant now) {
        RankingEntry e = new RankingEntry();
        e.setAthlete(a);
        e.setType(type);
        e.setDivision(division);
        e.setPosition(pos);
        e.setChampion(champ);
        e.setFormerChampion(false);
        e.setEffectiveDate(date);
        e.setSourceName(sourceName);
        e.setSourceUrl(sourceUrl);
        e.setCollectedAt(now);
        e.setValidatedAt(now);
        return e;
    }

    private Athlete findAthlete(String rawName, Map<String, Athlete> athletesByName) {
        String norm = normalizeName(rawName);
        Athlete exact = athletesByName.get(norm);
        if (exact != null) return exact;
        // Fallback: match by last token + first token prefix
        String[] parts = norm.split(" ");
        if (parts.length >= 2) {
            String first = parts[0];
            String last = parts[parts.length - 1];
            for (Map.Entry<String, Athlete> e : athletesByName.entrySet()) {
                String k = e.getKey();
                if (k.contains(first) && k.endsWith(last)) return e.getValue();
            }
        }
        return null;
    }

    private String normalizeName(String raw) {
        if (raw == null) return "";
        String nfd = Normalizer.normalize(raw, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        return nfd.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9\\s]", " ").replaceAll("\\s+", " ").trim();
    }

    private String canonicalDivision(String rawTitle) {
        String n = normalizeName(rawTitle);
        if (n.contains("men") && n.contains("pound")) return "Men's Pound-for-Pound";
        if ((n.contains("women") || n.contains("feminino")) && n.contains("pound")) return "Women's Pound-for-Pound";
        if (n.contains("peso por peso feminino")) return "Women's Pound-for-Pound";
        if (n.contains("peso por peso")) return "Men's Pound-for-Pound";
        if (n.contains("palha") || n.contains("strawweight")) return "Women's Strawweight";
        if ((n.contains("feminino") || n.contains("women")) && (n.contains("mosca") || n.contains("flyweight"))) return "Women's Flyweight";
        if ((n.contains("feminino") || n.contains("women")) && (n.contains("galo") || n.contains("bantamweight"))) return "Women's Bantamweight";
        if ((n.contains("feminino") || n.contains("women")) && (n.contains("pena") || n.contains("featherweight"))) return "Women's Featherweight";
        if (n.contains("mosca") || n.contains("flyweight")) return "Flyweight";
        if (n.contains("galo") || n.contains("bantamweight")) return "Bantamweight";
        if (n.contains("pena") || n.contains("featherweight")) return "Featherweight";
        if (n.contains("leve") || n.contains("lightweight")) return "Lightweight";
        if (n.contains("meio medio") || n.contains("welterweight")) return "Welterweight";
        if (n.contains("meio pesado") || n.contains("light heavyweight")) return "Light Heavyweight";
        if (n.contains("medio") || n.contains("middleweight")) return "Middleweight";
        if (n.contains("pesado") || n.contains("heavyweight")) return "Heavyweight";
        return null;
    }

    @Cacheable("divisions")
    public List<DivisionSummaryDto> listDivisions() {
        Map<String, List<ChampionRefDto>> championsByDivision = new LinkedHashMap<>();
        for (Athlete champ : athleteRepository.findByChampionTrueOrderByDivisionAsc()) {
            if (champ.getDivision() == null || champ.getDivision().isBlank()) continue;
            championsByDivision
                    .computeIfAbsent(champ.getDivision().toLowerCase(), k -> new ArrayList<>())
                    .add(new ChampionRefDto(champ.getPublicId(), champ.getName(), champ.getNickname(), champ.getDivision()));
        }

        List<DivisionSummaryDto> out = new ArrayList<>();
        for (Object[] row : athleteRepository.divisionStats()) {
            String division = (String) row[0];
            long total = ((Number) row[1]).longValue();
            long active = row[2] == null ? 0L : ((Number) row[2]).longValue();
            long ranked = row[3] == null ? 0L : ((Number) row[3]).longValue();
            List<ChampionRefDto> champs = championsByDivision.getOrDefault(division.toLowerCase(), List.of());
            out.add(new DivisionSummaryDto(division, total, active, ranked, champs));
        }
        return out;
    }

    private RankingRowDto toDto(RankingEntry r) {
        Athlete a = r.getAthlete();
        return new RankingRowDto(
                r.getType(),
                r.getDivision(),
                r.getPosition(),
                r.getChampion(),
                r.getFormerChampion(),
                r.getEffectiveDate(),
                a != null ? a.getPublicId() : null,
                a != null ? a.getName() : null,
                a != null ? a.getNickname() : null,
                a != null ? a.getNationality() : null,
                a != null ? DtoMapper.resolvePhoto(a.getPhotoUrl(), a.getPhotoLicense()) : null,
                new ApiResponse.ProvenanceDto(r.getSourceName(), r.getSourceUrl(), r.getCollectedAt(), r.getValidatedAt())
        );
    }

    private String blankToNull(String v) {
        return (v == null || v.isBlank()) ? null : v.trim();
    }

    public record RankingRowDto(
            RankingType type,
            String division,
            Integer position,
            Boolean champion,
            Boolean formerChampion,
            LocalDate effectiveDate,
            String athletePublicId,
            String athleteName,
            String athleteNickname,
            String athleteNationality,
            String athletePhotoUrl,
            ApiResponse.ProvenanceDto provenance
    ) {}

    public record ChampionRefDto(String publicId, String name, String nickname, String division) {}

    public record DivisionSummaryDto(
            String division,
            long totalAthletes,
            long activeAthletes,
            long rankedAthletes,
            List<ChampionRefDto> champions
    ) {}
}
