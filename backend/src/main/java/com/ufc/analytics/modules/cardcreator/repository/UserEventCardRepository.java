package com.ufc.analytics.modules.cardcreator.repository;

import com.ufc.analytics.modules.cardcreator.domain.UserEventCard;
import com.ufc.analytics.shared.domain.enums.FightType;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UserEventCardRepository extends JpaRepository<UserEventCard, Long> {
    Optional<UserEventCard> findByPublicId(String publicId);

    @EntityGraph(attributePaths = {"arena", "fights", "fights.fighterA", "fights.fighterB"})
    Optional<UserEventCard> findDetailedByPublicId(String publicId);

    Page<UserEventCard> findAllByOrderByUpdatedAtDesc(Pageable pageable);

    @Query("""
            select c from UserEventCard c
            where (:q is null or :q = '' or lower(c.name) like lower(concat('%', :q, '%'))
                or lower(coalesce(c.city, '')) like lower(concat('%', :q, '%'))
                or lower(coalesce(c.country, '')) like lower(concat('%', :q, '%')))
              and (:type is null or c.type = :type)
            """)
    Page<UserEventCard> search(@Param("q") String q,
                               @Param("type") FightType type,
                               Pageable pageable);

    @Query("select distinct f.fighterA.id from UserEventFight f union select distinct f.fighterB.id from UserEventFight f")
    java.util.List<Long> findReferencedAthleteIds();
}
