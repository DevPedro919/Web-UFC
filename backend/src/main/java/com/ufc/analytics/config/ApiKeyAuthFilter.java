package com.ufc.analytics.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.Instant;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Optional API Key role guard (READ / WRITE / ADMIN) for multi-module deployments (API-35).
 * Disabled by default in local dev; enable via app.security.api-key.enabled=true.
 */
@Component
public class ApiKeyAuthFilter extends OncePerRequestFilter {
    private final boolean enabled;
    private final String readKey;
    private final String writeKey;
    private final String adminKey;

    public ApiKeyAuthFilter(@Value("${app.security.api-key.enabled:false}") boolean enabled,
                            @Value("${app.security.api-key.read:}") String readKey,
                            @Value("${app.security.api-key.write:}") String writeKey,
                            @Value("${app.security.api-key.admin:}") String adminKey) {
        this.enabled = enabled;
        this.readKey = readKey;
        this.writeKey = writeKey;
        this.adminKey = adminKey;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        String uri = request.getRequestURI();
        if (!enabled || !uri.startsWith("/api/v1/")) {
            filterChain.doFilter(request, response);
            return;
        }

        String key = request.getHeader("X-API-Key");
        boolean isAdmin = !adminKey.isBlank() && adminKey.equals(key);
        boolean isWrite = isAdmin || (!writeKey.isBlank() && writeKey.equals(key));
        boolean isRead = isWrite || (!readKey.isBlank() && readKey.equals(key));

        boolean adminRoute = uri.startsWith("/api/v1/ingestion")
                || uri.startsWith("/api/v1/quality/conflicts")
                || uri.startsWith("/api/v1/quality/athletes/merge")
                || uri.startsWith("/api/v1/ops/backup")
                || uri.endsWith("/corrections");
        boolean writeMethod = !"GET".equalsIgnoreCase(request.getMethod())
                && !"HEAD".equalsIgnoreCase(request.getMethod())
                && !"OPTIONS".equalsIgnoreCase(request.getMethod());

        if ((adminRoute && !isAdmin) || (writeMethod && !isWrite) || !isRead) {
            response.setStatus(401);
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            response.getWriter().write(String.format(
                    "{\"timestamp\":\"%s\",\"status\":401,\"error\":\"Unauthorized\",\"message\":\"Chave de API ausente ou sem permissão.\",\"path\":\"%s\",\"details\":[]}",
                    Instant.now(), uri));
            return;
        }

        filterChain.doFilter(request, response);
    }
}
