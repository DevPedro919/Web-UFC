package com.ufc.analytics.api.v1.dto;

import java.time.Instant;
import java.util.List;

public record ApiResponse<T>(
        T data,
        Meta meta
) {
    public static <T> ApiResponse<T> of(T data) {
        return new ApiResponse<>(data, null);
    }

    public static <T> ApiResponse<T> of(T data, Meta meta) {
        return new ApiResponse<>(data, meta);
    }

    public record Meta(int page, int size, long totalElements, int totalPages) {}

    public record ProvenanceDto(String sourceName, String sourceUrl, Instant collectedAt, Instant validatedAt) {}
}
