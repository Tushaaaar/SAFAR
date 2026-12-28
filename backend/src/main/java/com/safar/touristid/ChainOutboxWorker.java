package com.safar.touristid;

import com.safar.blockchain.BlockchainIdService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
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
    private static final int MAX_RETRIES = 5;

    private record RetryState(int attempts, Instant nextAttemptAt) {
    }

    private final TouristProfileRepository touristProfileRepository;
    private final BlockchainIdService blockchainIdService;
    private final Map<UUID, RetryState> retryStates = new ConcurrentHashMap<>();

    public ChainOutboxWorker(TouristProfileRepository touristProfileRepository,
                             BlockchainIdService blockchainIdService) {
        this.touristProfileRepository = touristProfileRepository;
        this.blockchainIdService = blockchainIdService;
    }

    @Scheduled(fixedDelayString = "${safar.outbox.poll-ms:5000}")
    public void processPendingOutbox() {
        List<TouristProfile> pending = touristProfileRepository.findByChainSyncStatusOrderByCreatedAtAsc("PENDING");
        if (pending.isEmpty()) {
            return;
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
