package com.ufc.analytics.shared.repository;

import com.ufc.analytics.shared.domain.RealEvent;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface RealEventRepository extends JpaRepository<RealEvent, Long> {
    Optional<RealEvent> findByPublicId(String publicId);
    List<RealEvent> findByArenaPublicIdOrderByEventDateDesc(String arenaPublicId);
    List<RealEvent> findByCityIgnoreCaseAndCountryIgnoreCaseOrderByEventDateDesc(String city, String country);
    List<RealEvent> findByCityIgnoreCaseOrderByEventDateDesc(String city);
    Page<RealEvent> findAllByOrderByEventDateDesc(Pageable pageable);
    long countByArenaIsNull();
    List<RealEvent> findByArenaIsNull();
    long countByArenaId(Long arenaId);

    @Query("""
            select e.country, e.city, count(e), min(e.eventDate), max(e.eventDate)
            from RealEvent e
            where (e.city is not null and e.city <> '') or (e.country is not null and e.country <> '')
            group by e.country, e.city
            order by count(e) desc, e.country asc, e.city asc
            """)
    List<Object[]> locationSummary();

    @Query("""
            select e from RealEvent e
            where (:q is null or :q = '' or lower(e.name) like lower(concat('%', :q, '%'))
                or lower(coalesce(e.city, '')) like lower(concat('%', :q, '%'))
                or lower(coalesce(e.country, '')) like lower(concat('%', :q, '%')))
              and (:country is null or :country = '' or lower(coalesce(e.country, '')) = lower(:country))
              and (:city is null or :city = '' or lower(coalesce(e.city, '')) = lower(:city))
              and (:fromDate is null or e.eventDate >= :fromDate)
              and (:toDate is null or e.eventDate <= :toDate)
            """)
    Page<RealEvent> search(@Param("q") String q,
                           @Param("country") String country,
                           @Param("city") String city,
                           @Param("fromDate") LocalDate fromDate,
                           @Param("toDate") LocalDate toDate,
                           Pageable pageable);
}
