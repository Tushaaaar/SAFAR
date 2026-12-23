package com.safar.auth;

import com.safar.common.ApiErrorWriter;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

@Component
public class JwtAuthFilter extends OncePerRequestFilter {

    private final JwtService jwtService;
    private final UserStatusCache userStatusCache;

    public JwtAuthFilter(JwtService jwtService, UserStatusCache userStatusCache) {
        this.jwtService = jwtService;
        this.userStatusCache = userStatusCache;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {
        String authHeader = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            filterChain.doFilter(request, response);
            return;
        }

        String token = authHeader.substring(7).trim();
        if (token.isEmpty()) {
            SecurityContextHolder.clearContext();
            ApiErrorWriter.write(response, HttpServletResponse.SC_UNAUTHORIZED, "INVALID_TOKEN", "Bearer token is empty");
            return;
        }

        AuthPrincipal principal;
        try {
            principal = jwtService.parseToken(token);
        } catch (JwtException | IllegalArgumentException ex) {
            SecurityContextHolder.clearContext();
            ApiErrorWriter.write(response, HttpServletResponse.SC_UNAUTHORIZED, "INVALID_TOKEN", "Invalid or expired JWT");
            return;
        }

        if (!userStatusCache.isAccessAllowed(principal.userId())) {
            SecurityContextHolder.clearContext();
            ApiErrorWriter.write(response, HttpServletResponse.SC_UNAUTHORIZED, "ACCOUNT_REVOKED", "Account is inactive or Digital ID is revoked/lost");
            return;
        }

        List<GrantedAuthority> authorities = new ArrayList<>(2);
        authorities.add(new SimpleGrantedAuthority("ROLE_" + principal.role().name()));
        if (principal.subRole() != null && !principal.subRole().isBlank()) {
            authorities.add(new SimpleGrantedAuthority("SUBROLE_" + principal.subRole()));
        }

        UsernamePasswordAuthenticationToken authentication =
                new UsernamePasswordAuthenticationToken(principal, null, authorities);
        SecurityContextHolder.getContext().setAuthentication(authentication);

        filterChain.doFilter(request, response);
    }
}
