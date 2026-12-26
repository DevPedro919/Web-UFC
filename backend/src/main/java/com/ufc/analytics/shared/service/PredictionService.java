package com.ufc.analytics.shared.service;

import com.ufc.analytics.api.v1.dto.UpcomingEventDto;
import com.ufc.analytics.shared.domain.FightPrediction;
import com.ufc.analytics.shared.domain.FightRecord;
import com.ufc.analytics.shared.domain.UpcomingFight;
import com.ufc.analytics.shared.domain.enums.FightMethod;
import com.ufc.analytics.shared.domain.enums.FightResult;
import com.ufc.analytics.shared.repository.FightRecordRepository;
import com.ufc.analytics.shared.repository.FightPredictionRepository;
import com.ufc.analytics.shared.repository.UpcomingFightRepository;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PredictionService {
    private final UpcomingFightRepository upcomingFightRepository;
    private final FightPredictionRepository predictionRepository;
    private final FightRecordRepository fightRecordRepository;

    public PredictionService(UpcomingFightRepository upcomingFightRepository, FightPredictionRepository predictionRepository,
                             FightRecordRepository fightRecordRepository) {
        this.upcomingFightRepository = upcomingFightRepository;
        this.predictionRepository = predictionRepository;
        this.fightRecordRepository = fightRecordRepository;
    }

    /**
     * Scoreboard: resolves each pick against the real result (FightRecord of the
     * picked fighter vs that opponent near the event date).
     * Points: winner 10, method +5, round +5 (exact pick = 20).
     */
    @Transactional(readOnly = true)
    public Map<String, Object> stats() {
        List<FightPrediction> picks = predictionRepository.findAll();
        List<FightRecord> records = fightRecordRepository.findAll();
        List<Map<String, Object>> history = new ArrayList<>();
        int resolved = 0, winnerHits = 0, methodHits = 0, exactHits = 0, points = 0, pending = 0;
        Map<String, int[]> byConfidence = new LinkedHashMap<>();
        List<Boolean> chronological = new ArrayList<>();

        picks.sort((x, y) -> {
            LocalDate dx = x.getUpcomingFight() != null ? x.getUpcomingFight().getEventDate() : null;
            LocalDate dy = y.getUpcomingFight() != null ? y.getUpcomingFight().getEventDate() : null;
            if (dx == null) return 1;
            if (dy == null) return -1;
            return dx.compareTo(dy);
        });

        for (FightPrediction pick : picks) {
            UpcomingFight fight = pick.getUpcomingFight();
            if (fight == null || pick.getPickedWinnerName() == null) continue;
            String opponent = FightDedupeService.normalize(pick.getPickedWinnerName())
                    .equals(FightDedupeService.normalize(fight.getFighterAName()))
                    ? fight.getFighterBName() : fight.getFighterAName();
            FightRecord result = null;
            for (FightRecord r : records) {
                if (r.getAthlete() == null || r.getOpponentName() == null || r.getEventDate() == null) continue;
                if (!FightDedupeService.normalize(r.getAthlete().getName())
                        .equals(FightDedupeService.normalize(pick.getPickedWinnerName()))) continue;
                if (!FightDedupeService.normalize(r.getOpponentName())
                        .equals(FightDedupeService.normalize(opponent))) continue;
                if (fight.getEventDate() != null
                        && Math.abs(ChronoUnit.DAYS.between(fight.getEventDate(), r.getEventDate())) > 45) continue;
                result = r;
                break;
            }
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("eventName", fight.getEventName());
            row.put("eventDate", fight.getEventDate() != null ? fight.getEventDate().toString() : null);
            row.put("fighterAName", fight.getFighterAName());
            row.put("fighterBName", fight.getFighterBName());
            row.put("pickedWinnerName", pick.getPickedWinnerName());
            row.put("predictedMethod", pick.getPredictedMethod());
            row.put("predictedRound", pick.getPredictedRound());
            row.put("confidence", pick.getConfidence());
            if (result == null || result.getResult() == null) {
                pending++;
                row.put("status", fight.getEventDate() != null && fight.getEventDate().isBefore(LocalDate.now())
                        ? "AGUARDANDO_RESULTADO" : "PENDENTE");
                history.add(row);
                continue;
            }
            resolved++;
            boolean winnerHit = result.getResult() == FightResult.WIN;
            String actualMethod = actualMethod(result.getMethod());
            boolean methodHit = winnerHit && actualMethod != null && actualMethod.equals(pick.getPredictedMethod());
            boolean roundHit = methodHit && pick.getPredictedRound() != null
                    && pick.getPredictedRound().equals(result.getRoundEnded());
            int pts = (winnerHit ? 10 : 0) + (methodHit ? 5 : 0) + (roundHit ? 5 : 0);
            points += pts;
            if (winnerHit) winnerHits++;
            if (methodHit) methodHits++;
            if (winnerHit && methodHit && (pick.getPredictedRound() == null || roundHit)) exactHits++;
            chronological.add(winnerHit);
            String conf = pick.getConfidence() != null ? pick.getConfidence() : "MEDIUM";
            int[] agg = byConfidence.computeIfAbsent(conf, k -> new int[2]);
            agg[0]++;
            if (winnerHit) agg[1]++;
            row.put("status", winnerHit ? "ACERTOU" : "ERROU");
            row.put("actualWinnerName", winnerHit ? pick.getPickedWinnerName() : opponent);
            row.put("actualMethod", actualMethod);
            row.put("actualRound", result.getRoundEnded());
            row.put("points", pts);
            history.add(row);
        }

        int streak = 0;
        for (int i = chronological.size() - 1; i >= 0; i--) {
            if (chronological.get(i)) streak++;
            else break;
        }
        Collections.reverse(history);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("totalPicks", picks.size());
        out.put("resolved", resolved);
        out.put("pending", pending);
        out.put("winnerHits", winnerHits);
        out.put("methodHits", methodHits);
        out.put("exactHits", exactHits);
        out.put("points", points);
        out.put("accuracyPct", resolved > 0 ? Math.round(winnerHits * 1000.0 / resolved) / 10.0 : null);
        out.put("currentStreak", streak);
        Map<String, Object> confOut = new LinkedHashMap<>();
        byConfidence.forEach((k, v) -> confOut.put(k, Map.of("total", v[0], "hits", v[1],
                "accuracyPct", v[0] > 0 ? Math.round(v[1] * 1000.0 / v[0]) / 10.0 : 0)));
        out.put("byConfidence", confOut);
        out.put("history", history);
        return out;
    }

    private static String actualMethod(FightMethod m) {
        if (m == null) return null;
        return switch (m) {
            case KNOCKOUT, TECHNICAL_KNOCKOUT -> "KO_TKO";
            case SUBMISSION -> "SUBMISSION";
            case DECISION_UNANIMOUS, DECISION_SPLIT, DECISION_MAJORITY -> "DECISION";
            default -> null;
        };
    }

    @Transactional
    public List<UpcomingEventDto> upcomingEvents(boolean includePastDays) {
        LocalDate today = LocalDate.now();
        LocalDate from = includePastDays ? today.minusDays(7) : today.minusDays(1);
        List<UpcomingFight> fights = upcomingFightRepository.findByEventDateGreaterThanEqualOrderByEventDateAscBoutOrderAsc(from);
        if (fights.isEmpty()) {
            fights = upcomingFightRepository.findAllByOrderByEventDateAscBoutOrderAsc();
        }
        if (fights.isEmpty()) return List.of();

        List<Long> ids = fights.stream().map(UpcomingFight::getId).toList();
        Map<Long, FightPrediction> byFightId = predictionRepository.findByUpcomingFightIdIn(ids).stream()
                .collect(Collectors.toMap(p -> p.getUpcomingFight().getId(), p -> p, (a, b) -> a));

        // Collapse duplicate upcoming bouts (ESPN + manual import variants),
        // keeping the row that already has a prediction or photos.
        List<UpcomingFight> deduped = new ArrayList<>();
        for (UpcomingFight f : fights) {
            int dupIndex = -1;
            for (int i = 0; i < deduped.size(); i++) {
                UpcomingFight kept = deduped.get(i);
                String a = FightDedupeService.normalize(f.getFighterAName());
                String b = FightDedupeService.normalize(f.getFighterBName());
                String ka = FightDedupeService.normalize(kept.getFighterAName());
                String kb = FightDedupeService.normalize(kept.getFighterBName());
                boolean samePair = (a.equals(ka) && b.equals(kb)) || (a.equals(kb) && b.equals(ka));
                if (samePair && FightDedupeService.isSameBout(f.getFighterBName(), f.getEventDate(), f.getEventName(),
                        kept.getFighterBName(), kept.getEventDate(), kept.getEventName())) {
                    dupIndex = i;
                    break;
                }
                if (samePair && FightDedupeService.isSameBout(f.getFighterBName(), f.getEventDate(), f.getEventName(),
                        kept.getFighterAName(), kept.getEventDate(), kept.getEventName())) {
                    dupIndex = i;
                    break;
                }
            }
            if (dupIndex < 0) {
                deduped.add(f);
            } else {
                UpcomingFight kept = deduped.get(dupIndex);
                boolean keptHasPick = byFightId.containsKey(kept.getId());
                boolean newHasPick = byFightId.containsKey(f.getId());
                boolean keptHasPhoto = kept.getFighterAPhotoUrl() != null && kept.getFighterBPhotoUrl() != null;
                boolean newHasPhoto = f.getFighterAPhotoUrl() != null && f.getFighterBPhotoUrl() != null;
                if ((!keptHasPick && newHasPick) || (!keptHasPhoto && newHasPhoto && !keptHasPick)) {
                    deduped.set(dupIndex, f);
                }
            }
        }
        fights = deduped;

        // auto-lock predictions for events within 1 day
        Instant now = Instant.now();
        boolean changed = false;
        for (UpcomingFight f : fights) {
            FightPrediction p = byFightId.get(f.getId());
            if (p != null && !p.isLocked() && isLocked(f.getEventDate(), today)) {
                p.setLocked(true);
                p.setLockedAt(now);
                p.setUpdatedAt(now);
                changed = true;
            }
        }
        if (changed) predictionRepository.saveAll(byFightId.values());

        Map<String, List<UpcomingFight>> grouped = new LinkedHashMap<>();
        for (UpcomingFight f : fights) {
            String key = (f.getEventPublicId() != null && !f.getEventPublicId().isBlank())
                    ? f.getEventPublicId()
                    : (safe(f.getEventName()) + "|" + f.getEventDate());
            grouped.computeIfAbsent(key, k -> new ArrayList<>()).add(f);
        }

        List<UpcomingEventDto> out = new ArrayList<>();
        for (List<UpcomingFight> group : grouped.values()) {
            UpcomingFight first = group.get(0);
            long daysUntil = first.getEventDate() == null ? 999 : ChronoUnit.DAYS.between(today, first.getEventDate());
            boolean locked = isLocked(first.getEventDate(), today);
            List<UpcomingEventDto.UpcomingFightDto> fightDtos = new ArrayList<>();
            int predicted = 0;
            for (UpcomingFight f : group) {
                FightPrediction p = byFightId.get(f.getId());
                UpcomingEventDto.PredictionDto pdto = toPredictionDto(p, locked, now);
                if (p != null && hasPick(p)) predicted++;
                fightDtos.add(toFightDto(f, pdto));
            }
            out.add(new UpcomingEventDto(
                    first.getEventPublicId(),
                    first.getEventName(),
                    first.getEventDate(),
                    first.getCity(),
                    first.getCountry(),
                    first.getArenaName(),
                    first.getSourceName(),
                    daysUntil,
                    locked,
                    fightDtos.size(),
                    predicted,
                    fightDtos
            ));
        }
        return out;
    }

    @Transactional
    public UpcomingEventDto.UpcomingFightDto savePrediction(String upcomingFightPublicId, UpcomingEventDto.SavePredictionRequest req) {
        if (req == null) throw new IllegalArgumentException("Payload inválido.");
        UpcomingFight fight = upcomingFightRepository.findByPublicId(upcomingFightPublicId)
                .orElseThrow(() -> new NoSuchElementException("Luta futura não encontrada: " + upcomingFightPublicId));

        LocalDate today = LocalDate.now();
        boolean lockedByDate = isLocked(fight.getEventDate(), today);
        FightPrediction p = predictionRepository.findByUpcomingFight(fight).orElse(null);
        if ((p != null && p.isLocked()) || lockedByDate) {
            // persist lock if needed
            if (p != null && !p.isLocked()) {
                p.setLocked(true);
                p.setLockedAt(Instant.now());
                p.setUpdatedAt(Instant.now());
                predictionRepository.save(p);
            }
            throw new IllegalStateException("Palpite bloqueado: falta menos de 1 dia para o evento (ou o evento já ocorreu).");
        }

        validateRequest(req, fight);

        Instant now = Instant.now();
        if (p == null) {
            p = new FightPrediction();
            p.setPublicId("prd_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12));
            p.setUpcomingFight(fight);
        }
        p.setPickedWinnerPublicId(blankToNull(req.pickedWinnerPublicId()));
        p.setPickedWinnerName(resolvePickedWinnerName(req.pickedWinnerPublicId(), fight));
        p.setPredictedMethod(normalizeMethod(req.predictedMethod()));
        p.setPredictedRound(normalizeRound(req.predictedMethod(), req.predictedRound(), fight));
        p.setConfidence(normalizeConfidence(req.confidence()));
        p.setNotes(trimToNull(req.notes(), 1000));
        p.setUpdatedAt(now);
        // if saving and event is within 1 day (edge) lock it
        if (isLocked(fight.getEventDate(), today)) {
            p.setLocked(true);
            p.setLockedAt(now);
        }
        predictionRepository.save(p);
        return toFightDto(fight, toPredictionDto(p, isLocked(fight.getEventDate(), today), now));
    }

    private void validateRequest(UpcomingEventDto.SavePredictionRequest req, UpcomingFight fight) {
        String method = normalizeMethod(req.predictedMethod());
        if (method == null) throw new IllegalArgumentException("Selecione o método do palpite.");
        if (!Set.of("DECISION", "KO_TKO", "SUBMISSION").contains(method)) {
            throw new IllegalArgumentException("Método inválido.");
        }
        String winner = blankToNull(req.pickedWinnerPublicId());
        if (winner == null) throw new IllegalArgumentException("Selecione o vencedor do palpite.");
        boolean matchesA = winner.equals(blankToNull(fight.getFighterAPublicId())) || safe(winner).equals(safe(fight.getFighterAName()));
        boolean matchesB = winner.equals(blankToNull(fight.getFighterBPublicId())) || safe(winner).equals(safe(fight.getFighterBName()));
        if (!matchesA && !matchesB) {
            throw new IllegalArgumentException("Vencedor inválido para esta luta.");
        }
        if ("DECISION".equals(method)) {
            if (req.predictedRound() != null) throw new IllegalArgumentException("Não informe round para decisão.");
        } else {
            Integer r = req.predictedRound();
            int max = fight.getScheduledRounds() != null && fight.getScheduledRounds() > 0 ? fight.getScheduledRounds() : 5;
            if (r == null || r < 1 || r > max) throw new IllegalArgumentException("Round inválido (1 a " + max + ").");
        }
        String conf = normalizeConfidence(req.confidence());
        if (conf != null && !Set.of("LOW", "MEDIUM", "HIGH").contains(conf)) {
            throw new IllegalArgumentException("Confiança inválida.");
        }
    }

    private boolean isLocked(LocalDate eventDate, LocalDate today) {
        if (eventDate == null) return false;
        long days = ChronoUnit.DAYS.between(today, eventDate);
        return days <= 1; // lock when 1 day left, on event day, or past
    }

    private boolean hasPick(FightPrediction p) {
        return p != null && (p.getPickedWinnerPublicId() != null || p.getPickedWinnerName() != null);
    }

    private UpcomingEventDto.PredictionDto toPredictionDto(FightPrediction p, boolean lockedByDate, Instant now) {
        if (p == null) {
            return new UpcomingEventDto.PredictionDto(null, null, null, null, null, null, null, lockedByDate, null, null);
        }
        boolean locked = p.isLocked() || lockedByDate;
        return new UpcomingEventDto.PredictionDto(
                p.getPublicId(), p.getPickedWinnerPublicId(), p.getPickedWinnerName(),
                p.getPredictedMethod(), p.getPredictedRound(), p.getConfidence(), p.getNotes(),
                locked, p.getLockedAt(), p.getUpdatedAt());
    }

    private UpcomingEventDto.UpcomingFightDto toFightDto(UpcomingFight f, UpcomingEventDto.PredictionDto p) {
        return new UpcomingEventDto.UpcomingFightDto(
                f.getPublicId(), f.getEventPublicId(), f.getEventName(), f.getEventDate(), f.getCity(), f.getCountry(), f.getArenaName(),
                f.getFighterAName(), f.getFighterAPublicId(), f.getFighterAPhotoUrl(),
                f.getFighterBName(), f.getFighterBPublicId(), f.getFighterBPhotoUrl(),
                f.getDivision(), f.getScheduledRounds(), f.getBoutOrder(), f.getTitleFight(), f.getSourceName(), p);
    }

    private String resolvePickedWinnerName(String pickedWinnerPublicId, UpcomingFight fight) {
        String id = blankToNull(pickedWinnerPublicId);
        if (id == null) return null;
        if (id.equals(blankToNull(fight.getFighterAPublicId()))) return fight.getFighterAName();
        if (id.equals(blankToNull(fight.getFighterBPublicId()))) return fight.getFighterBName();
        // fallback by name match
        if (safe(id).equals(safe(fight.getFighterAName()))) return fight.getFighterAName();
        if (safe(id).equals(safe(fight.getFighterBName()))) return fight.getFighterBName();
        return null;
    }

    private String normalizeMethod(String m) {
        String v = blankToNull(m);
        if (v == null) return null;
        v = v.trim().toUpperCase(Locale.ROOT).replace('-', '_').replace(' ', '_');
        if (v.equals("KO") || v.equals("TKO") || v.equals("KO/TKO") || v.equals("KOTKO")) return "KO_TKO";
        if (v.equals("SUB")) return "SUBMISSION";
        if (v.equals("DEC")) return "DECISION";
        return v;
    }
    private Integer normalizeRound(String method, Integer round, UpcomingFight fight) {
        if ("DECISION".equals(normalizeMethod(method))) return null;
        return round;
    }
    private String normalizeConfidence(String c) {
        String v = blankToNull(c);
        return v == null ? null : v.trim().toUpperCase(Locale.ROOT);
    }
    private String blankToNull(String s) { return (s == null || s.isBlank()) ? null : s.trim(); }
    private String trimToNull(String s, int max) {
        String v = blankToNull(s);
        if (v == null) return null;
        return v.length() > max ? v.substring(0, max) : v;
    }
    private String safe(String s) { return s == null ? "" : s.trim().toLowerCase(Locale.ROOT); }
}


