package com.ufc.analytics.api.v1.dto;

import com.ufc.analytics.shared.domain.enums.ValenceLevelConfidence;
import java.time.Instant;

public record ValenceDto(
        Integer boxing,
        Integer muayThai,
        Integer wrestling,
        Integer jiuJitsu,
        Integer takedownDefense,
        Integer stamina,
        Integer strikingDefense,
        Integer knockoutPower,
        ValenceLevelConfidence confidence,
        String methodologyVersion,
        String modelVersion,
        Instant calculatedAt,
        String notes,
        boolean aiGenerated
) {}
