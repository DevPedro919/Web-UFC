package com.ufc.analytics.api.v1.dto;

import java.time.LocalDate;

public record RealEventDto(
        String publicId,
        String name,
        LocalDate eventDate,
        String city,
        String country,
        String arenaPublicId,
        String arenaName,
        ApiResponse.ProvenanceDto provenance
) {}
