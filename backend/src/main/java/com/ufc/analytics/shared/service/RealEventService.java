package com.ufc.analytics.shared.service;

import com.ufc.analytics.api.v1.dto.ApiResponse;
import com.ufc.analytics.api.v1.dto.RealEventDto;
import com.ufc.analytics.api.v1.dto.RecentEventDto;
import com.ufc.analytics.api.v1.support.SortUtils;
import com.ufc.analytics.shared.domain.FightRecord;
import com.ufc.analytics.shared.domain.RealEvent;
import com.ufc.analytics.shared.domain.enums.FightResult;
import com.ufc.analytics.shared.exception.ResourceNotFoundException;
import com.ufc.analytics.shared.repository.FightRecordRepository;
import com.ufc.analytics.shared.repository.RealEventRepository;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class RealEventService {
    private static final Set<String> ALLOWED_SORTS = Set.of("eventDate", "name", "country", "city");
    private final RealEventRepository realEventRepository;
    private final FightRecordRepository fightRecordRepository;

    public RealEventService(RealEventRepository realEventRepository, FightRecordRepository fightRecordRepository) {
        this.realEventRepository = realEventRepository;
        this.fightRecordRepository = fightRecordRepository;
    }

    public Page<RealEventDto> list(int page, int size) {
        return search(null, null, null, null, null, page, size, "eventDate", "desc");
    }

    public Page<RealEventDto> search(String q, String country, String city,
                                     LocalDate fromDate, LocalDate toDate,
                                     int page, int size, String sort, String dir) {
        Pageable pageable = SortUtils.buildPageable(page, size, sort, dir, "eventDate", Sort.Direction.DESC, ALLOWED_SORTS);
        return realEventRepository.search(safe(q), safe(country), safe(city), fromDate, toDate, pageable)
                .map(this::toDto);
    }

    public RealEventDto getByPublicId(String publicId) {
        return realEventRepository.findByPublicId(publicId).map(this::toDto)
                .orElseThrow(() -> new ResourceNotFoundException("Evento não encontrado: " + publicId));
    }

    public List<RealEventDto> byArena(String arenaPublicId) {
        return realEventRepository.findByArenaPublicIdOrderByEventDateDesc(arenaPublicId).stream().map(this::toDto).toList();
    }

    public List<RealEventDto> byCity(String city, String country) {
        if (city == null || city.isBlank()) return List.of();
        List<com.ufc.analytics.shared.domain.RealEvent> events = (country != null && !country.isBlank())
                ? realEventRepository.findByCityIgnoreCaseAndCountryIgnoreCaseOrderByEventDateDesc(city.trim(), country.trim())
                : realEventRepository.findByCityIgnoreCaseOrderByEventDateDesc(city.trim());
        if (events.isEmpty() && country != null && !country.isBlank()) {
            events = realEventRepository.findByCityIgnoreCaseOrderByEventDateDesc(city.trim());
        }
        return events.stream().map(this::toDto).toList();
    }

    public List<LocationHistoryDto> locationSummary() {
        return realEventRepository.locationSummary().stream()
                .map(row -> new LocationHistoryDto(
                        (String) row[0],
                        (String) row[1],
                        ((Number) row[2]).longValue(),
                        (LocalDate) row[3],
                        (LocalDate) row[4]
                ))
                .toList();
    }

    public List<RecentEventDto> recentCompletedEvents(int limit) {
        int safeLimit = Math.max(1, Math.min(limit, 20));
        // Fetch a generous window of fight rows so we can group into distinct events.
        List<FightRecord> rows = fightRecordRepository.findRecentEventFights(LocalDate.now(), PageRequest.of(0, 1200));

        // Group by canonical event key (merges duplicate DWCS/Contender name variants on same date).
        Map<String, List<FightRecord>> byEvent = new LinkedHashMap<>();
        Map<String, String> displayName = new java.util.HashMap<>();
        for (FightRecord fr : rows) {
            String key = eventKey(fr.getEventName(), fr.getEventDate());
            byEvent.computeIfAbsent(key, k -> new ArrayList<>()).add(fr);
            displayName.merge(key, fr.getEventName() == null ? "" : fr.getEventName().trim(),
                    (a, b) -> preferredEventName(a, b));
        }

        // Keep only the N most recent distinct events (map preserves recency order).
        List<Map.Entry<String, List<FightRecord>>> entries = byEvent.entrySet().stream()
                .limit(safeLimit)
                .toList();

        // Preload RealEvent metadata (city/country/arena) for matching names+dates.
        Map<String, RealEvent> meta = new java.util.HashMap<>();
        for (RealEvent re : realEventRepository.findAll()) {
            String mk = eventKey(re.getName(), re.getEventDate());
            RealEvent prev = meta.get(mk);
            if (prev == null || preferredEventName(prev.getName(), re.getName()).equals(re.getName())) {
                meta.put(mk, re);
            }
        }

        List<RecentEventDto> out = new ArrayList<>();
        for (Map.Entry<String, List<FightRecord>> entry : entries) {
            List<FightRecord> fights = entry.getValue();
            if (fights.isEmpty()) continue;
            FightRecord sample = fights.get(0);
            RealEvent re = meta.get(entry.getKey());

            // Group the two athlete-side rows into a single bout (prefer the WIN row as anchor).
            // Keep first-seen order and remember the best (max) row id for ordering.
            Map<String, FightRecord> byBout = new LinkedHashMap<>();
            Map<String, Long> boutOrder = new java.util.HashMap<>();
            for (FightRecord fr : fights) {
                FightRecord other = findOtherSide(fights, fr);
                String boutKey = boutKey(fr);
                // Merge duplicate imports of the same bout (e.g. DWCS name variants / duplicate athlete rows).
                String mergeKey = findMergeableBoutKey(byBout, fr, other);
                if (mergeKey != null) boutKey = mergeKey;
                FightRecord existing = byBout.get(boutKey);
                long id = fr.getId() != null ? fr.getId() : Long.MIN_VALUE;
                boutOrder.merge(boutKey, id, Math::max);
                if (existing == null || isWin(fr.getResult())) {
                    byBout.put(boutKey, fr);
                } else if (existing.getResult() == FightResult.DRAW && fr.getResult() == FightResult.DRAW) {
                    // keep first
                }
            }

            // Order bouts: title fights first, then by source id desc (main-card-first proxy).
            List<Map.Entry<String, FightRecord>> boutEntries = new ArrayList<>(byBout.entrySet());
            boutEntries.sort((e1, e2) -> {
                FightRecord f1 = e1.getValue();
                FightRecord f2 = e2.getValue();
                int t1 = Boolean.TRUE.equals(f1.getTitleFight()) ? 1 : 0;
                int t2 = Boolean.TRUE.equals(f2.getTitleFight()) ? 1 : 0;
                if (t1 != t2) return Integer.compare(t2, t1);
                long o1 = boutOrder.getOrDefault(e1.getKey(), Long.MIN_VALUE);
                long o2 = boutOrder.getOrDefault(e2.getKey(), Long.MIN_VALUE);
                return Long.compare(o2, o1);
            });

            List<RecentEventDto.FightDto> fightDtos = new ArrayList<>();
            for (Map.Entry<String, FightRecord> be : boutEntries) {
                FightRecord fr = be.getValue();
                FightRecord other = findOtherSide(fights, fr);
                String fighterAName = fr.getAthlete() != null ? fr.getAthlete().getName() : null;
                String fighterAPublicId = fr.getAthlete() != null ? fr.getAthlete().getPublicId() : null;
                String fighterAPhotoUrl = fr.getAthlete() != null ? fr.getAthlete().getPhotoUrl() : null;
                String fighterBName = other != null && other.getAthlete() != null ? other.getAthlete().getName() : fr.getOpponentName();
                String fighterBPublicId = other != null && other.getAthlete() != null ? other.getAthlete().getPublicId() : null;
                String fighterBPhotoUrl = other != null && other.getAthlete() != null ? other.getAthlete().getPhotoUrl() : null;

                String winnerName = null;
                String winnerPublicId = null;
                String resultLabel;
                if (fr.getResult() == FightResult.WIN) {
                    winnerName = fighterAName;
                    winnerPublicId = fighterAPublicId;
                    resultLabel = "WIN";
                } else if (fr.getResult() == FightResult.LOSS) {
                    winnerName = fighterBName;
                    winnerPublicId = fighterBPublicId;
                    resultLabel = "WIN";
                } else if (fr.getResult() == FightResult.DRAW) {
                    resultLabel = "DRAW";
                } else if (fr.getResult() == FightResult.NO_CONTEST) {
                    resultLabel = "NC";
                } else {
                    resultLabel = fr.getResult() != null ? fr.getResult().name() : null;
                }

                fightDtos.add(new RecentEventDto.FightDto(
                        fighterAName,
                        fighterAPublicId,
                        fighterAPhotoUrl,
                        fighterBName,
                        fighterBPublicId,
                        fighterBPhotoUrl,
                        winnerName,
                        winnerPublicId,
                        resultLabel,
                        fr.getMethod() != null ? fr.getMethod().name() : null,
                        FightMethodLabel.toPt(fr.getMethod()),
                        fr.getRoundEnded(),
                        fr.getTimeEnded(),
                        fr.getTitleFight(),
                        fr.getDivision()
                ));
            }

            String eventName = displayName.getOrDefault(entry.getKey(), sample.getEventName());
            out.add(new RecentEventDto(
                    eventName,
                    sample.getEventDate(),
                    re != null ? re.getCity() : null,
                    re != null ? re.getCountry() : null,
                    re != null && re.getArena() != null ? re.getArena().getName() : null,
                    fightDtos
            ));
        }

        return out;
    }

    private boolean isWin(FightResult r) {
        return r == FightResult.WIN;
    }

    private FightRecord findOtherSide(List<FightRecord> fights, FightRecord fr) {
        String a = normName(fr.getAthlete() != null ? fr.getAthlete().getName() : null);
        String b = normName(fr.getOpponentName());
        LocalDate d = fr.getEventDate();
        String ev = safeLower(fr.getEventName());
        for (FightRecord other : fights) {
            if (other == fr) continue;
            if (!safeLower(other.getEventName()).equals(ev)) continue;
            if ((d == null && other.getEventDate() != null) || (d != null && !d.equals(other.getEventDate()))) continue;
            String oa = normName(other.getAthlete() != null ? other.getAthlete().getName() : null);
            String ob = normName(other.getOpponentName());
            if (oa.equals(b) && ob.equals(a)) return other;
        }
        return null;
    }

    private String boutKey(FightRecord fr) {
        String a = normName(fr.getAthlete() != null ? fr.getAthlete().getName() : null);
        String b = normName(fr.getOpponentName());
        String first = a.compareTo(b) <= 0 ? a : b;
        String second = a.compareTo(b) <= 0 ? b : a;
        return safeLower(fr.getEventName()) + "|" + (fr.getEventDate() != null ? fr.getEventDate() : "") + "|" + first + "|" + second;
    }

    // Finds an existing bout that is the same real fight even if names differ slightly (duplicate athlete records).
    private String findMergeableBoutKey(Map<String, FightRecord> byBout, FightRecord fr, FightRecord other) {
        String aPid = fr.getAthlete() != null ? fr.getAthlete().getPublicId() : null;
        String bPid = other != null && other.getAthlete() != null ? other.getAthlete().getPublicId() : null;
        String aName = normName(fr.getAthlete() != null ? fr.getAthlete().getName() : null);
        String bName = normName(fr.getOpponentName());
        for (Map.Entry<String, FightRecord> e : byBout.entrySet()) {
            FightRecord ex = e.getValue();
            if (!sameFightDetails(fr, ex)) continue;
            String eaPid = ex.getAthlete() != null ? ex.getAthlete().getPublicId() : null;
            String eaName = normName(ex.getAthlete() != null ? ex.getAthlete().getName() : null);
            String ebName = normName(ex.getOpponentName());
            // share at least one fighter identity (publicId or exact normalized name) and same fight details => same bout
            boolean shareA = (aPid != null && aPid.equals(eaPid)) || (!aName.isEmpty() && aName.equals(eaName)) || (!aName.isEmpty() && aName.equals(ebName));
            boolean shareB = (bPid != null && bPid.equals(eaPid)) || (!bName.isEmpty() && bName.equals(ebName)) || (!bName.isEmpty() && bName.equals(eaName));
            if (shareA || shareB) return e.getKey();
        }
        return null;
    }

    private boolean sameFightDetails(FightRecord a, FightRecord b) {
        if (a.getRoundEnded() != null && b.getRoundEnded() != null && !a.getRoundEnded().equals(b.getRoundEnded())) return false;
        if (!safeLower(a.getTimeEnded()).equals(safeLower(b.getTimeEnded())) && a.getTimeEnded() != null && b.getTimeEnded() != null) return false;
        if (a.getMethod() != null && b.getMethod() != null && a.getMethod() != b.getMethod()) return false;
        // same division or both null
        String da = safeLower(a.getDivision());
        String db = safeLower(b.getDivision());
        if (!da.isEmpty() && !db.isEmpty() && !da.equals(db)) return false;
        return true;
    }

    private String eventKey(String name, LocalDate date) {
        return canonicalEventName(name) + "|" + (date != null ? date.toString() : "");
    }

    // Canonicalize event names so duplicate imports (e.g. "Dana White's Contender Series: Season 10, Week 10"
    // vs "Dana White's Contender Series 2026 - Week 10") collapse into one event.
    private String canonicalEventName(String name) {
        String n = normName(name);
        if (n.isEmpty()) return "";
        if (n.contains("contender series") || n.matches(".*\\bdwcs\\b.*")) {
            String week = null;
            java.util.regex.Matcher mw = java.util.regex.Pattern.compile("week\\s*(\\d+)").matcher(n);
            if (mw.find()) week = mw.group(1);
            // Key by week only (+ date is already part of eventKey) so "Season 10, Week 10" and "2026 - Week 10" merge.
            if (week != null) return "dwcs|w" + week;
            return "dwcs|" + n;
        }
        return n;
    }

    // Prefer a cleaner/longer display name for merged duplicate events.
    private String preferredEventName(String a, String b) {
        String sa = a == null ? "" : a.trim();
        String sb = b == null ? "" : b.trim();
        if (sa.isEmpty()) return sb;
        if (sb.isEmpty()) return sa;
        int scoreA = (sa.contains("'") ? 2 : 0) + (sa.contains(":") ? 1 : 0) + sa.length();
        int scoreB = (sb.contains("'") ? 2 : 0) + (sb.contains(":") ? 1 : 0) + sb.length();
        return scoreB >= scoreA ? sb : sa;
    }

    private String normName(String s) {
        if (s == null) return "";
        String n = java.text.Normalizer.normalize(s, java.text.Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        return n.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9 ]", " ").replaceAll("\\s+", " ").trim();
    }

    private String safeLower(String v) {
        return v == null ? "" : v.trim().toLowerCase(Locale.ROOT);
    }

    public record LocationHistoryDto(String country, String city, long eventsCount, LocalDate firstEventDate, LocalDate lastEventDate) {}

    private String safe(String v) {
        if (v == null) return null;
        String t = v.trim();
        return t.isEmpty() ? null : t;
    }

    private RealEventDto toDto(com.ufc.analytics.shared.domain.RealEvent e) {
        return new RealEventDto(
                e.getPublicId(), e.getName(), e.getEventDate(), e.getCity(), e.getCountry(),
                e.getArena() != null ? e.getArena().getPublicId() : null,
                e.getArena() != null ? e.getArena().getName() : null,
                new ApiResponse.ProvenanceDto(e.getSourceName(), e.getSourceUrl(), e.getCollectedAt(), e.getValidatedAt())
        );
    }
}

