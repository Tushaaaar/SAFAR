package com.safar.incident;

import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;

/**
 * Broadcasts incident lifecycle updates and safety alerts over STOMP.
 */
@Component
public class IncidentBroadcaster {

    public static final String TOPIC_INCIDENTS = "/topic/incidents";
    public static final String TOPIC_ALERTS = "/topic/alerts";

    private final SimpMessagingTemplate messagingTemplate;

    public IncidentBroadcaster(SimpMessagingTemplate messagingTemplate) {
        this.messagingTemplate = messagingTemplate;
    }

    public void broadcastIncident(IncidentBroadcastMessage message) {
        messagingTemplate.convertAndSend(TOPIC_INCIDENTS, message);
    }

    public void broadcastAlert(IncidentBroadcastMessage message) {
        messagingTemplate.convertAndSend(TOPIC_ALERTS, message);
    }
}
