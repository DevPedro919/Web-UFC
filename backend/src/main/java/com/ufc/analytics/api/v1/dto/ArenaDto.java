package com.ufc.analytics.api.v1.dto;

import java.time.Instant;

public record ArenaDto(
        String publicId,
        String name,
        String city,
        String country,
        Integer capacity,
        String structure,
        Integer ufcEventsCount,
        ApiResponse.ProvenanceDto provenance,
        Instant updatedAt
) {}
