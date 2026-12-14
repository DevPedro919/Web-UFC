package com.ufc.analytics.api.v1.dto;

public record MergeAthletesRequest(String targetPublicId, String sourcePublicId, String actor, String reason) {}
