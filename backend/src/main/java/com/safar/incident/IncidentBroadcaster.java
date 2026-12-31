package com.safar.incident;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

import javax.sql.DataSource;
import java.lang.reflect.Method;
import java.sql.Connection;
import java.sql.Statement;
import java.util.UUID;

@Component
public class IncidentBroadcaster {

    public static final String ALERTS_TOPIC = "/topic/safety/alerts";
    private static final String PG_CHANNEL = "safar_safety_alerts";
    private static final Logger log = LoggerFactory.getLogger(IncidentBroadcaster.class);

    public record ClusterAlertEnvelope(String origin, IncidentAlertDto alert) {
    }

    private final SimpMessagingTemplate messagingTemplate;
    private final JdbcTemplate jdbcTemplate;
    private final DataSource dataSource;
    private final JsonMapper jsonMapper = JsonMapper.builder().build();
    private final String instanceId = UUID.randomUUID().toString();
    private volatile boolean running;
    private Thread listenerThread;

    public IncidentBroadcaster(SimpMessagingTemplate messagingTemplate) {
        this(messagingTemplate, (JdbcTemplate) null, (DataSource) null);
    }

    @Autowired
    public IncidentBroadcaster(SimpMessagingTemplate messagingTemplate,
                               ObjectProvider<JdbcTemplate> jdbcProvider,
                               ObjectProvider<DataSource> dataSourceProvider) {
        this(
                messagingTemplate,
                jdbcProvider != null ? jdbcProvider.getIfAvailable() : null,
                dataSourceProvider != null ? dataSourceProvider.getIfAvailable() : null
        );
    }

    public IncidentBroadcaster(SimpMessagingTemplate messagingTemplate,
                               JdbcTemplate jdbcTemplate,
                               DataSource dataSource) {
        this.messagingTemplate = messagingTemplate;
        this.jdbcTemplate = jdbcTemplate;
        this.dataSource = dataSource;
    }

    @PostConstruct
    void startPostgresNotifyListener() {
        if (dataSource == null) {
            return;
        }
        this.running = true;
        this.listenerThread = Thread.ofVirtual()
                .name("safar-pg-alert-listener")
                .start(this::listenLoop);
    }

    @PreDestroy
    void stopPostgresNotifyListener() {
        this.running = false;
        if (this.listenerThread != null) {
            this.listenerThread.interrupt();
        }
    }

    public String instanceId() {
        return instanceId;
    }

    public void broadcast(IncidentAlertDto alert) {
        messagingTemplate.convertAndSend(ALERTS_TOPIC, alert);
        if (jdbcTemplate != null) {
            try {
                String envelope = serializeEnvelope(instanceId, alert);
                jdbcTemplate.queryForObject("SELECT pg_notify(?, ?)", Void.class, PG_CHANNEL, envelope);
            } catch (RuntimeException ignored) {
                // Local STOMP delivery succeeded; non-PG test mocks ignore pg_notify
            }
        }
    }

    public String serializeEnvelope(String originId, IncidentAlertDto alert) {
        return jsonMapper.writeValueAsString(new ClusterAlertEnvelope(originId, alert));
    }

    public void handleClusterNotificationJson(String payloadJson) {
        if (payloadJson == null || payloadJson.isBlank()) {
            return;
        }
        try {
            ClusterAlertEnvelope env = jsonMapper.readValue(payloadJson, ClusterAlertEnvelope.class);
            if (env != null && env.alert() != null && !instanceId.equals(env.origin())) {
                messagingTemplate.convertAndSend(ALERTS_TOPIC, env.alert());
            }
        } catch (RuntimeException ex) {
            log.debug("Ignored malformed cluster notification payload: {}", ex.getMessage());
        }
    }

    private void listenLoop() {
        final Class<?> pgConnClass;
        final Method getNotificationsMethod;
        final Method getParameterMethod;
        try {
            pgConnClass = Class.forName("org.postgresql.PGConnection");
            Class<?> pgNotifClass = Class.forName("org.postgresql.PGNotification");
            getNotificationsMethod = pgConnClass.getMethod("getNotifications", int.class);
            getParameterMethod = pgNotifClass.getMethod("getParameter");
        } catch (ReflectiveOperationException ex) {
            return;
        }

        while (running && !Thread.currentThread().isInterrupted()) {
            try (Connection conn = dataSource.getConnection()) {
                if (!conn.isWrapperFor(pgConnClass)) {
                    return;
                }
                Object pgConn = conn.unwrap(pgConnClass);
                try (Statement stmt = conn.createStatement()) {
                    stmt.execute("LISTEN " + PG_CHANNEL);
                }
                while (running && !Thread.currentThread().isInterrupted()) {
                    Object[] notifications = (Object[]) getNotificationsMethod.invoke(pgConn, 2500);
                    if (notifications != null) {
                        for (Object n : notifications) {
                            String param = (String) getParameterMethod.invoke(n);
                            handleClusterNotificationJson(param);
                        }
                    }
                }
            } catch (Exception ex) {
                if (!running || Thread.currentThread().isInterrupted()) {
                    return;
                }
                try {
                    Thread.sleep(3000L);
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    return;
                }
            }
        }
    }
}
