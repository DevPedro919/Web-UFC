package com.ufc.analytics.api.v1.support;

import java.util.Set;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

/**
 * Standardized pagination and sorting helper (API-34).
 * Validates requested sort properties against an explicit allow-list per resource.
 */
public final class SortUtils {
    public static final int MAX_PAGE_SIZE = 100;

    private SortUtils() {}

    public static Pageable buildPageable(int page,
                                         int size,
                                         String sortBy,
                                         String direction,
                                         String defaultSort,
                                         Sort.Direction defaultDirection,
                                         Set<String> allowedFields) {
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);

        String field = (sortBy == null || sortBy.isBlank()) ? defaultSort : sortBy.trim();
        if (!allowedFields.contains(field)) {
            throw new IllegalArgumentException(
                    "Campo de ordenação inválido: '" + field + "'. Valores permitidos: " + String.join(", ", allowedFields));
        }

        Sort.Direction dir = defaultDirection;
        if (direction != null && !direction.isBlank()) {
            String normalized = direction.trim().toLowerCase();
            if ("asc".equals(normalized)) {
                dir = Sort.Direction.ASC;
            } else if ("desc".equals(normalized)) {
                dir = Sort.Direction.DESC;
            } else {
                throw new IllegalArgumentException("Direção de ordenação inválida: '" + direction + "'. Use 'asc' ou 'desc'.");
            }
        }

        Sort.Order primary = new Sort.Order(dir, field).nullsLast();
        Sort sort = field.equals("id")
                ? Sort.by(primary)
                : Sort.by(primary, Sort.Order.asc("id"));
        return PageRequest.of(safePage, safeSize, sort);
    }
}
