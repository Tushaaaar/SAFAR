package com.safar.common;

import com.safar.auth.LoginRateLimitFilter;
import com.safar.auth.Role;
import com.safar.auth.User;
import com.safar.auth.UserRepository;
import com.safar.auth.UserStatusCache;
import com.safar.incident.IncidentAlertDto;
import com.safar.incident.IncidentBroadcaster;
import com.safar.touristid.TouristProfileRepository;
import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.TransactionCallback;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ClusterScalingSafetyTest {

    @Test
    void advisoryLockSkipsWorkWhenAnotherReplicaHoldsLockAndRunsWhenAcquired() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        TransactionTemplate txTemplate = new TransactionTemplate() {
            @Override
            public <T> T execute(TransactionCallback<T> action) {
                return action.doInTransaction(mock(TransactionStatus.class));
            }
        };
        PostgresClusterLocks locks = new PostgresClusterLocks(jdbc, txTemplate);
        AtomicInteger runs = new AtomicInteger();

        when(jdbc.queryForObject("SELECT pg_try_advisory_xact_lock(?)", Boolean.class, 25002_01L))
                .thenReturn(Boolean.FALSE);
        assertThat(locks.tryRunLocked(25002_01L, runs::incrementAndGet)).isFalse();
        assertThat(runs.get()).isZero();

        when(jdbc.queryForObject("SELECT pg_try_advisory_xact_lock(?)", Boolean.class, 25002_01L))
                .thenReturn(Boolean.TRUE);
        assertThat(locks.tryRunLocked(25002_01L, runs::incrementAndGet)).isTrue();
        assertThat(runs.get()).isEqualTo(1);
    }

    @Test
    void loginRateLimiterAndUserStatusCacheRemainBoundedUnderHighCardinalityFlood() throws Exception {
        LoginRateLimitFilter limiter = new LoginRateLimitFilter("127.0.0.1");
        FilterChain noopChain = (req, res) -> {};

        for (int i = 0; i < 11_500; i++) {
            MockHttpServletRequest req = new MockHttpServletRequest("POST", "/api/auth/login");
            req.setRemoteAddr("198.51." + ((i / 250) % 250) + "." + (i % 250));
            limiter.doFilter(req, new MockHttpServletResponse(), noopChain);
        }
        assertThat(limiter.trackedIpCount()).isLessThanOrEqualTo(LoginRateLimitFilter.MAX_TRACKED_IPS);

        UserRepository userRepo = mock(UserRepository.class);
        TouristProfileRepository profileRepo = mock(TouristProfileRepository.class);
        when(userRepo.findById(any())).thenAnswer(inv -> {
            UUID id = inv.getArgument(0);
            return Optional.of(new User(id, "u", "h", Role.SAFETY, "POLICE", true));
        });
        UserStatusCache cache = new UserStatusCache(userRepo, profileRepo);
        for (int i = 0; i < 11_000; i++) {
            cache.isUserActiveAndPermitted(UUID.randomUUID(), Role.SAFETY);
        }
        assertThat(cache.cachedEntryCount()).isLessThanOrEqualTo(UserStatusCache.MAX_CACHE_ENTRIES);
    }

    @Test
    void incidentBroadcasterForwardsRemoteReplicaNotifyPayloadsAndIgnoresSelfOrigin() {
        SimpMessagingTemplate messaging = mock(SimpMessagingTemplate.class);
        IncidentBroadcaster broadcaster = new IncidentBroadcaster(messaging);

        IncidentAlertDto sample = new IncidentAlertDto(
                UUID.randomUUID(),
                "SOS_POLICE",
                "CRITICAL",
                "OPEN",
                UUID.randomUUID(),
                "SAFAR-2026-0001",
                "Emily Watson",
                null,
                25.5788,
                91.8933,
                null,
                "Emergency test",
                Instant.parse("2026-12-31T12:00:00Z")
        );

        String selfEnvelope = broadcaster.serializeEnvelope(broadcaster.instanceId(), sample);
        broadcaster.handleClusterNotificationJson(selfEnvelope);
        verify(messaging, never()).convertAndSend(eq(IncidentBroadcaster.ALERTS_TOPIC), any(Object.class));

        String remoteEnvelope = broadcaster.serializeEnvelope("remote-replica-uuid", sample);
        broadcaster.handleClusterNotificationJson(remoteEnvelope);
        verify(messaging, times(1)).convertAndSend(eq(IncidentBroadcaster.ALERTS_TOPIC), eq(sample));
    }
}
