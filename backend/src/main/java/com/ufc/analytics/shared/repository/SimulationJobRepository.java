package com.ufc.analytics.shared.repository;

import com.ufc.analytics.shared.domain.SimulationJob;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SimulationJobRepository extends JpaRepository<SimulationJob, Long> {
    Optional<SimulationJob> findByPublicId(String publicId);
}
