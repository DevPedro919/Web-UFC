package com.ufc.analytics.shared.repository;

import com.ufc.analytics.shared.domain.AthleteValence;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AthleteValenceRepository extends JpaRepository<AthleteValence, Long> {
    Optional<AthleteValence> findTopByAthletePublicIdOrderByCalculatedAtDesc(String publicId);
    List<AthleteValence> findByAthletePublicIdOrderByCalculatedAtAsc(String publicId);

    @Modifying
    @Query("delete from AthleteValence v where v.athlete.id in :athleteIds")
    void deleteByAthleteIds(@Param("athleteIds") List<Long> athleteIds);
}
