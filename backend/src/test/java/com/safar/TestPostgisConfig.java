package com.safar;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.testcontainers.DockerClientFactory;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

import java.net.InetSocketAddress;
import java.net.Socket;

@TestConfiguration(proxyBeanMethods = false)
public class TestPostgisConfig {

    private static volatile PostgreSQLContainer sharedContainer;

    @Bean
    @ServiceConnection
    @ConditionalOnProperty(name = "safar.test.use-existing-db", havingValue = "false", matchIfMissing = true)
    PostgreSQLContainer postgisContainer() {
        if (sharedContainer == null) {
            synchronized (TestPostgisConfig.class) {
                if (sharedContainer == null) {
                    PostgreSQLContainer container = new PostgreSQLContainer(
                            DockerImageName.parse("imresamu/postgis:18-3.6-bookworm")
                                    .asCompatibleSubstituteFor("postgres")
                    );
                    container.start();
                    sharedContainer = container;
                }
            }
        }
        return sharedContainer;
    }

    public static boolean isPostgresOrDockerAvailable() {
        if ("true".equalsIgnoreCase(System.getenv("SAFAR_TEST_USE_EXISTING_DB")) || isLocalPostgresListening()) {
            return true;
        }
        try {
            return DockerClientFactory.instance().isDockerAvailable();
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static boolean isLocalPostgresListening() {
        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress("127.0.0.1", 5432), 250);
            return true;
        } catch (Exception ignored) {
            return false;
        }
    }
}
