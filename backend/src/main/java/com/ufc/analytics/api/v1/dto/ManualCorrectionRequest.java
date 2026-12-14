package com.ufc.analytics.api.v1.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ManualCorrectionRequest(
        @NotBlank @Size(max = 120) String field,
        @Size(max = 2000) String value,
        @NotBlank @Size(max = 500) String reason,
        @Size(max = 120) String actor
) {}
