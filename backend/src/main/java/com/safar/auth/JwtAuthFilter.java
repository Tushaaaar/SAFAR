package com.safar.auth;

import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

@Component
public class JwtAuthFilter extends OncePerRequestFilter {

    public static final String ACCESS_TOKEN_COOKIE = "safar_access_token";
    public static final String CSRF_HEADER_NAME = "X-Requested-With";
    public static final String CSRF_HEADER_VALUE = "SAFAR-Web";
    private static final Set<String> SAFE_METHODS = Set.of("GET", "HEAD", "OPTIONS");

    private final JwtService jwtService;
    private final UserStatusCache userStatusCache;
    private final RevokedTokenService revokedTokenService;

    public JwtAuthFilter(JwtService jwtService, UserStatusCache userStatusCache) {
        this(jwtService, userStatusCache, RevokedTokenService.FALLBACK);
    }

    @Autowired
    public JwtAuthFilter(JwtService jwtService,
                         UserStatusCache userStatusCache,
                         ObjectProvider<RevokedTokenService> revokedTokenServiceProvider) {
        this(
                jwtService,
                userStatusCache,
                revokedTokenServiceProvider != null
                        ? revokedTokenServiceProvider.getIfAvailable(() -> RevokedTokenService.FALLBACK)
                        : RevokedTokenService.FALLBACK
        );
    }

    public JwtAuthFilter(JwtService jwtService,
                         UserStatusCache userStatusCache,
                         RevokedTokenService revokedTokenService) {
        this.jwtService = jwtService;
        this.userStatusCache = userStatusCache;
        this.revokedTokenService = revokedTokenService != null ? revokedTokenService : RevokedTokenService.FALLBACK;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        boolean fromCookie = false;
        String rawToken = extractBearerToken(request);
        if (rawToken == null) {
            rawToken = extractCookieToken(request);
            fromCookie = rawToken != null;
        }

        if (rawToken != null && !rawToken.isEmpty()) {
            if (fromCookie && !isSafeMethod(request.getMethod())) {
                String csrf = request.getHeader(CSRF_HEADER_NAME);
                if (!CSRF_HEADER_VALUE.equals(csrf)) {
                    SecurityContextHolder.clearContext();
                    response.setStatus(HttpServletResponse.SC_FORBIDDEN);
                    response.setContentType(MediaType.APPLICATION_JSON_VALUE);
                    response.getWriter().write("{\"status\":403,\"error\":\"FORBIDDEN\",\"message\":\"Missing X-Requested-With CSRF header\"}");
                    return;
                }
            }
            if (revokedTokenService.isRevoked(rawToken)) {
                SecurityContextHolder.clearContext();
                filterChain.doFilter(request, response);
                return;
            }
            try {
                AuthPrincipal principal = jwtService.parseToken(rawToken);
                if (userStatusCache.isUserActiveAndPermitted(principal.userId(), principal.role())) {
                    List<GrantedAuthority> authorities = new ArrayList<>(2);
                    authorities.add(new SimpleGrantedAuthority("ROLE_" + principal.role().name()));
                    if (principal.subRole() != null && !principal.subRole().isBlank()) {
                        authorities.add(new SimpleGrantedAuthority("SUBROLE_" + principal.subRole().toUpperCase()));
                    }
                    UsernamePasswordAuthenticationToken auth =
                            new UsernamePasswordAuthenticationToken(principal, null, authorities);
                    auth.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
                    SecurityContextHolder.getContext().setAuthentication(auth);
                }
            } catch (JwtException | IllegalArgumentException ignored) {
                SecurityContextHolder.clearContext();
            }
        }
        filterChain.doFilter(request, response);
    }

    public static String extractRawToken(HttpServletRequest request) {
        String bearer = extractBearerToken(request);
        return bearer != null ? bearer : extractCookieToken(request);
    }

    private static String extractBearerToken(HttpServletRequest request) {
        String header = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (header != null && header.startsWith("Bearer ")) {
            String t = header.substring(7).trim();
            return t.isEmpty() ? null : t;
        }
        return null;
    }

    private static String extractCookieToken(HttpServletRequest request) {
        Cookie[] cookies = request.getCookies();
        if (cookies == null) {
            return null;
        }
        for (Cookie c : cookies) {
            if (ACCESS_TOKEN_COOKIE.equals(c.getName()) && c.getValue() != null && !c.getValue().isBlank()) {
                return c.getValue().trim();
            }
        }
        return null;
    }

    private static boolean isSafeMethod(String method) {
        return method != null && SAFE_METHODS.contains(method.toUpperCase());
    }
}
