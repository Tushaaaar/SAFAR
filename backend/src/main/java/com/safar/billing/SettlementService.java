package com.safar.billing;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Instant;
import java.util.Locale;
import java.util.UUID;

@Service
public class SettlementService {

    private final SettlementRepository settlementRepository;
    private final SecureRandom secureRandom = new SecureRandom();

    public SettlementService(SettlementRepository settlementRepository) {
        this.settlementRepository = settlementRepository;
    }

    @Transactional
    public Settlement createOrGetEscrowSettlement(UUID bookingId, UUID orgId, CommissionQuote quote) {
        return settlementRepository.findByBookingId(bookingId)
                .orElseGet(() -> {
                    String invoiceNo = "INV-2026-" + String.format(
                            Locale.ROOT, "%06d", 100_000 + secureRandom.nextInt(900_000)
                    );
                    Settlement created = new Settlement(
                            UUID.randomUUID(),
                            bookingId,
                            orgId,
                            quote.grossPaise(),
                            quote.commissionPaise(),
                            quote.gstPaise(),
                            quote.tcsPaise(),
                            quote.operatorNetPaise(),
                            "ESCROW_HELD",
                            invoiceNo
                    );
                    return settlementRepository.save(created);
                });
    }

    @Transactional
    public void releaseSettlement(UUID bookingId, String triggerReason) {
        settlementRepository.findByBookingId(bookingId).ifPresent(settlement -> {
            // SEC-10: Active safety hold freezes escrow — never auto-release while ON_HOLD_SAFETY
            if ("ON_HOLD_SAFETY".equalsIgnoreCase(settlement.getStatus())
                    || "REFUNDED".equalsIgnoreCase(settlement.getStatus())
                    || "RELEASED".equalsIgnoreCase(settlement.getStatus())) {
                return;
            }
            settlement.setStatus("RELEASED");
            settlement.setReleasedAt(Instant.now());
            if (triggerReason != null && !triggerReason.isBlank()) {
                settlement.setHoldReason("Released via " + triggerReason.trim());
            }
            settlementRepository.save(settlement);
        });
    }

    @Transactional
    public void holdForSafetyIncident(UUID bookingId, UUID incidentId, String reason) {
        settlementRepository.findByBookingId(bookingId).ifPresent(settlement -> {
            if ("REFUNDED".equalsIgnoreCase(settlement.getStatus())) {
                return;
            }
            settlement.setStatus("ON_HOLD_SAFETY");
            settlement.setHoldIncidentId(incidentId);
            settlement.setHoldReason(reason != null ? reason : "Frozen due to active safety incident");
            settlement.setReleasedAt(null);
            settlementRepository.save(settlement);
        });
    }
}
