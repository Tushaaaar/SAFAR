package com.safar.billing;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class PaymentBillingServiceImplTest {

    private static final UUID TOURIST_ID = UUID.fromString("22222222-2222-2222-2222-222222222201");
    private static final UUID CAB_ORG_ID = UUID.fromString("33333333-3333-3333-3333-333333333302");
    private static final UUID BOOKING_ID = UUID.fromString("66666666-6666-6666-6666-666666666601");

    private CommissionRuleRepository ruleRepo;
    private PaymentTransactionRepository txRepo;
    private LedgerEntryRepository ledgerRepo;
    private SettlementRepository settlementRepo;
    private SandboxPaymentGateway sandboxGateway;
    private PaymentBillingServiceImpl billingService;

    private final Map<String, PaymentTransaction> txByOrder = new ConcurrentHashMap<>();
    private final List<LedgerEntry> ledgerEntries = new ArrayList<>();
    private final Map<UUID, Settlement> settlementsByBooking = new ConcurrentHashMap<>();

    @BeforeEach
    void setUp() {
        txByOrder.clear();
        ledgerEntries.clear();
        settlementsByBooking.clear();

        ruleRepo = mock(CommissionRuleRepository.class);
        txRepo = mock(PaymentTransactionRepository.class);
        ledgerRepo = mock(LedgerEntryRepository.class);
        settlementRepo = mock(SettlementRepository.class);

        when(ruleRepo.findById("CAB")).thenReturn(Optional.of(new CommissionRule("CAB", 1200, 1800, 50)));
        when(ruleRepo.findById("HOTEL")).thenReturn(Optional.of(new CommissionRule("HOTEL", 1000, 1800, 50)));
        when(ruleRepo.findById("BIKE")).thenReturn(Optional.of(new CommissionRule("BIKE", 1500, 1800, 50)));
        when(ruleRepo.findById("TOUR")).thenReturn(Optional.of(new CommissionRule("TOUR", 1500, 1800, 50)));

        when(txRepo.save(any(PaymentTransaction.class))).thenAnswer(inv -> {
            PaymentTransaction tx = inv.getArgument(0);
            txByOrder.put(tx.getGatewayOrderId(), tx);
            return tx;
        });
        when(txRepo.findByGatewayOrderId(anyString())).thenAnswer(inv -> Optional.ofNullable(txByOrder.get(inv.getArgument(0))));

        when(ledgerRepo.saveAll(anyList())).thenAnswer(inv -> {
            List<LedgerEntry> rows = inv.getArgument(0);
            ledgerEntries.addAll(rows);
            return rows;
        });

        when(settlementRepo.findByBookingId(any(UUID.class))).thenAnswer(inv -> Optional.ofNullable(settlementsByBooking.get(inv.getArgument(0))));
        when(settlementRepo.save(any(Settlement.class))).thenAnswer(inv -> {
            Settlement s = inv.getArgument(0);
            settlementsByBooking.put(s.getBookingId(), s);
            return s;
        });

        sandboxGateway = new SandboxPaymentGateway("safar-dev-only-razorpay-webhook-secret");
        RazorpayPaymentGateway gateway = new RazorpayPaymentGateway("sandbox", "", "", sandboxGateway);
        CommissionLedgerService ledgerService = new CommissionLedgerService(ruleRepo, ledgerRepo);
        SettlementService settlementService = new SettlementService(settlementRepo);
        billingService = new PaymentBillingServiceImpl(txRepo, gateway, ledgerService, settlementService);
    }

    @Test
    void quotesExactRs2400CabCommissionPostsBalancedFourAccountLedgerAndHandlesIdempotentVerify() {
        // Rs 2,400.00 = 240,000 paise -> 12% comm (28,800) + 18% GST on comm (5,184) + 0.5% TCS (1,200) + net (204,816) = 240,000
        CommissionQuote quote = billingService.quoteCommission("CAB", CAB_ORG_ID, 240_000L);
        assertThat(quote.commissionPaise()).isEqualTo(28_800L);
        assertThat(quote.gstPaise()).isEqualTo(5_184L);
        assertThat(quote.tcsPaise()).isEqualTo(1_200L);
        assertThat(quote.operatorNetPaise()).isEqualTo(204_816L);
        assertThat(quote.commissionPaise() + quote.gstPaise() + quote.tcsPaise() + quote.operatorNetPaise())
                .isEqualTo(240_000L);

        PaymentOrderView order = billingService.createPaymentOrder(BOOKING_ID, TOURIST_ID, 240_000L, "BK-2026-000001");
        assertThat(order.gatewayMode()).isEqualTo("SANDBOX");

        String paymentId = "pay_sandbox_001";
        String validSig = sandboxGateway.signOrderPayment(order.gatewayOrderId(), paymentId);

        // Tampered signature must fail (P5 / SEC-9)
        assertThatThrownBy(() -> billingService.verifyAndCapture(
                BOOKING_ID, TOURIST_ID, CAB_ORG_ID, quote, order.gatewayOrderId(), paymentId, "forged_signature_123"
        )).isInstanceOf(ResponseStatusException.class);

        // Cross-booking replay must fail (P5 / SEC-9)
        assertThatThrownBy(() -> billingService.verifyAndCapture(
                UUID.randomUUID(), TOURIST_ID, CAB_ORG_ID, quote, order.gatewayOrderId(), paymentId, validSig
        )).isInstanceOf(ResponseStatusException.class);

        // Valid capture writes 1 debit + 4 credits with SUM(debit) == SUM(credit) (P7)
        PaymentVerifyResult verified = billingService.verifyAndCapture(
                BOOKING_ID, TOURIST_ID, CAB_ORG_ID, quote, order.gatewayOrderId(), paymentId, validSig
        );
        assertThat(verified.verified()).isTrue();
        assertThat(verified.settlementStatus()).isEqualTo("ESCROW_HELD");
        assertThat(ledgerEntries).hasSize(5);

        long sumDebit = ledgerEntries.stream().mapToLong(LedgerEntry::getDebitPaise).sum();
        long sumCredit = ledgerEntries.stream().mapToLong(LedgerEntry::getCreditPaise).sum();
        assertThat(sumDebit).isEqualTo(240_000L);
        assertThat(sumDebit - sumCredit).isZero();

        // Duplicate verifyAndCapture call is idempotent -> 0 extra ledger rows (P6)
        PaymentVerifyResult duplicate = billingService.verifyAndCapture(
                BOOKING_ID, TOURIST_ID, CAB_ORG_ID, quote, order.gatewayOrderId(), paymentId, validSig
        );
        assertThat(duplicate.verified()).isTrue();
        assertThat(ledgerEntries).hasSize(5);

        // Safety freeze flips ESCROW_HELD -> ON_HOLD_SAFETY and blocks premature release (SEC-10 / P13)
        UUID incidentId = UUID.randomUUID();
        billingService.holdSettlementForSafetyIncident(BOOKING_ID, incidentId, "SOS triggered");
        assertThat(settlementsByBooking.get(BOOKING_ID).getStatus()).isEqualTo("ON_HOLD_SAFETY");

        billingService.releaseSettlementForBooking(BOOKING_ID, "TRIP_COMPLETED");
        assertThat(settlementsByBooking.get(BOOKING_ID).getStatus()).isEqualTo("ON_HOLD_SAFETY");
    }
}
