package com.ufc.analytics.shared.seed;

import com.ufc.analytics.shared.repository.AthleteRepository;
import com.ufc.analytics.shared.service.AthleteEligibilityService;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;

@Configuration
public class AthleteEligibilityStartupCleaner {
    private static final Logger log = LoggerFactory.getLogger(AthleteEligibilityStartupCleaner.class);

    @Bean
    @Order(2)
    CommandLineRunner cleanupNonUfcAthletes(AthleteRepository athletes,
                                            AthleteEligibilityService eligibilityService,
                                            @Value("${app.cleanup.non-ufc.on-startup:true}") boolean enabled) {
        return args -> {
            if (!enabled || athletes.count() <= 100) return;
            Map<String, Object> result = eligibilityService.cleanupIneligibleAthletes(false);
            int removed = ((Number) result.get("ineligibleRemovedOrPending")).intValue();
            if (removed > 0) {
                log.info("Cleaned up {} non-UFC/non-DWCS athletes from store: {}", removed, result);
            }
        };
    }
}
