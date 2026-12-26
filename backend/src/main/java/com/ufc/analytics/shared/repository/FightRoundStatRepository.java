package com.ufc.analytics.shared.repository;

import com.ufc.analytics.shared.domain.FightRoundStat;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface FightRoundStatRepository extends JpaRepository<FightRoundStat, Long> {
    List<FightRoundStat> findByFightRecordPublicIdOrderByRoundNumberAsc(String fightRecordPublicId);
    List<FightRoundStat> findByFightRecordAthletePublicId(String athletePublicId);
    List<FightRoundStat> findByFightRecordIdIn(List<Long> fightRecordIds);

    @Modifying
    @Query("delete from FightRoundStat r where r.fightRecord.athlete.id in :athleteIds")
    void deleteByAthleteIds(@Param("athleteIds") List<Long> athleteIds);
}
