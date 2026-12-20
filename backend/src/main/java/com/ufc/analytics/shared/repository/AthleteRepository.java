package com.ufc.analytics.shared.repository;

import com.ufc.analytics.shared.domain.enums.AthleteStatus;
import com.ufc.analytics.shared.domain.Athlete;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AthleteRepository extends JpaRepository<Athlete, Long> {
    Optional<Athlete> findByPublicId(String publicId);
    Optional<Athlete> findFirstByNameIgnoreCaseAndNationalityIgnoreCase(String name, String nationality);

    @Query("""
            select a from Athlete a
            where (:q is null or :q = '' or lower(a.name) like lower(concat('%', :q, '%'))
                or lower(coalesce(a.nickname, '')) like lower(concat('%', :q, '%'))
                or lower(coalesce(a.nationality, '')) like lower(concat('%', :q, '%')))
              and (:division is null or :division = '' or lower(a.division) = lower(:division))
              and (:status is null or a.status = :status)
              and (:champion is null or coalesce(a.champion, false) = :champion)
              and (:formerChampion is null or coalesce(a.formerChampion, false) = :formerChampion)
              and (:nationality is null or :nationality = ''
                    or (:nationality = '__MISSING__' and (a.nationality is null or trim(a.nationality) = ''))
                    or (:nationality <> '__MISSING__' and lower(a.nationality) = lower(:nationality)))
            """)
    Page<Athlete> search(@Param("q") String q,
                         @Param("division") String division,
                         @Param("status") AthleteStatus status,
                         @Param("champion") Boolean champion,
                         @Param("formerChampion") Boolean formerChampion,
                         @Param("nationality") String nationality,
                         Pageable pageable);

    default Page<Athlete> search(String q, String division, AthleteStatus status, Pageable pageable) {
        return search(q, division, status, null, null, null, pageable);
    }

    default Page<Athlete> search(String q, String division, AthleteStatus status,
                                 Boolean champion, Boolean formerChampion, Pageable pageable) {
        return search(q, division, status, champion, formerChampion, null, pageable);
    }

    @Query("""
            select distinct a.nationality from Athlete a
            where a.nationality is not null and trim(a.nationality) <> ''
            order by a.nationality asc
            """)
    java.util.List<String> findDistinctNationalities();

    @Query("""
            select a.division,
                   count(a),
                   sum(case when a.status = com.ufc.analytics.shared.domain.enums.AthleteStatus.ACTIVE then 1 else 0 end),
                   sum(case when a.rankingPosition is not null then 1 else 0 end)
            from Athlete a
            where a.division is not null and a.division <> ''
            group by a.division
            order by a.division asc
            """)
    java.util.List<Object[]> divisionStats();

    java.util.List<Athlete> findByChampionTrueOrderByDivisionAsc();
}
