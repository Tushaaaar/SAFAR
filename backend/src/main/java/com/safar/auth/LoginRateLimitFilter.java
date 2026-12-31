package com.safar.auth;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.Deque;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedDeque;
import java.util.stream.Collectors;

@Component
public class LoginRateLimitFilter extends OncePerRequestFilter {

    public static final int MAX_TRACKED_IPS = 10_000;
    private static final int MAX_ATTEMPTS_PER_WINDOW = 10;
    private static final long WINDOW_MILLIS = Duration.ofMinutes(1).toMillis();

    private final Set<String> trustedProxies;
    private final JdbcTemplate jdbcTemplate;
    private final Map<String, Deque<Long>> attemptsByIp = new ConcurrentHashMap<>();

    public LoginRateLimitFilter(String trustedProxiesCsv) {
        this(trustedProxiesCsv, (JdbcTemplate) null);
    }

    @Autowired
    public LoginRateLimitFilter(
            @Value("${safar.security.trusted-proxies:127.0.0.1,::1}") String trustedProxiesCsv,
            ObjectProvider<JdbcTemplate> jdbcTemplateProvider
    ) {
        this(trustedProxiesCsv, jdbcTemplateProvider != null ? jdbcTemplateProvider.getIfAvailable() : null);
    }

    public LoginRateLimitFilter(String trustedProxiesCsv, JdbcTemplate jdbcTemplate) {
        this.trustedProxies = Arrays.stream((trustedProxiesCsv != null ? trustedProxiesCsv : "").split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .collect(Collectors.toUnmodifiableSet());
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !("POST".equalsIgnoreCase(request.getMethod())
                && "/api/auth/login".equals(request.getRequestURI()));
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        String clientIp = resolveClientIp(request);
        if (isRateLimited(clientIp)) {
            response.setStatus(429);
            response.setHeader("Retry-After", "60");
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            response.getWriter().write("{\"status\":429,\"error\":\"TOO_MANY_REQUESTS\",\"message\":\"Too many login attempts. Please wait 60 seconds.\"}");
            return;
        }
        filterChain.doFilter(request, response);
    }

    private boolean isRateLimited(String clientIp) {
        if (jdbcTemplate != null) {
            try {
                Timestamp cutoffTs = Timestamp.from(Instant.now().minusMillis(WINDOW_MILLIS));
                Integer count = jdbcTemplate.queryForObject(
                        """
                        INSERT INTO login_rate_limits (ip_key, window_started_at, attempt_count)
                        VALUES (?, now(), 1)
                        ON CONFLICT (ip_key) DO UPDATE
                        SET attempt_count = CASE
                                WHEN login_rate_limits.window_started_at < ? THEN 1
                                ELSE login_rate_limits.attempt_count + 1
                            END,
                            window_started_at = CASE
                                WHEN login_rate_limits.window_started_at < ? THEN now()
                                ELSE login_rate_limits.window_started_at
                            END
                        RETURNING attempt_count
                        """,
                        Integer.class,
                        clientIp,
                        cutoffTs,
                        cutoffTs
                );
                if (count != null) {
                    return count > MAX_ATTEMPTS_PER_WINDOW;
                }
            } catch (RuntimeException ignored) {
                // Fallback to bounded local map when slice/unit test has no login_rate_limits table
            }
        }

        long now = System.currentTimeMillis();
        long cutoff = now - WINDOW_MILLIS;
        evictIfOverCapacity(cutoff);

        Deque<Long> bucket = attemptsByIp.computeIfAbsent(clientIp, k -> new ConcurrentLinkedDeque<>());
        synchronized (bucket) {
            while (!bucket.isEmpty() && bucket.peekFirst() < cutoff) {
                bucket.pollFirst();
            }
            if (bucket.size() >= MAX_ATTEMPTS_PER_WINDOW) {
                return true;
            }
            bucket.addLast(now);
            return false;
        }
    }

    private void evictIfOverCapacity(long cutoff) {
        if (attemptsByIp.size() < MAX_TRACKED_IPS) {
            return;
        }
        attemptsByIp.entrySet().removeIf(entry -> {
            Deque<Long> q = entry.getValue();
            Long last = q.peekLast();
            return last == null || last < cutoff;
        });
        if (attemptsByIp.size() >= MAX_TRACKED_IPS) {
            var it = attemptsByIp.keySet().iterator();
            if (it.hasNext()) {
                attemptsByIp.remove(it.next());
            }
        }
    }

    public int trackedIpCount() {
        return attemptsByIp.size();
    }

    public void resetAll() {
        attemptsByIp.clear();
        if (jdbcTemplate != null) {
            try {
                jdbcTemplate.update("DELETE FROM login_rate_limits");
            } catch (RuntimeException ignored) {
            }
        }
    }

    String resolveClientIp(HttpServletRequest request) {
        String remoteAddr = request.getRemoteAddr() != null ? request.getRemoteAddr().trim() : "unknown";
        if (trustedProxies.contains(remoteAddr)) {
            String xff = request.getHeader("X-Forwarded-For");
            if (xff != null && !xff.isBlank()) {
                String first = xff.split(",")[0].trim();
                if (!first.isEmpty()) {
                    return first;
                }
            }
        }
        return remoteAddr;
    }
}
