package com.safar.blockchain;

import com.safar.anomaly.AnomalyAssessmentDto;
import com.safar.anomaly.AnomalyScore;
import com.safar.anomaly.AnomalyScoreRepository;
import com.safar.anomaly.RuleAnomalyEngine;
import com.safar.billing.LedgerEntryRepository;
import com.safar.billing.RazorpayWebhookService;
import com.safar.billing.RevenueService;
import com.safar.billing.RevenueSummaryDto;
import com.safar.billing.SandboxPaymentGateway;
import com.safar.billing.Settlement;
import com.safar.billing.SettlementRepository;
import com.safar.incident.IncidentTriggerService;
import com.safar.incident.IncidentType;
import com.safar.marketplace.BookingQueryService;
import com.safar.touristid.TouristInternalView;
import com.safar.touristid.TouristLookupService;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class BlockchainAuditAnomalyAndRevenueTest {

    private static final String SEED_BLIND_IDX =
            "48cb23fad261f5edce8a68b01d0baae51eeb8ca2c96893b6a30cfd9415617878";
    private static final String SEED_RECORD_HASH =
            "8c538b3c114480d9bebc6849211a2a4e5b82dc00045e3dd195828bb9f91d3169";

    @Test
    void verifiesSeedHashGreenAndDetectsSqlNameTamperImmediately() {
        String computed = RecordHasher.compute(
                "SAFAR-2026-0001", "Emily Watson", "PASSPORT", SEED_BLIND_IDX, 1830297599L
        );
        assertThat(computed).isEqualTo(SEED_RECORD_HASH);

        // Keccak-256 Solidity selector sanity: registerId(bytes32,bytes32,uint64) is 8 hex chars after 0x
        String selector = RecordHasher.functionSelectorHex("registerId(bytes32,bytes32,uint64)");
        assertThat(selector).matches("^0x[0-9a-f]{8}$");

        TouristLookupService lookup = mock(TouristLookupService.class);
        MockBlockchainIdService mockChain = new MockBlockchainIdService();
        BlockchainAuditService auditService = new BlockchainAuditService(lookup, mockChain);

        UUID touristId = UUID.fromString("22222222-2222-2222-2222-222222222201");
        TouristInternalView untampered = new TouristInternalView(
                touristId, "SAFAR-2026-0001", "Emily Watson", "GB", true, "PASSPORT",
                SEED_BLIND_IDX, null, "+44", "+44", true, "ACTIVE",
                Instant.ofEpochSecond(1830297599L), SEED_RECORD_HASH, "ANCHORED", "0xseed"
        );
        when(lookup.findByCode("SAFAR-2026-0001")).thenReturn(Optional.of(untampered));

        BlockchainAuditDto green = auditService.auditTourist("SAFAR-2026-0001");
        assertThat(green.onChainMatch()).isTrue();
        assertThat(green.tamperDetected()).isFalse();

        // P16: Direct SQL edit to full_name (even leaving DB record_hash column untouched!) flips tamperDetected = true!
        TouristInternalView tamperedName = new TouristInternalView(
                touristId, "SAFAR-2026-0001", "Emily Tampered", "GB", true, "PASSPORT",
                SEED_BLIND_IDX, null, "+44", "+44", true, "ACTIVE",
                Instant.ofEpochSecond(1830297599L), SEED_RECORD_HASH, "ANCHORED", "0xseed"
        );
        when(lookup.findByCode("SAFAR-2026-0001")).thenReturn(Optional.of(tamperedName));

        BlockchainAuditDto red = auditService.auditTourist("SAFAR-2026-0001");
        assertThat(red.onChainMatch()).isFalse();
        assertThat(red.tamperDetected()).isTrue();
    }

    @Test
    void computesRuleAnomalyScoreAggregatesRevenueSummaryAndVerifiesWebhookHmac() {
        TouristLookupService lookup = mock(TouristLookupService.class);
        IncidentTriggerService incidentTrigger = mock(IncidentTriggerService.class);
        AnomalyScoreRepository scoreRepo = mock(AnomalyScoreRepository.class);
        MockBlockchainIdService mockChain = new MockBlockchainIdService();

        UUID touristId = UUID.fromString("22222222-2222-2222-2222-222222222201");
        when(lookup.findByCode("SAFAR-2026-0001")).thenReturn(Optional.of(new TouristInternalView(
                touristId, "SAFAR-2026-0001", "Emily Watson", "GB", true, "PASSPORT",
                SEED_BLIND_IDX, null, "+44", "+44", true, "ACTIVE",
                Instant.ofEpochSecond(1830297599L), SEED_RECORD_HASH, "ANCHORED", "0xseed"
        )));
        when(incidentTrigger.findOpenIncidentTypes(touristId)).thenReturn(Set.of(IncidentType.ROUTE_DEVIATION));
        when(scoreRepo.save(any(AnomalyScore.class))).thenAnswer(inv -> inv.getArgument(0));

        RuleAnomalyEngine engine = new RuleAnomalyEngine(lookup, incidentTrigger, mockChain, scoreRepo);
        AnomalyAssessmentDto score = engine.assessByCode("SAFAR-2026-0001");
        assertThat(score.safetyScore()).isBetween(40, 85);
        assertThat(score.engine()).isEqualTo("RULE_V1");

        // Revenue summary aggregation
        SettlementRepository settlementRepo = mock(SettlementRepository.class);
        LedgerEntryRepository ledgerRepo = mock(LedgerEntryRepository.class);
        BookingQueryService bookingQuery = mock(BookingQueryService.class);

        Settlement s1 = new Settlement(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(),
                400_000L, 40_000L, 7_200L, 2_000L, 350_800L, "RELEASED", "INV-2026-100001");
        Settlement s2 = new Settlement(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(),
                200_000L, 24_000L, 4_320L, 1_000L, 170_680L, "ON_HOLD_SAFETY", "INV-2026-100002");
        when(settlementRepo.findAllByOrderByUpdatedAtDesc()).thenReturn(List.of(s1, s2));
        when(ledgerRepo.sumTotalDebitPaise()).thenReturn(600_000L);
        when(ledgerRepo.sumTotalCreditPaise()).thenReturn(600_000L);

        RevenueService revenueService = new RevenueService(settlementRepo, ledgerRepo, bookingQuery);
        RevenueSummaryDto summary = revenueService.getRevenueSummary();
        assertThat(summary.totalGmvPaise()).isEqualTo(600_000L);
        assertThat(summary.totalSafarCommissionPaise()).isEqualTo(64_000L);
        assertThat(summary.releasedOperatorNetPaise()).isEqualTo(350_800L);
        assertThat(summary.onHoldSafetyNetPaise()).isEqualTo(170_680L);
        assertThat(summary.ledgerBalanced()).isTrue();

        // Webhook constant-time HMAC signature guard
        String secret = "safar-dev-only-razorpay-webhook-secret";
        RazorpayWebhookService webhookService = new RazorpayWebhookService(secret, mock());
        String body = "{\"event\":\"payment.captured\",\"payload\":{}}";
        assertThatThrownBy(() -> webhookService.handleWebhook(body, "forged_sig"))
                .isInstanceOf(ResponseStatusException.class);

        String validSig = new SandboxPaymentGateway(secret).signRawPayload(body);
        assertThat(webhookService.handleWebhook(body, validSig).get("status")).isEqualTo("OK");
    }
}
