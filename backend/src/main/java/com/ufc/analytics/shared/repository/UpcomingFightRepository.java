package com.ufc.analytics.shared.repository;

import com.ufc.analytics.shared.domain.UpcomingFight;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UpcomingFightRepository extends JpaRepository<UpcomingFight, Long> {
    Optional<UpcomingFight> findByPublicId(String publicId);
    List<UpcomingFight> findByEventDateGreaterThanEqualOrderByEventDateAscBoutOrderAsc(LocalDate date);
    List<UpcomingFight> findAllByOrderByEventDateAscBoutOrderAsc();
    boolean existsByEventNameIgnoreCaseAndEventDateAndFighterANameIgnoreCaseAndFighterBNameIgnoreCase(
            String eventName, LocalDate eventDate, String fighterAName, String fighterBName);

    @Query("select distinct f.eventPublicId from UpcomingFight f where f.eventDate >= :from")
    List<String> findEventPublicIdsFrom(@Param("from") LocalDate from);
}
