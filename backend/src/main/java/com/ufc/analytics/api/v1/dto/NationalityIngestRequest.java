package com.ufc.analytics.api.v1.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import java.util.List;

public record NationalityIngestRequest(
        @NotBlank String source,
        @NotEmpty @Valid List<NationalityRow> athletes
) {
    public record NationalityRow(
            @NotBlank String athletePublicId,
            @NotBlank String nationality,
            String birthplace
    ) {}
}
