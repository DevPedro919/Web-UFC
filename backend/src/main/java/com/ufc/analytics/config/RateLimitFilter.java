package com.ufc.analytics.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Lightweight sliding-window rate limiter per client IP (API-36).
 */
@Component
public class RateLimitFilter extends OncePerRequestFilter {
    private final boolean enabled;
    private final int maxRequestsPerMinute;
    private final Map<String, Window> windows = new ConcurrentHashMap<>();

    public RateLimitFilter(@Value("${app.rate-limit.enabled:true}") boolean enabled,
                           @Value("${app.rate-limit.requests-per-minute:600}") int maxRequestsPerMinute) {
        this.enabled = enabled;
        this.maxRequestsPerMinute = Math.max(10, maxRequestsPerMinute);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        if (!enabled || !request.getRequestURI().startsWith("/api/")) {
            filterChain.doFilter(request, response);
            return;
        }

        String clientKey = request.getRemoteAddr();
        long currentMinute = Instant.now().getEpochSecond() / 60;
        Window w = windows.compute(clientKey, (k, existing) -> {
            if (existing == null || existing.minute != currentMinute) {
                return new Window(currentMinute);
            }
            return existing;
        });

        int count = w.counter.incrementAndGet();
        response.setHeader("X-RateLimit-Limit", String.valueOf(maxRequestsPerMinute));
        response.setHeader("X-RateLimit-Remaining", String.valueOf(Math.max(0, maxRequestsPerMinute - count)));

        if (count > maxRequestsPerMinute) {
            response.setStatus(429);
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            response.getWriter().write(String.format(
                    "{\"timestamp\":\"%s\",\"status\":429,\"error\":\"Too Many Requests\",\"message\":\"Limite de requisições por minuto atingido.\",\"path\":\"%s\",\"details\":[]}",
                    Instant.now(), request.getRequestURI()));
            return;
        }

        filterChain.doFilter(request, response);
    }

    private static final class Window {
        final long minute;
        final AtomicInteger counter = new AtomicInteger(0);
        Window(long minute) { this.minute = minute; }
    }
}
