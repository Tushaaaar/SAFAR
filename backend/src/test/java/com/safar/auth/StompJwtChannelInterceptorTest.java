package com.safar.auth;

import org.junit.jupiter.api.Test;
import org.springframework.messaging.Message;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.time.Instant;
import java.util.Arrays;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

class StompJwtChannelInterceptorTest {

    private final StompJwtChannelInterceptor interceptor =
            new StompJwtChannelInterceptor(mock(JwtService.class), mock(UserStatusCache.class));

    private static Message<byte[]> subscribe(String destination, String... authorities) {
        StompHeaderAccessor acc = StompHeaderAccessor.create(StompCommand.SUBSCRIBE);
        acc.setDestination(destination);
        if (authorities.length > 0) {
            acc.setUser(new UsernamePasswordAuthenticationToken(
                    "u",
                    null,
                    Arrays.stream(authorities).map(SimpleGrantedAuthority::new).toList()
            ));
        }
        acc.setLeaveMutable(true);
        return MessageBuilder.createMessage(new byte[0], acc.getMessageHeaders());
    }

    @Test
    void policeMaySubscribeToSafetyAlerts() {
        assertThatCode(() -> interceptor.preSend(subscribe("/topic/safety/alerts", "ROLE_SAFETY", "SUBROLE_POLICE"), null))
                .doesNotThrowAnyException();
    }

    @Test
    void touristCannotSubscribeToSafetyAlerts() {
        assertThatThrownBy(() -> interceptor.preSend(subscribe("/topic/safety/alerts", "ROLE_TOURIST"), null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Police");
    }

    @Test
    void boothOfficerCannotSubscribeToSafetyAlerts() {
        assertThatThrownBy(() -> interceptor.preSend(subscribe("/topic/safety/alerts", "ROLE_SAFETY", "SUBROLE_BOOTH"), null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void anonymousSubscribeIsRejected() {
        assertThatThrownBy(() -> interceptor.preSend(subscribe("/topic/safety/alerts"), null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectsRevokedJwtOnStompConnect() {
        JwtService jwtService = new JwtService("unit-test-jwt-secret-at-least-32-bytes-long!!", 8);
        UserStatusCache statusCache = mock(UserStatusCache.class);
        RevokedTokenService revokedTokens = new RevokedTokenService();
        StompJwtChannelInterceptor guarded = new StompJwtChannelInterceptor(jwtService, statusCache, revokedTokens);

        User police = new User(UUID.randomUUID(), "police1", "hash", Role.SAFETY, "POLICE", true);
        String jwt = jwtService.issueToken(police).token();
        revokedTokens.revokeToken(jwt, Instant.now().plusSeconds(3600));

        StompHeaderAccessor acc = StompHeaderAccessor.create(StompCommand.CONNECT);
        acc.setNativeHeader("Authorization", "Bearer " + jwt);
        acc.setLeaveMutable(true);
        Message<byte[]> connectMsg = MessageBuilder.createMessage(new byte[0], acc.getMessageHeaders());

        assertThatThrownBy(() -> guarded.preSend(connectMsg, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("revoked");
    }
}
