package com.safar.auth;

import com.safar.common.ApiErrorWriter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class LoginRateLimitFilter extends OncePerRequestFilter {

    private static final int MAX_REQUESTS_PER_WINDOW = 10;
    private static final long WINDOW_MILLIS = 60_000L;
    private static final int MAX_TRACKED_IPS = 10_000;

    private final ConcurrentHashMap<String, Deque<Long>> attemptsByIp = new ConcurrentHashMap<>();

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        if (!"POST".equalsIgnoreCase(request.getMethod())) {
            return true;
        }
        String path = request.getServletPath();
        if (path == null || path.isEmpty()) {
            path = request.getRequestURI();
        }
        return !"/api/auth/login".equals(path);
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {
        long now = System.currentTimeMillis();
        if (attemptsByIp.size() >= MAX_TRACKED_IPS) {
            pruneStaleBuckets(now);
        }

        String clientIp = extractClientIp(request);
        Deque<Long> bucket = attemptsByIp.computeIfAbsent(clientIp, k -> new ArrayDeque<>());

        boolean allowed;
        synchronized (bucket) {
            while (!bucket.isEmpty() && now - bucket.peekFirst() >= WINDOW_MILLIS) {
                bucket.pollFirst();
            }
            if (bucket.size() >= MAX_REQUESTS_PER_WINDOW) {
                allowed = false;
            } else {
                bucket.addLast(now);
                allowed = true;
            }
        }

        if (!allowed) {
            ApiErrorWriter.write(
                    response,
                    429,
                    "RATE_LIMIT_EXCEEDED",
                    "Too many login attempts from this IP. Try again in 60 seconds."
            );
            return;
        }

        filterChain.doFilter(request, response);
    }

    private void pruneStaleBuckets(long now) {
        attemptsByIp.forEach((ip, deque) -> {
            synchronized (deque) {
                while (!deque.isEmpty() && now - deque.peekFirst() >= WINDOW_MILLIS) {
                    deque.pollFirst();
                }
                if (deque.isEmpty()) {
                    attemptsByIp.remove(ip, deque);
                }
            }
        });
    }

    private String extractClientIp(HttpServletRequest request) {
        String xff = request.getHeader("X-Forwarded-For");
        if (xff != null && !xff.isBlank()) {
            int comma = xff.indexOf(',');
            String first = (comma >= 0 ? xff.substring(0, comma) : xff).trim();
            if (!first.isEmpty()) {
                return first;
            }
        }
        String remote = request.getRemoteAddr();
        return (remote != null && !remote.isBlank()) ? remote : "unknown";
    }
}
