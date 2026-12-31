package com.safar.auth;

import io.jsonwebtoken.JwtException;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Component
public class StompJwtChannelInterceptor implements ChannelInterceptor {

    public static final String SESSION_COOKIE_TOKEN_ATTR = "safarCookieJwt";

    private final JwtService jwtService;
    private final UserStatusCache userStatusCache;
    private final RevokedTokenService revokedTokenService;

    public StompJwtChannelInterceptor(JwtService jwtService, UserStatusCache userStatusCache) {
        this(jwtService, userStatusCache, RevokedTokenService.FALLBACK);
    }

    @Autowired
    public StompJwtChannelInterceptor(JwtService jwtService,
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

    public StompJwtChannelInterceptor(JwtService jwtService,
                                      UserStatusCache userStatusCache,
                                      RevokedTokenService revokedTokenService) {
        this.jwtService = jwtService;
        this.userStatusCache = userStatusCache;
        this.revokedTokenService = revokedTokenService != null ? revokedTokenService : RevokedTokenService.FALLBACK;
    }

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        StompHeaderAccessor accessor = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
        if (accessor != null && StompCommand.CONNECT.equals(accessor.getCommand())) {
            String token = resolveConnectToken(accessor);
            if (token == null || token.isEmpty()) {
                throw new IllegalArgumentException("Missing Bearer JWT on STOMP CONNECT");
            }
            if (revokedTokenService.isRevoked(token)) {
                throw new IllegalArgumentException("STOMP JWT has been revoked");
            }
            final AuthPrincipal principal;
            try {
                principal = jwtService.parseToken(token);
            } catch (JwtException | IllegalArgumentException ex) {
                throw new IllegalArgumentException("Invalid STOMP JWT", ex);
            }
            if (!userStatusCache.isUserActiveAndPermitted(principal.userId(), principal.role())) {
                throw new IllegalArgumentException("Account or Digital Tourist ID is not active");
            }
            List<GrantedAuthority> authorities = new ArrayList<>(2);
            authorities.add(new SimpleGrantedAuthority("ROLE_" + principal.role().name()));
            if (principal.subRole() != null && !principal.subRole().isBlank()) {
                authorities.add(new SimpleGrantedAuthority("SUBROLE_" + principal.subRole().toUpperCase()));
            }
            accessor.setUser(new UsernamePasswordAuthenticationToken(principal, null, authorities));
        }

        if (accessor != null && StompCommand.SUBSCRIBE.equals(accessor.getCommand())) {
            String destination = accessor.getDestination();
            if (destination != null && destination.startsWith("/topic/safety/")) {
                boolean isPolice = accessor.getUser() instanceof UsernamePasswordAuthenticationToken auth
                        && auth.getAuthorities().stream().anyMatch(a -> "SUBROLE_POLICE".equals(a.getAuthority()));
                if (!isPolice) {
                    throw new IllegalArgumentException("Subscription to " + destination + " requires Police sub-role");
                }
            }
        }
        return message;
    }

    private static String resolveConnectToken(StompHeaderAccessor accessor) {
        String rawHeader = accessor.getFirstNativeHeader("Authorization");
        if (rawHeader == null || rawHeader.isBlank()) {
            rawHeader = accessor.getFirstNativeHeader("authorization");
        }
        if (rawHeader != null && rawHeader.startsWith("Bearer ")) {
            return rawHeader.substring(7).trim();
        }
        Map<String, Object> attrs = accessor.getSessionAttributes();
        if (attrs != null && attrs.get(SESSION_COOKIE_TOKEN_ATTR) instanceof String cookieJwt && !cookieJwt.isBlank()) {
            return cookieJwt.trim();
        }
        return null;
    }
}
