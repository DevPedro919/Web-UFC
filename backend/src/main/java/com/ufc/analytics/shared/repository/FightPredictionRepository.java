package com.ufc.analytics.shared.repository;

import com.ufc.analytics.shared.domain.FightPrediction;
import com.ufc.analytics.shared.domain.UpcomingFight;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface FightPredictionRepository extends JpaRepository<FightPrediction, Long> {
    Optional<FightPrediction> findByUpcomingFight(UpcomingFight upcomingFight);
    Optional<FightPrediction> findByUpcomingFightPublicId(String upcomingFightPublicId);
    List<FightPrediction> findByUpcomingFightIdIn(List<Long> upcomingFightIds);
}
