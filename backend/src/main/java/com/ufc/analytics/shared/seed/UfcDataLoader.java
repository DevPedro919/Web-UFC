package com.ufc.analytics.shared.seed;

import com.ufc.analytics.shared.service.UfcStatsImportService;
import com.ufc.analytics.shared.repository.AthleteRepository;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;

@Configuration
public class UfcDataLoader {
    private static final Logger log = LoggerFactory.getLogger(UfcDataLoader.class);

    @Bean
    @Order(1)
    CommandLineRunner loadUfcData(UfcStatsImportService importer,
                                  AthleteRepository athletes,
                                  @Value("${app.import.ufcstats.enabled:true}") boolean enabled) {
        return args -> {
            if (!enabled) {
                log.info("UFC bundled import disabled");
                return;
            }
            if (athletes.count() > 100) {
                log.info("UFC data already present ({} athletes), skipping import", athletes.count());
                return;
            }
            try {
                Map<String, Object> result = importer.importBundled();
                log.info("UFC import done: {}", result);
            } catch (Exception e) {
                log.warn("UFC import failed, keeping existing data: {}", e.toString());
            }
        };
    }
}
