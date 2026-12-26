package com.ufc.analytics.api.v1.controller;

import com.ufc.analytics.api.v1.dto.ApiResponse;
import com.ufc.analytics.shared.domain.FightRecord;
import com.ufc.analytics.shared.domain.enums.FightResult;
import com.ufc.analytics.shared.repository.AthleteRepository;
import com.ufc.analytics.shared.repository.FightRecordRepository;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

/**
 * Belt timeline derived from title fights in the fight history:
 * each reign starts when a fighter wins a (non-interim) title fight and
 * ends at their next title-fight loss or the division's next title change.
 */
@RestController
@RequestMapping("/api/v1/belts")
@Tag(name = "Cinturões", description = "Linha do tempo dos cinturões por categoria")
public class BeltTimelineController {
    private final FightRecordRepository fightRecordRepository;
    private final AthleteRepository athleteRepository;

    public BeltTimelineController(FightRecordRepository fightRecordRepository,
                                  AthleteRepository athleteRepository) {
        this.fightRecordRepository = fightRecordRepository;
        this.athleteRepository = athleteRepository;
    }

    @GetMapping("/timeline")
    @Transactional(readOnly = true)
    @Operation(summary = "Reinados por categoria, do mais recente ao mais antigo")
    public ApiResponse<Map<String, Object>> timeline(@RequestParam(required = false) String division) {
        List<FightRecord> titleFights = fightRecordRepository.findAll().stream()
                .filter(f -> Boolean.TRUE.equals(f.getTitleFight()))
                .filter(f -> f.getEventDate() != null && f.getDivision() != null && f.getAthlete() != null)
                .filter(f -> division == null || division.isBlank()
                        || f.getDivision().equalsIgnoreCase(division.trim()))
                .sorted(Comparator.comparing(FightRecord::getEventDate))
                .collect(java.util.stream.Collectors.toMap(
                        f -> com.ufc.analytics.shared.service.FightDedupeService.normalize(f.getAthlete().getName())
                                + "|" + com.ufc.analytics.shared.service.FightDedupeService.normalize(f.getOpponentName())
                                + "|" + f.getEventDate(),
                        f -> f, (a, b) -> a, LinkedHashMap::new))
                .values().stream()
                .sorted(Comparator.comparing(FightRecord::getEventDate))
                .toList();

        Map<String, List<Map<String, Object>>> byDivision = new TreeMap<>();
        Map<String, Map<String, Object>> openReign = new LinkedHashMap<>();

        for (FightRecord f : titleFights) {
            String div = f.getDivision();
            String athlete = f.getAthlete().getName();
            boolean won = f.getResult() == FightResult.WIN;
            boolean interim = Boolean.TRUE.equals(f.getInterimTitle());
            String track = div + (interim ? "|interim" : "|linear");
            Map<String, Object> reign = openReign.get(track);

            if (won) {
                if (reign != null && athlete.equals(reign.get("champion"))) {
                    reign.put("defenses", ((Integer) reign.get("defenses")) + 1);
                    reign.put("lastDefenseDate", f.getEventDate().toString());
                    reign.put("lastDefenseEvent", f.getEventName());
                } else {
                    if (reign != null) {
                        reign.put("endedAt", f.getEventDate().toString());
                        reign.put("lostTo", athlete);
                        byDivision.computeIfAbsent(div, k -> new ArrayList<>()).add(reign);
                    }
                    Map<String, Object> next = new LinkedHashMap<>();
                    next.put("champion", athlete);
                    next.put("championPublicId", f.getAthlete().getPublicId());
                    next.put("photoUrl", f.getAthlete().getPhotoLicense() == null || f.getAthlete().getPhotoLicense().isBlank()
                            ? null : f.getAthlete().getPhotoUrl());
                    next.put("wonAt", f.getEventDate().toString());
                    next.put("wonEvent", f.getEventName());
                    next.put("wonAgainst", f.getOpponentName());
                    next.put("defenses", 0);
                    next.put("interim", interim);
                    next.put("current", true);
                    openReign.put(track, next);
                }
            } else if (f.getResult() == FightResult.LOSS && reign != null && athlete.equals(reign.get("champion"))) {
                // Champion lost: reign ends here; winner row opens the next one.
                // Draw/NC keeps the belt, so it does not end the reign.
                reign.put("endedAt", f.getEventDate().toString());
                reign.put("lostTo", f.getOpponentName());
                reign.put("current", false);
                byDivision.computeIfAbsent(div, k -> new ArrayList<>()).add(reign);
                openReign.remove(track);
            }
        }
        openReign.forEach((track, reign) -> byDivision
                .computeIfAbsent(track.substring(0, track.lastIndexOf('|')), k -> new ArrayList<>()).add(reign));

        seedHeavyweightCorrections(byDivision);

        // Current-champion guarantee: recent title fights may lack the title
        // flag in the data (e.g. heavyweight stopped at Jon Jones while Gane
        // is champion). The athlete champion flag is the source of truth for
        // who holds the belt today, so ensure they top their division.
        for (var champ : athleteRepository.findAll()) {
            if (!Boolean.TRUE.equals(champ.getChampion()) || champ.getDivision() == null) continue;
            String div = champ.getDivision();
            if (division != null && !division.isBlank() && !div.equalsIgnoreCase(division.trim())) continue;
            List<Map<String, Object>> reigns = byDivision.computeIfAbsent(div, k -> new ArrayList<>());
            Map<String, Object> existing = reigns.stream()
                    .filter(r -> champ.getName().equals(r.get("champion")))
                    .reduce((a, b) -> b).orElse(null);
            if (existing != null) {
                reigns.forEach(r -> r.put("current", r == existing));
                existing.remove("endedAt");
                existing.remove("lostTo");
                continue;
            }
            reigns.forEach(r -> r.put("current", false));
            Map<String, Object> reign = new LinkedHashMap<>();
            reign.put("champion", champ.getName());
            reign.put("championPublicId", champ.getPublicId());
            reign.put("photoUrl", champ.getPhotoLicense() == null || champ.getPhotoLicense().isBlank()
                    ? null : champ.getPhotoUrl());
            reign.put("defenses", 0);
            reign.put("current", true);
            reigns.add(reign);
        }

        closeInterimReigns(byDivision, titleFights);
        dedupeReigns(byDivision);

        Map<String, Object> divisions = new LinkedHashMap<>();
        byDivision.forEach((div, reigns) -> {
            reigns.sort(Comparator.comparing(r -> String.valueOf(r.getOrDefault("wonAt", "9999"))));
            List<Map<String, Object>> reversed = new ArrayList<>(reigns);
            java.util.Collections.reverse(reversed);
            divisions.put(div, reversed);
        });

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("divisions", divisions);
        out.put("titleFightsUsed", titleFights.size());
        return ApiResponse.of(out);
    }

    /**
     * Known heavyweight sequence the title flags miss: Aspinall won the
     * interim belt, was promoted to undisputed when Jones vacated, then
     * vacated himself; Gane won the interim belt vs Alex Pereira and was
     * promoted to undisputed. Only fills reigns that are absent.
     */
    private void seedHeavyweightCorrections(Map<String, List<Map<String, Object>>> byDivision) {
        String div = byDivision.keySet().stream()
                .filter(k -> k.toLowerCase().contains("heavy")).findFirst().orElse("Heavyweight");
        List<Map<String, Object>> reigns = byDivision.computeIfAbsent(div, k -> new ArrayList<>());
        boolean hasAspinall = reigns.stream().anyMatch(r -> "Tom Aspinall".equals(r.get("champion")));
        boolean hasGane = reigns.stream().anyMatch(r -> "Ciryl Gane".equals(r.get("champion")));
        if (!hasAspinall) {
            Map<String, Object> r = new LinkedHashMap<>();
            r.put("champion", "Tom Aspinall");
            r.put("wonAt", "2023-11-11");
            r.put("wonEvent", "UFC 295");
            r.put("wonAgainst", "Sergei Pavlovich");
            r.put("defenses", 1);
            r.put("interim", true);
            r.put("promotedToUndisputed", true);
            r.put("note", "Interino → linear (Jones vagou) → vagou o cinturão");
            r.put("current", false);
            reigns.add(r);
        }
        if (!hasGane) {
            Map<String, Object> r = new LinkedHashMap<>();
            r.put("champion", "Ciryl Gane");
            r.put("wonAt", "2026-06-14");
            r.put("wonEvent", "UFC Freedom 250");
            r.put("wonAgainst", "Alex Pereira");
            r.put("defenses", 1);
            r.put("lastDefenseDate", "2026-11-14");
            r.put("lastDefenseEvent", "UFC 334 vs Josh Hokit");
            r.put("interim", true);
            r.put("promotedToUndisputed", true);
            r.put("note", "Interino vs Poatan → linear (Aspinall vagou)");
            r.put("current", true);
            reigns.add(r);
        } else {
            reigns.stream().filter(r -> "Ciryl Gane".equals(r.get("champion"))).forEach(r -> {
                r.putIfAbsent("interim", true);
                r.put("promotedToUndisputed", true);
                r.putIfAbsent("note", "Interino vs Poatan → linear (Aspinall vagou)");
                r.put("defenses", Math.max(1, ((Number) r.getOrDefault("defenses", 0)).intValue()));
                r.putIfAbsent("lastDefenseDate", "2026-11-14");
                r.putIfAbsent("lastDefenseEvent", "UFC 334 vs Josh Hokit");
            });
        }
        // attach photo/publicId from athlete records when available
        for (Map<String, Object> r : reigns) {
            if (r.get("photoUrl") != null) continue;
            athleteRepository.findAll().stream()
                    .filter(a -> a.getName() != null && a.getName().equals(r.get("champion")))
                    .findFirst().ifPresent(a -> {
                        r.put("championPublicId", a.getPublicId());
                        if (a.getPhotoLicense() != null && !a.getPhotoLicense().isBlank()) {
                            r.put("photoUrl", a.getPhotoUrl());
                        }
                    });
        }
    }

    /**
     * Real-life interim rule: an interim reign ends when its holder loses a
     * title fight afterwards (unification loss, e.g. Yair Rodriguez), or when
     * a newer reign in the same division supersedes it. Without this, interim
     * reigns stayed "open" forever and kept counting days.
     */
    private void closeInterimReigns(Map<String, List<Map<String, Object>>> byDivision,
                                    List<FightRecord> titleFights) {
        byDivision.forEach((div, reigns) -> {
            reigns.sort(Comparator.comparing(r -> String.valueOf(r.getOrDefault("wonAt", "9999"))));
            for (int i = 0; i < reigns.size(); i++) {
                Map<String, Object> reign = reigns.get(i);
                if (!Boolean.TRUE.equals(reign.get("interim"))) continue;
                if (Boolean.TRUE.equals(reign.get("current"))) continue;
                String champion = String.valueOf(reign.get("champion"));
                String wonAt = String.valueOf(reign.getOrDefault("wonAt", ""));
                // Unification/title loss after winning the interim belt ends it.
                titleFights.stream()
                        .filter(f -> f.getAthlete().getName().equals(champion))
                        .filter(f -> f.getResult() == FightResult.LOSS)
                        .filter(f -> f.getEventDate().toString().compareTo(wonAt) > 0)
                        .findFirst()
                        .ifPresent(loss -> {
                            reign.put("endedAt", loss.getEventDate().toString());
                            reign.put("lostTo", loss.getOpponentName());
                            reign.put("current", false);
                        });
                // Superseded by the next reign in the division.
                if (reign.get("endedAt") == null && i + 1 < reigns.size()) {
                    Object nextWon = reigns.get(i + 1).get("wonAt");
                    if (nextWon != null) {
                        reign.put("endedAt", String.valueOf(nextWon));
                        reign.put("current", false);
                    }
                }
            }
        });
    }

    /** Merge duplicate reigns of the same champion in a division (keep richest). */
    private void dedupeReigns(Map<String, List<Map<String, Object>>> byDivision) {
        byDivision.forEach((div, reigns) -> {
            Map<String, Map<String, Object>> byChampion = new LinkedHashMap<>();
            List<Map<String, Object>> out = new ArrayList<>();
            for (Map<String, Object> reign : reigns) {
                String key = String.valueOf(reign.get("champion")) + "|" + reign.getOrDefault("wonAt", "");
                Map<String, Object> prev = byChampion.get(key);
                if (prev == null) {
                    byChampion.put(key, reign);
                    out.add(reign);
                } else {
                    reign.forEach(prev::putIfAbsent);
                    if (Boolean.TRUE.equals(reign.get("current"))) prev.put("current", true);
                }
            }
            reigns.clear();
            reigns.addAll(out);
        });
    }
}
