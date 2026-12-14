package com.ufc.analytics.shared.repository;

import com.ufc.analytics.shared.domain.AthleteCareerStat;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AthleteCareerStatRepository extends JpaRepository<AthleteCareerStat, Long> {
    Optional<AthleteCareerStat> findByAthletePublicId(String athletePublicId);
    long countBySourceName(String sourceName);

    @Modifying
    @Query("delete from AthleteCareerStat s where s.athlete.id in :athleteIds")
    void deleteByAthleteIds(@Param("athleteIds") List<Long> athleteIds);
}
