package com.ufc.analytics.shared.service;

import com.ufc.analytics.shared.domain.DataConflict;
import com.ufc.analytics.shared.repository.DataConflictRepository;
import java.time.Instant;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DataConflictService {
    private static final Logger log = LoggerFactory.getLogger(DataConflictService.class);
    private final DataConflictRepository repository;

    public DataConflictService(DataConflictRepository repository) {
        this.repository = repository;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void record(String entityType, String publicId, String field, String existingSource, String existingValue,
                       String incomingSource, String incomingValue) {
        try {
            DataConflict c = new DataConflict();
            c.setEntityType(entityType == null ? "UNKNOWN" : entityType);
            c.setEntityPublicId(publicId == null ? "unknown" : publicId);
            c.setFieldName(field == null ? "unknown" : field);
            c.setExistingSource(existingSource);
            c.setExistingValue(existingValue);
            c.setIncomingSource(incomingSource);
            c.setIncomingValue(incomingValue);
            c.setStatus("OPEN");
            c.setCreatedAt(Instant.now());
            repository.saveAndFlush(c);
        } catch (Exception e) {
            log.warn("Could not record conflict {}.{} for {}: {}", entityType, field, publicId, e.getMessage());
        }
    }

    @Transactional(readOnly = true)
    public List<DataConflict> list(String status) {
        if (status == null || status.isBlank()) return repository.findAll().stream()
                .sorted((a,b) -> b.getCreatedAt().compareTo(a.getCreatedAt())).limit(100).toList();
        return repository.findByStatusOrderByCreatedAtDesc(status.trim().toUpperCase());
    }
}
