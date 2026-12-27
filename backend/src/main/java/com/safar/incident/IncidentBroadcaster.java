package com.safar.incident;

import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;

@Component
public class IncidentBroadcaster {

    public static final String ALERTS_TOPIC = "/topic/safety/alerts";

    private final SimpMessagingTemplate messagingTemplate;

    public IncidentBroadcaster(SimpMessagingTemplate messagingTemplate) {
        this.messagingTemplate = messagingTemplate;
    }

    public void broadcast(IncidentAlertDto alert) {
        messagingTemplate.convertAndSend(ALERTS_TOPIC, alert);
    }
}
