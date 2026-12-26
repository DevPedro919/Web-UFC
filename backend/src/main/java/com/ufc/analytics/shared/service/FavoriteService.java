package com.ufc.analytics.shared.service;

import com.ufc.analytics.shared.domain.Athlete;
import com.ufc.analytics.shared.domain.FavoriteAthlete;
import com.ufc.analytics.shared.domain.UpcomingFight;
import com.ufc.analytics.shared.repository.AthleteRepository;
import com.ufc.analytics.shared.repository.FavoriteAthleteRepository;
import com.ufc.analytics.shared.repository.FightRecordRepository;
import com.ufc.analytics.shared.repository.UpcomingFightRepository;
import java.text.Normalizer;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Favorite fighters: follow/unfollow, notes, notify flag (alerts hook) and
 * an enriched list (record, ranking, last UFC fight, next scheduled fight).
 * Single local owner today; ownerKey is the multi-user seam.
 */
@Service
public class FavoriteService {
    public static final String OWNER = "local";

    private final FavoriteAthleteRepository favorites;
    private final AthleteRepository athletes;
    private final FightRecordRepository fightRecords;
    private final UpcomingFightRepository upcomingFights;

    public FavoriteService(FavoriteAthleteRepository favorites,
                           AthleteRepository athletes,
                           FightRecordRepository fightRecords,
                           UpcomingFightRepository upcomingFights) {
        this.favorites = favorites;
        this.athletes = athletes;
        this.fightRecords = fightRecords;
        this.upcomingFights = upcomingFights;
    }

    public record FavoriteDto(
            String athletePublicId, String name, String nickname, String nationality,
            String division, String status, boolean champion, Integer rankingPosition,
            Integer wins, Integer losses, Integer draws, String photoUrl,
            LocalDate lastUfcFight, String nextFightEvent, LocalDate nextFightDate,
            String nextOpponent, int priority, String note, @com.fasterxml.jackson.annotation.JsonProperty("notify") boolean notifyEnabled) {}

    @Transactional(readOnly = true)
    public List<FavoriteDto> list() {
        Map<Long, LocalDate> lastFight = new HashMap<>();
        for (Object[] row : fightRecords.findLatestUfcFightDates()) {
            if (row[0] instanceof Number id && row[1] instanceof LocalDate date) {
                lastFight.put(id.longValue(), date);
            }
        }
        List<UpcomingFight> upcoming = upcomingFights
                .findByEventDateGreaterThanEqualOrderByEventDateAscBoutOrderAsc(LocalDate.now().minusDays(1));

        return favorites.findByOwnerKeyOrderByPriorityDescCreatedAtAsc(OWNER).stream()
                .map(f -> toDto(f, lastFight, upcoming))
                .sorted(Comparator
                        .comparing((FavoriteDto d) -> d.nextFightDate() == null)
                        .thenComparing(d -> d.nextFightDate() == null ? LocalDate.MAX : d.nextFightDate())
                        .thenComparing(Comparator.comparingInt(FavoriteDto::priority).reversed()))
                .toList();
    }

    /** Returns true when the athlete is now a favorite, false when removed. */
    @Transactional
    public boolean toggle(String athletePublicId) {
        var existing = favorites.findByOwnerKeyAndAthletePublicId(OWNER, athletePublicId);
        if (existing.isPresent()) {
            favorites.delete(existing.get());
            return false;
        }
        Athlete athlete = athletes.findByPublicId(athletePublicId)
                .orElseThrow(() -> new IllegalArgumentException("Lutador não encontrado: " + athletePublicId));
        FavoriteAthlete fav = new FavoriteAthlete();
        fav.setOwnerKey(OWNER);
        fav.setAthlete(athlete);
        favorites.save(fav);
        return true;
    }

    @Transactional
    public FavoriteDto update(String athletePublicId, String note, Boolean notify, Integer priority) {
        FavoriteAthlete fav = favorites.findByOwnerKeyAndAthletePublicId(OWNER, athletePublicId)
                .orElseThrow(() -> new IllegalArgumentException("Favorito não encontrado: " + athletePublicId));
        if (note != null) fav.setNote(note.isBlank() ? null : note.trim());
        if (notify != null) fav.setNotify(notify);
        if (priority != null) fav.setPriority(priority);
        favorites.save(fav);
        return list().stream()
                .filter(d -> d.athletePublicId().equals(athletePublicId))
                .findFirst().orElseThrow();
    }

    private FavoriteDto toDto(FavoriteAthlete f, Map<Long, LocalDate> lastFight, List<UpcomingFight> upcoming) {
        Athlete a = f.getAthlete();
        String nextEvent = null;
        LocalDate nextDate = null;
        String nextOpponent = null;
        for (UpcomingFight u : upcoming) {
            boolean isA = normalize(u.getFighterAName()).equals(normalize(a.getName()));
            boolean isB = normalize(u.getFighterBName()).equals(normalize(a.getName()));
            if (isA || isB) {
                nextEvent = u.getEventName();
                nextDate = u.getEventDate();
                nextOpponent = isA ? u.getFighterBName() : u.getFighterAName();
                break;
            }
        }
        return new FavoriteDto(
                a.getPublicId(), a.getName(), a.getNickname(), a.getNationality(),
                a.getDivision(), a.getStatus() == null ? null : a.getStatus().name(),
                Boolean.TRUE.equals(a.getChampion()), a.getRankingPosition(),
                a.getWins(), a.getLosses(), a.getDraws(), a.getPhotoUrl(),
                lastFight.get(a.getId()), nextEvent, nextDate, nextOpponent,
                f.getPriority(), f.getNote(), f.isNotify());
    }

    private static String normalize(String name) {
        if (name == null) return "";
        return Normalizer.normalize(name, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "").toLowerCase()
                .replaceAll("[^a-z0-9 ]", " ").replaceAll("\\s+", " ").trim();
    }
}
