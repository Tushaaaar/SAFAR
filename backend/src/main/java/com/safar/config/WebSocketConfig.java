package com.safar.config;

import com.safar.auth.JwtAuthFilter;
import com.safar.auth.StompJwtChannelInterceptor;
import jakarta.servlet.http.Cookie;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.http.server.ServletServerHttpRequest;
import org.springframework.messaging.simp.config.ChannelRegistration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;
import org.springframework.web.socket.server.HandshakeInterceptor;

import java.util.Arrays;
import java.util.Map;

@Configuration
@EnableWebSocketMessageBroker
public class WebSocketConfig implements WebSocketMessageBrokerConfigurer {

    private final String[] allowedOriginPatterns;
    private final ObjectProvider<ChannelInterceptor> stompChannelInterceptors;

    public WebSocketConfig(
            @Value("${safar.cors.allowed-origin-patterns:http://localhost:5173,http://127.0.0.1:5173,http://192.168.*.*:5173,https://*.trycloudflare.com}") String allowedOriginPatternsCsv,
            ObjectProvider<ChannelInterceptor> stompChannelInterceptors
    ) {
        this.allowedOriginPatterns = Arrays.stream(allowedOriginPatternsCsv.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .toArray(String[]::new);
        this.stompChannelInterceptors = stompChannelInterceptors;
    }

    @Override
    public void configureClientInboundChannel(ChannelRegistration registration) {
        stompChannelInterceptors.orderedStream().forEach(registration::interceptors);
    }

    @Override
    public void configureMessageBroker(MessageBrokerRegistry registry) {
        registry.enableSimpleBroker("/topic");
        registry.setApplicationDestinationPrefixes("/app");
    }

    @Override
    public void registerStompEndpoints(StompEndpointRegistry registry) {
        HandshakeInterceptor cookieHandshake = new CookieJwtHandshakeInterceptor();
        registry.addEndpoint("/ws")
                .addInterceptors(cookieHandshake)
                .setAllowedOriginPatterns(allowedOriginPatterns);

        registry.addEndpoint("/ws-sockjs")
                .addInterceptors(cookieHandshake)
                .setAllowedOriginPatterns(allowedOriginPatterns)
                .withSockJS();
    }

    private static final class CookieJwtHandshakeInterceptor implements HandshakeInterceptor {
        @Override
        public boolean beforeHandshake(ServerHttpRequest request,
                                       ServerHttpResponse response,
                                       WebSocketHandler wsHandler,
                                       Map<String, Object> attributes) {
            if (request instanceof ServletServerHttpRequest servletReq) {
                Cookie[] cookies = servletReq.getServletRequest().getCookies();
                if (cookies != null) {
                    for (Cookie c : cookies) {
                        if (JwtAuthFilter.ACCESS_TOKEN_COOKIE.equals(c.getName())
                                && c.getValue() != null
                                && !c.getValue().isBlank()) {
                            attributes.put(StompJwtChannelInterceptor.SESSION_COOKIE_TOKEN_ATTR, c.getValue().trim());
                            break;
                        }
                    }
                }
            }
            return true;
        }

        @Override
        public void afterHandshake(ServerHttpRequest request,
                                   ServerHttpResponse response,
                                   WebSocketHandler wsHandler,
                                   Exception exception) {
        }
    }
}
