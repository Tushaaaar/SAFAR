package com.safar.config;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.messaging.simp.config.ChannelRegistration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;

import java.util.Arrays;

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
        registry.addEndpoint("/ws")
                .setAllowedOriginPatterns(allowedOriginPatterns);

        registry.addEndpoint("/ws-sockjs")
                .setAllowedOriginPatterns(allowedOriginPatterns)
                .withSockJS();
    }
}
