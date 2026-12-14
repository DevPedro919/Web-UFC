package com.ufc.analytics.shared.repository;

import com.ufc.analytics.shared.domain.AuditEntry;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AuditEntryRepository extends JpaRepository<AuditEntry, Long> {
    List<AuditEntry> findByEntityTypeAndEntityPublicIdOrderByCreatedAtDesc(String entityType, String entityPublicId);
}
