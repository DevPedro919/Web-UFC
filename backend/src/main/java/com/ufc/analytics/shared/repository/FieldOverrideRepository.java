package com.ufc.analytics.shared.repository;

import com.ufc.analytics.shared.domain.FieldOverride;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface FieldOverrideRepository extends JpaRepository<FieldOverride, Long> {
    List<FieldOverride> findByEntityTypeAndEntityPublicId(String entityType, String entityPublicId);
    Optional<FieldOverride> findByEntityTypeAndEntityPublicIdAndFieldName(String entityType, String entityPublicId, String fieldName);
}
