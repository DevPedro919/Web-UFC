package com.ufc.analytics.shared.repository;

import com.ufc.analytics.shared.domain.AnalysisCacheEntry;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AnalysisCacheRepository extends JpaRepository<AnalysisCacheEntry, Long> {
    Optional<AnalysisCacheEntry> findByCacheKey(String cacheKey);
}
