package com.ufc.analytics.api.v1.dto;

import com.ufc.analytics.shared.domain.enums.AthleteStatus;
import java.util.List;

public record AthleteIngestRequest(
        String source,
        List<Row> athletes
) {
    public record Row(
            String name,
            String nickname,
            String nationality,
            String division,
            String stance,
            AthleteStatus status,
            String sourceUrl
    ) {}
}
