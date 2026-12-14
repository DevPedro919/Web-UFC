package com.ufc.analytics.shared.service;

import org.springframework.stereotype.Component;

/**
 * API-23: precedência simples (externalizável). manual/official > default/import > wikipedia/demo.
 */
@Component
public class SourcePrecedencePolicy {

    public int priority(String source) {
        if (source == null) return 0;
        String s = source.toLowerCase();
        if (s.contains("manual") || s.contains("correc") || s.contains("override")) return 100;
        if (s.contains("ufc.com") || s.contains("official") || s.contains("ufcstats")) return 80;
        if (s.contains("wikipedia")) return 40;
        if (s.contains("demo")) return 30;
        return 50;
    }

    public boolean shouldReplace(String existingSource, String incomingSource) {
        return compare(incomingSource, existingSource) >= 0;
    }

    public int compare(String incomingSource, String existingSource) {
        if (existingSource == null || existingSource.isBlank()) return 1;
        return Integer.compare(priority(incomingSource), priority(existingSource));
    }
}
