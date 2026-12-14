package com.ufc.analytics.shared.repository;

import com.ufc.analytics.shared.domain.IngestionRun;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface IngestionRunRepository extends JpaRepository<IngestionRun, Long> {
    List<IngestionRun> findTop20ByOrderByStartedAtDesc();
}
