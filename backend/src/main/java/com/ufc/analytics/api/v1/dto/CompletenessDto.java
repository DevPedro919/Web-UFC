package com.ufc.analytics.api.v1.dto;

import java.util.Map;

public record CompletenessDto(String entityType, String publicId, int totalFields, int presentFields, double completenessPct,
                              Map<String, Boolean> fields) {}
