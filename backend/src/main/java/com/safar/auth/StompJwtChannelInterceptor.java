package com.safar.auth;

import io.jsonwebtoken.JwtException;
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

@Component
public class StompJwtChannelInterceptor implements ChannelInterceptor {

    private final JwtService jwtService;
    private final UserStatusCache userStatusCache;

    public StompJwtChannelInterceptor(JwtService jwtService, UserStatusCache userStatusCache) {
        this.jwtService = jwtService;
        this.userStatusCache = userStatusCache;
    }

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        StompHeaderAccessor accessor = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
        if (accessor != null && StompCommand.CONNECT.equals(accessor.getCommand())) {
            String rawHeader = accessor.getFirstNativeHeader("Authorization");
            if (rawHeader == null || rawHeader.isBlank()) {
                rawHeader = accessor.getFirstNativeHeader("authorization");
            }
            if (rawHeader == null || !rawHeader.startsWith("Bearer ")) {
                throw new IllegalArgumentException("Missing Bearer JWT on STOMP CONNECT");
            }
            String token = rawHeader.substring(7).trim();
            if (token.isEmpty()) {
                throw new IllegalArgumentException("Empty Bearer JWT on STOMP CONNECT");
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
        return message;
    }
}
