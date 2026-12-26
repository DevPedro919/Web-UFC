package com.ufc.analytics.shared.repository;

import com.ufc.analytics.shared.domain.FavoriteAthlete;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface FavoriteAthleteRepository extends JpaRepository<FavoriteAthlete, Long> {
    List<FavoriteAthlete> findByOwnerKeyOrderByPriorityDescCreatedAtAsc(String ownerKey);
    Optional<FavoriteAthlete> findByOwnerKeyAndAthletePublicId(String ownerKey, String athletePublicId);
    boolean existsByOwnerKeyAndAthletePublicId(String ownerKey, String athletePublicId);
    void deleteByOwnerKeyAndAthletePublicId(String ownerKey, String athletePublicId);
}
