package com.ironflow.api.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Fixed-window, per-IP rate limiter for the public /api/auth/** endpoints.
 *
 * The client IP is request.getRemoteAddr(). Behind a reverse proxy, Tomcat's remote-ip
 * handling (server.forward-headers-strategy=native) rewrites it from X-Forwarded-For
 * only when the proxy is trusted, so clients cannot spoof it with their own header.
 *
 * State is in-memory and per instance. Run a shared limiter (gateway / Redis) if you
 * scale the API horizontally.
 */
@Component
public class RateLimitFilter extends OncePerRequestFilter {

    private static final int MAX_AUTH_REQUESTS_PER_MINUTE = 15;
    private static final long WINDOW_SECONDS = 60;
    private static final int CLEANUP_THRESHOLD = 10_000;

    private record Window(long windowStartEpochSec, AtomicInteger count) {}

    private final Map<String, Window> ipWindows = new ConcurrentHashMap<>();

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain) throws ServletException, IOException {

        if (request.getRequestURI().startsWith("/api/auth/")) {
            String clientIp = request.getRemoteAddr();
            long now = Instant.now().getEpochSecond();

            if (ipWindows.size() > CLEANUP_THRESHOLD) {
                ipWindows.entrySet().removeIf(e -> now - e.getValue().windowStartEpochSec() >= WINDOW_SECONDS);
            }

            Window window = ipWindows.compute(clientIp, (ip, existing) -> {
                if (existing == null || now - existing.windowStartEpochSec() >= WINDOW_SECONDS) {
                    return new Window(now, new AtomicInteger(1));
                }
                existing.count().incrementAndGet();
                return existing;
            });

            if (window.count().get() > MAX_AUTH_REQUESTS_PER_MINUTE) {
                response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
                response.setContentType("application/json");
                response.getWriter().write("{\"status\":429,\"error\":\"Too Many Requests\",\"message\":\"Too many auth attempts. Try again in a minute.\"}");
                return;
            }
        }

        filterChain.doFilter(request, response);
    }
}
