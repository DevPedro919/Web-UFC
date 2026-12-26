package com.ufc.analytics.shared.repository;

import com.ufc.analytics.shared.domain.FightRecord;
import java.time.LocalDate;
import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface FightRecordRepository extends JpaRepository<FightRecord, Long> {
    List<FightRecord> findByAthletePublicIdOrderByEventDateDesc(String athletePublicId, Pageable pageable);
    List<FightRecord> findByAthleteId(Long athleteId);
    long countByAthletePublicId(String athletePublicId);
    long countBySourceName(String sourceName);

    @Query("""
            select f from FightRecord f
            where f.athlete.publicId = :publicId
              and (:scope = 'ALL'
                   or (:scope = 'UFC' and (f.isUfcFight = true or f.contenderSeries = true))
                   or (:scope = 'NON_UFC' and coalesce(f.isUfcFight, false) = false and coalesce(f.contenderSeries, false) = false))
            order by f.eventDate desc nulls last, f.id desc
            """)
    List<FightRecord> findByAthleteAndScope(@Param("publicId") String publicId,
                                            @Param("scope") String scope,
                                            Pageable pageable);

    @Query("""
            select distinct f.athlete.id from FightRecord f
            where f.isUfcFight = true
               or f.contenderSeries = true
               or lower(coalesce(f.eventName, '')) like '%contender series%'
               or lower(coalesce(f.eventName, '')) like '%dwcs%'
            """)
    List<Long> findEligibleAthleteIds();

    boolean existsByAthleteIdAndOpponentNameIgnoreCaseAndEventDate(Long athleteId, String opponentName, LocalDate eventDate);

    @Modifying
    @Query("delete from FightRecord f where f.athlete.id in :athleteIds")
    void deleteByAthleteIds(@Param("athleteIds") List<Long> athleteIds);

    @Query("""
            select f.athlete.id, max(f.eventDate) from FightRecord f
            where f.isUfcFight = true and f.eventDate is not null
            group by f.athlete.id
            """)
    List<Object[]> findLatestUfcFightDates();

    @Query("""
            select distinct f.athlete.id from FightRecord f
            where lower(coalesce(f.division, '')) like '%women%'
               or lower(coalesce(f.division, '')) like '%strawweight%'
               or lower(coalesce(f.division, '')) like '%feminino%'
            """)
    List<Long> findFemaleAthleteIdsByFightDivision();

    @Query("""
            select f.athlete.id, f.result, f.eventDate from FightRecord f
            where f.isUfcFight = true and f.eventDate is not null
            order by f.eventDate desc
            """)
    List<Object[]> findAllUfcFightResultsOrdered();

    @Query("""
            select f from FightRecord f
            join fetch f.athlete a
            where f.eventDate is not null
              and f.eventName is not null
              and (f.isUfcFight = true or f.contenderSeries = true)
              and f.eventDate <= :today
            order by f.eventDate desc, f.id desc
            """)
    List<FightRecord> findRecentEventFights(@Param("today") LocalDate today, Pageable pageable);
}

