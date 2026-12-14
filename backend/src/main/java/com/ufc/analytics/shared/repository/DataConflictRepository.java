package com.ufc.analytics.shared.repository;

import com.ufc.analytics.shared.domain.DataConflict;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DataConflictRepository extends JpaRepository<DataConflict, Long> {
    List<DataConflict> findByStatusOrderByCreatedAtDesc(String status);
    List<DataConflict> findByEntityTypeAndEntityPublicIdOrderByCreatedAtDesc(String entityType, String entityPublicId);
}
