package com.ufc.analytics.shared.seed;

import com.ufc.analytics.shared.service.FightLabImportService;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;

@Configuration
public class FightLabDataLoader {
    private static final Logger log = LoggerFactory.getLogger(FightLabDataLoader.class);

    @Bean
    @Order(0)
    CommandLineRunner loadFightLabData(FightLabImportService importer,
                                       @Value("${app.import.fightlab.enabled:false}") boolean enabled,
                                       @Value("${app.import.fightlab.sqlite-path:./data/fightlab.db}") String sqlitePath) {
        return args -> {
            if (!enabled) {
                log.info("FightLab import disabled");
                return;
            }
            if (importer.isAlreadyImported()) {
                log.info("FightLab dataset already imported, skipping");
                return;
            }
            try {
                Map<String, Object> result = importer.importFromSqlite(sqlitePath);
                log.info("FightLab import done: {}", result);
            } catch (Exception e) {
                log.warn("FightLab import failed, keeping existing data: {}", e.toString(), e);
            }
        };
    }
}
