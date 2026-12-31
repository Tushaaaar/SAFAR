package com.safar.touristid;

import com.safar.blockchain.BlockchainIdService;
import com.safar.common.PostgresClusterLocks;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class ChainOutboxWorker {

    private static final Logger log = LoggerFactory.getLogger(ChainOutboxWorker.class);
    private static final long ADVISORY_LOCK_KEY = 25002_02L;
    private static final int MAX_RETRIES = 5;
    private static final int MAX_RETRY_TRACKING = 10_000;

    private record RetryState(int attempts, Instant nextAttemptAt) {
    }

    private final TouristProfileRepository touristProfileRepository;
    private final BlockchainIdService blockchainIdService;
    private final PostgresClusterLocks clusterLocks;
    private final Map<UUID, RetryState> retryStates = new ConcurrentHashMap<>();

    public ChainOutboxWorker(TouristProfileRepository touristProfileRepository,
                             BlockchainIdService blockchainIdService) {
        this(touristProfileRepository, blockchainIdService, new PostgresClusterLocks());
    }

    @Autowired
    public ChainOutboxWorker(TouristProfileRepository touristProfileRepository,
                             BlockchainIdService blockchainIdService,
                             ObjectProvider<PostgresClusterLocks> clusterLocksProvider) {
        this(
                touristProfileRepository,
                blockchainIdService,
                clusterLocksProvider != null
                        ? clusterLocksProvider.getIfAvailable(PostgresClusterLocks::new)
                        : new PostgresClusterLocks()
        );
    }

    public ChainOutboxWorker(TouristProfileRepository touristProfileRepository,
                             BlockchainIdService blockchainIdService,
                             PostgresClusterLocks clusterLocks) {
        this.touristProfileRepository = touristProfileRepository;
        this.blockchainIdService = blockchainIdService;
        this.clusterLocks = clusterLocks != null ? clusterLocks : new PostgresClusterLocks();
    }

    @Scheduled(fixedDelayString = "${safar.outbox.poll-ms:5000}")
    public void processPendingOutbox() {
        clusterLocks.tryRunLocked(ADVISORY_LOCK_KEY, this::processOutboxBatch);
    }

    private void processOutboxBatch() {
        List<TouristProfile> pending = touristProfileRepository.findByChainSyncStatusOrderByCreatedAtAsc("PENDING");
        if (pending.isEmpty()) {
            return;
        }
        if (retryStates.size() >= MAX_RETRY_TRACKING) {
            retryStates.clear();
        }
        Instant now = Instant.now();
        for (TouristProfile profile : pending) {
            RetryState state = retryStates.get(profile.getId());
            if (state != null && state.nextAttemptAt().isAfter(now)) {
                continue;
            }
            syncSingleProfile(profile, state, now);
        }
    }

    private void syncSingleProfile(TouristProfile profile, RetryState previousState, Instant now) {
        try {
            String txHash;
            if ("REVOKED".equalsIgnoreCase(profile.getStatus()) || "LOST".equalsIgnoreCase(profile.getStatus())) {
                txHash = blockchainIdService.revokeId(profile.getTouristCode());
            } else {
                txHash = blockchainIdService.anchorId(
                        profile.getTouristCode(),
                        profile.getRecordHash() != null ? profile.getRecordHash().trim() : "",
                        profile.getExpiresAt().getEpochSecond()
                );
            }
            profile.setBlockchainTxHash(txHash);
            profile.setChainSyncStatus("ANCHORED");
            touristProfileRepository.save(profile);
            retryStates.remove(profile.getId());
        } catch (Exception ex) {
            int attempts = (previousState != null ? previousState.attempts() : 0) + 1;
            if (attempts >= MAX_RETRIES) {
                profile.setChainSyncStatus("FAILED");
                touristProfileRepository.save(profile);
                retryStates.remove(profile.getId());
                log.warn("Chain outbox permanently failed after {} attempts for {}", attempts, profile.getTouristCode());
            } else {
                long backoffSeconds = 1L << Math.min(attempts, 5);
                retryStates.put(profile.getId(), new RetryState(attempts, now.plusSeconds(backoffSeconds)));
                log.debug("Chain outbox retry {} scheduled in {}s for {}", attempts, backoffSeconds, profile.getTouristCode());
            }
        }
    }
}
