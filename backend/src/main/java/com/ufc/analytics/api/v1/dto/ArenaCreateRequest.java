package com.ufc.analytics.api.v1.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ArenaCreateRequest(
        @NotBlank @Size(max = 160) String name,
        @Size(max = 120) String city,
        @Size(max = 120) String country,
        Integer capacity,
        @Size(max = 500) String structure,
        Integer ufcEventsCount
) {}
