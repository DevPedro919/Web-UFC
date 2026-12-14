package com.ufc.analytics.shared.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ufc.analytics.shared.domain.AnalysisCacheEntry;
import com.ufc.analytics.shared.repository.AnalysisCacheRepository;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Optional;
import java.util.function.Supplier;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Reuses previously computed analyses when underlying inputs & methodology have not changed (RNF-11).
 */
@Service
public class AnalysisCacheService {
    private final AnalysisCacheRepository repository;
    private final ObjectMapper objectMapper;

    public AnalysisCacheService(AnalysisCacheRepository repository, ObjectMapper objectMapper) {
        this.repository = repository;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public <T> T getOrCompute(String type, String key, String methodologyVersion, String inputMaterial,
                              Class<T> targetClass, Supplier<T> supplier) {
        String hash = sha256(methodologyVersion + "|" + inputMaterial);
        Optional<AnalysisCacheEntry> existing = repository.findByCacheKey(key);
        if (existing.isPresent()) {
            AnalysisCacheEntry entry = existing.get();
            if (hash.equals(entry.getInputHash()) && methodologyVersion.equals(entry.getMethodologyVersion())) {
                try {
                    return objectMapper.readValue(entry.getPayloadJson(), targetClass);
                } catch (Exception ignored) {
                    // fall through to recompute
                }
            }
        }
        T computed = supplier.get();
        try {
            AnalysisCacheEntry entry = existing.orElseGet(AnalysisCacheEntry::new);
            entry.setCacheKey(key);
            entry.setAnalysisType(type);
            entry.setMethodologyVersion(methodologyVersion);
            entry.setInputHash(hash);
            entry.setPayloadJson(objectMapper.writeValueAsString(computed));
            entry.setCreatedAt(Instant.now());
            repository.save(entry);
        } catch (Exception ignored) {
            // cache persistence must never break analysis response
        }
        return computed;
    }

    public static String sha256(String text) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(md.digest(text.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            return Integer.toHexString(text.hashCode());
        }
    }
}
