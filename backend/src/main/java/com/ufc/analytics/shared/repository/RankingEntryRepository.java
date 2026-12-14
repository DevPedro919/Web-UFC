package com.ufc.analytics.shared.repository;

import com.ufc.analytics.shared.domain.RankingEntry;
import com.ufc.analytics.shared.domain.enums.RankingType;
import java.time.LocalDate;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface RankingEntryRepository extends JpaRepository<RankingEntry, Long> {
    List<RankingEntry> findByAthletePublicIdOrderByEffectiveDateDesc(String publicId);
    List<RankingEntry> findByTypeAndDivisionOrderByPositionAsc(RankingType type, String division);
    List<RankingEntry> findByTypeAndDivisionOrderByEffectiveDateDescPositionAsc(RankingType type, String division);

    @Query("select max(r.effectiveDate) from RankingEntry r where (:asOfDate is null or r.effectiveDate <= :asOfDate)")
    LocalDate findLatestEffectiveDate(@Param("asOfDate") LocalDate asOfDate);

    @Query("""
            select max(r.effectiveDate) from RankingEntry r
            where (:type is null or r.type = :type)
              and (:sourceFilter is null
                   or (:sourceFilter = 'META' and r.sourceName = 'UFC Analytics Meta Engine')
                   or (:sourceFilter = 'MEDIA' and coalesce(r.sourceName, '') <> 'UFC Analytics Meta Engine'))
              and (:asOfDate is null or r.effectiveDate <= :asOfDate)
            """)
    LocalDate findLatestEffectiveDateFiltered(@Param("type") RankingType type,
                                              @Param("sourceFilter") String sourceFilter,
                                              @Param("asOfDate") LocalDate asOfDate);

    @EntityGraph(attributePaths = {"athlete"})
    @Query("""
            select r from RankingEntry r
            where (:type is null or r.type = :type)
              and (:sourceFilter is null
                   or (:sourceFilter = 'META' and r.sourceName = 'UFC Analytics Meta Engine')
                   or (:sourceFilter = 'MEDIA' and coalesce(r.sourceName, '') <> 'UFC Analytics Meta Engine'))
              and (:division is null or :division = '' or lower(coalesce(r.division, '')) = lower(:division))
              and (:effectiveDate is null or r.effectiveDate = :effectiveDate)
            """)
    Page<RankingEntry> searchFiltered(@Param("type") RankingType type,
                                      @Param("sourceFilter") String sourceFilter,
                                      @Param("division") String division,
                                      @Param("effectiveDate") LocalDate effectiveDate,
                                      Pageable pageable);

    @org.springframework.data.jpa.repository.Modifying
    @Query("delete from RankingEntry r where r.effectiveDate = :effectiveDate and r.sourceName = :sourceName")
    void deleteByEffectiveDateAndSourceName(@Param("effectiveDate") LocalDate effectiveDate, @Param("sourceName") String sourceName);

    @org.springframework.data.jpa.repository.Modifying
    @Query("delete from RankingEntry r where r.effectiveDate = :effectiveDate and coalesce(r.sourceName, '') <> 'UFC Analytics Meta Engine'")
    void deleteMediaByEffectiveDate(@Param("effectiveDate") LocalDate effectiveDate);

    @org.springframework.data.jpa.repository.Modifying
    @Query("delete from RankingEntry r where r.effectiveDate = :effectiveDate and r.sourceName = 'UFC Analytics Meta Engine'")
    void deleteMetaByEffectiveDate(@Param("effectiveDate") LocalDate effectiveDate);

    @EntityGraph(attributePaths = {"athlete"})
    @Query("""
            select r from RankingEntry r
            where (:type is null or r.type = :type)
              and (:division is null or :division = '' or lower(coalesce(r.division, '')) = lower(:division))
              and (:effectiveDate is null or r.effectiveDate = :effectiveDate)
            """)
    Page<RankingEntry> search(@Param("type") RankingType type,
                              @Param("division") String division,
                              @Param("effectiveDate") LocalDate effectiveDate,
                              Pageable pageable);

    @org.springframework.data.jpa.repository.Modifying
    @Query("delete from RankingEntry r where r.athlete.id in :athleteIds")
    void deleteByAthleteIds(@Param("athleteIds") List<Long> athleteIds);
}
