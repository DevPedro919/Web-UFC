package com.ufc.analytics.shared.repository;

import com.ufc.analytics.shared.domain.Arena;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ArenaRepository extends JpaRepository<Arena, Long> {
    Optional<Arena> findByPublicId(String publicId);
    Optional<Arena> findFirstByCityIgnoreCaseAndCountryIgnoreCase(String city, String country);
    boolean existsByNameIgnoreCaseAndCityIgnoreCaseAndCountryIgnoreCase(String name, String city, String country);

    @Query("""
            select a from Arena a
            where (:q is null or :q = '' or lower(a.name) like lower(concat('%', :q, '%'))
                or lower(coalesce(a.city, '')) like lower(concat('%', :q, '%'))
                or lower(coalesce(a.country, '')) like lower(concat('%', :q, '%')))
              and (:country is null or :country = '' or lower(coalesce(a.country, '')) = lower(:country))
              and (:city is null or :city = '' or lower(coalesce(a.city, '')) = lower(:city))
            """)
    Page<Arena> search(@Param("q") String q,
                       @Param("country") String country,
                       @Param("city") String city,
                       Pageable pageable);

    default Page<Arena> search(String q, Pageable pageable) {
        return search(q, null, null, pageable);
    }
}
