package com.safar.blockchain;

import com.safar.touristid.TouristInternalView;
import com.safar.touristid.TouristLookupService;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class BlockchainAuditService {

    private final TouristLookupService touristLookupService;
    private final BlockchainIdService blockchainIdService;

    public BlockchainAuditService(TouristLookupService touristLookupService,
                                  BlockchainIdService blockchainIdService) {
        this.touristLookupService = touristLookupService;
        this.blockchainIdService = blockchainIdService;
    }

    public BlockchainAuditDto auditTourist(String touristCode) {
        TouristInternalView t = touristLookupService.findByCode(touristCode.trim())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Tourist ID not found: " + touristCode));

        String liveComputedHash = RecordHasher.compute(
                t.touristCode(),
                t.fullName(),
                t.docType(),
                t.docBlindIndex(),
                t.expiresAt().getEpochSecond()
        );
        String dbStoredHash = t.recordHash() != null ? t.recordHash().trim() : "";
        boolean dbHashMatchesLiveRow = liveComputedHash.equalsIgnoreCase(dbStoredHash);

        // P16: Verify live-recomputed hash against blockchain so direct SQL edits to full_name/doc are caught immediately
        ChainVerification chain = blockchainIdService.verify(t.touristCode(), liveComputedHash);
        boolean onChainMatch = dbHashMatchesLiveRow && chain.anchored() && chain.onChainMatch();
        boolean tamperDetected = !dbHashMatchesLiveRow || (chain.anchored() && !chain.onChainMatch());
        String txHash = chain.txHash() != null ? chain.txHash() : t.blockchainTxHash();

        return new BlockchainAuditDto(
                t.touristCode(),
                t.fullName(),
                t.status(),
                chain.anchored(),
                onChainMatch,
                dbHashMatchesLiveRow,
                tamperDetected,
                chain.revoked() || "REVOKED".equalsIgnoreCase(t.status()),
                liveComputedHash,
                dbStoredHash,
                chain.chainRecordHash(),
                txHash,
                chain.mode()
        );
    }
}
