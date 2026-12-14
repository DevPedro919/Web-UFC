package com.ufc.analytics.api.v1.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import java.util.List;

public record PhotoIngestRequest(
        @NotBlank String source,
        @NotEmpty @Valid List<PhotoRow> photos
) {
    public record PhotoRow(
            @NotBlank String athletePublicId,
            @NotBlank String photoUrl,
            @NotBlank String photoLicense
    ) {}
}
