package org.finnexplorer.saasreview.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Limits how often one address can call the endpoints that cost the most or invite guessing.
 *
 * <p>Counts live in memory, so each server instance counts on its own and a restart clears them.
 */
@Component
public class RateLimitFilter extends OncePerRequestFilter {

    private record Limit(int requests, Duration window) {}

    private record Window(Instant endsAt, int count) {}

    private static final Map<String, Limit> LIMITS =
            Map.of(
                    "/auth/register", new Limit(10, Duration.ofHours(1)),
                    "/auth/login", new Limit(20, Duration.ofMinutes(15)),
                    "/receipts", new Limit(20, Duration.ofHours(1)));

    private final Map<String, Window> windows = new ConcurrentHashMap<>();

    @Override
    protected void doFilterInternal(
            HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        Limit limit = LIMITS.get(request.getRequestURI());
        if (limit != null && request.getMethod().equals("POST") && isOver(request, limit)) {
            response.setStatus(429);
            return;
        }
        filterChain.doFilter(request, response);
    }

    private boolean isOver(HttpServletRequest request, Limit limit) {
        Instant now = Instant.now();
        // Drop finished windows now and then, so the map cannot grow forever.
        if (windows.size() > 10_000) {
            windows.values().removeIf(window -> window.endsAt().isBefore(now));
        }
        Window window =
                windows.compute(
                        request.getRequestURI() + " " + clientAddress(request),
                        (key, old) ->
                                old == null || old.endsAt().isBefore(now)
                                        ? new Window(now.plus(limit.window()), 1)
                                        : new Window(old.endsAt(), old.count() + 1));
        return window.count() > limit.requests();
    }

    // Cloud Run adds the caller's address as the last entry. Earlier entries can be faked.
    private String clientAddress(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded == null) {
            return request.getRemoteAddr();
        }
        return forwarded.substring(forwarded.lastIndexOf(',') + 1).trim();
    }
}
