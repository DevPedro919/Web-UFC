package com.ufc.analytics.api.v1.dto;

import com.ufc.analytics.shared.domain.Arena;
import com.ufc.analytics.shared.domain.Athlete;
import com.ufc.analytics.shared.domain.AthleteValence;
import com.ufc.analytics.shared.domain.DataProvenance;
import com.ufc.analytics.shared.domain.FightRecord;
import com.ufc.analytics.shared.domain.FightRoundStat;
import com.ufc.analytics.shared.domain.RankingEntry;
import java.time.LocalDate;
import java.time.Period;

public final class DtoMapper {
    private static final String GENERIC_PHOTO_URL = "/assets/athlete-placeholder.svg";
    private DtoMapper() {}

    public static ApiResponse.ProvenanceDto toDto(DataProvenance p) {
        if (p == null) return null;
        return new ApiResponse.ProvenanceDto(p.getSourceName(), p.getSourceUrl(), p.getCollectedAt(), p.getValidatedAt());
    }

    public static String resolvePhoto(String photoUrl, String photoLicense) {
        if (photoUrl == null || photoUrl.isBlank()) return GENERIC_PHOTO_URL;
        if (photoLicense == null || photoLicense.isBlank()) return GENERIC_PHOTO_URL; // API-25
        return photoUrl;
    }

    public static AthleteDto toDto(Athlete a) {
        Integer age = null;
        if (a.getBirthDate() != null) {
            age = Period.between(a.getBirthDate(), LocalDate.now()).getYears();
        }
        return new AthleteDto(
                a.getPublicId(),
                a.getName(),
                a.getNickname(),
                a.getNationality(),
                a.getBirthDate(),
                age,
                a.getHeightCm(),
                a.getWeightKg(),
                a.getReachCm(),
                a.getDivision(),
                a.getStance(),
                a.getFightingStyle(),
                a.getTeam(),
                a.getBirthplace(),
                a.getStatus(),
                new AthleteDto.RecordDto(a.getWins(), a.getLosses(), a.getDraws(), a.getNoContests()),
                a.getChampion(),
                a.getFormerChampion(),
                a.getRankingPosition(),
                resolvePhoto(a.getPhotoUrl(), a.getPhotoLicense()),
                a.getPhotoLicense(),
                a.getBiography(),
                toDto(a.getProvenance()),
                a.getUpdatedAt()
        );
    }

    public static FightRecordDto toDto(FightRecord f) {
                return new FightRecordDto(
                f.getPublicId(),
                f.getOpponentName(),
                f.getEventName(),
                f.getEventDate(),
                f.getDivision(),
                f.getPromotion(),
                f.getResult(),
                f.getMethod(),
                com.ufc.analytics.shared.service.FightMethodLabel.toPt(f.getMethod()),
                f.getRoundEnded(),
                f.getTimeEnded(),
                f.getIsUfcFight(),
                f.getContenderSeries(),
                f.getTitleFight(),
                f.getInterimTitle(),
                new ApiResponse.ProvenanceDto(f.getSourceName(), f.getSourceUrl(), f.getCollectedAt(), f.getValidatedAt())
        );
    }

    public static ArenaDto toDto(Arena a) {
        return new ArenaDto(
                a.getPublicId(),
                a.getName(),
                a.getCity(),
                a.getCountry(),
                a.getCapacity(),
                a.getStructure(),
                a.getUfcEventsCount(),
                toDto(a.getProvenance()),
                a.getUpdatedAt()
        );
    }

    public static ValenceDto toDto(AthleteValence v) {
        if (v == null) return null;
        return new ValenceDto(
                v.getBoxing(), v.getMuayThai(), v.getWrestling(), v.getJiuJitsu(),
                v.getTakedownDefense(), v.getStamina(), v.getStrikingDefense(), v.getKnockoutPower(),
                v.getConfidence(), v.getMethodologyVersion(), v.getModelVersion(), v.getCalculatedAt(),
                v.getNotes(), true
        );
    }

    public static RankingEntryDto toDto(RankingEntry r) {
        return new RankingEntryDto(
                r.getType(), r.getDivision(), r.getPosition(), r.getChampion(), r.getFormerChampion(),
                r.getEffectiveDate(),
                new ApiResponse.ProvenanceDto(r.getSourceName(), r.getSourceUrl(), r.getCollectedAt(), r.getValidatedAt())
        );
    }

    public static FightRoundStatDto toDto(FightRoundStat s) {
        return new FightRoundStatDto(
                s.getRoundNumber(),
                s.getSignificantStrikesLanded(), s.getSignificantStrikesAttempted(), s.getSignificantStrikeAccuracy(),
                s.getTotalStrikesLanded(), s.getTotalStrikesAttempted(), s.getKnockdowns(), s.getStrikeDefensePct(),
                s.getTakedownsLanded(), s.getTakedownsAttempted(), s.getTakedownDefensePct(),
                s.getSubmissionAttempts(), s.getControlSeconds()
        );
    }
}

