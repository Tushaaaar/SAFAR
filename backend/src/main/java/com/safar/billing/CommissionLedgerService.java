package com.safar.billing;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Service
public class CommissionLedgerService {

    private final CommissionRuleRepository commissionRuleRepository;
    private final LedgerEntryRepository ledgerEntryRepository;

    public CommissionLedgerService(CommissionRuleRepository commissionRuleRepository,
                                   LedgerEntryRepository ledgerEntryRepository) {
        this.commissionRuleRepository = commissionRuleRepository;
        this.ledgerEntryRepository = ledgerEntryRepository;
    }

    @Transactional(readOnly = true)
    public CommissionQuote quote(String category, long grossPaise) {
        if (grossPaise <= 0) {
            throw new IllegalArgumentException("grossPaise must be > 0");
        }
        String upper = (category != null ? category.trim().toUpperCase(Locale.ROOT) : "HOTEL");
        CommissionRule rule = commissionRuleRepository.findById(upper)
                .orElseGet(() -> defaultRuleFor(upper));

        long commissionPaise = roundBps(grossPaise, rule.getRateBps());
        long gstPaise = roundBps(commissionPaise, rule.getGstOnCommBps());
        long tcsPaise = roundBps(grossPaise, rule.getEcomTcsBps());
        long operatorNetPaise = grossPaise - commissionPaise - gstPaise - tcsPaise;

        if (operatorNetPaise < 0) {
            throw new IllegalStateException("Negative operator net payout computed for category " + upper);
        }

        return new CommissionQuote(
                upper,
                grossPaise,
                rule.getRateBps(),
                commissionPaise,
                gstPaise,
                tcsPaise,
                operatorNetPaise
        );
    }

    @Transactional
    public UUID postBookingCaptureEntries(UUID bookingId, String referenceNote, CommissionQuote quote) {
        UUID groupId = UUID.randomUUID();
        String note = referenceNote != null ? referenceNote : ("Booking capture " + bookingId);

        List<LedgerEntry> rows = List.of(
                new LedgerEntry(groupId, bookingId, LedgerEntry.ACC_ESCROW_CASH, quote.grossPaise(), 0L, note + " [ESCROW_DEBIT]"),
                new LedgerEntry(groupId, bookingId, LedgerEntry.ACC_SAFAR_COMMISSION_REV, 0L, quote.commissionPaise(), note + " [COMMISSION_REV]"),
                new LedgerEntry(groupId, bookingId, LedgerEntry.ACC_GST_PAYABLE, 0L, quote.gstPaise(), note + " [GST_18_ON_COMM]"),
                new LedgerEntry(groupId, bookingId, LedgerEntry.ACC_TCS_PAYABLE, 0L, quote.tcsPaise(), note + " [ECOM_TCS_0.5]"),
                new LedgerEntry(groupId, bookingId, LedgerEntry.ACC_OPERATOR_PAYABLE, 0L, quote.operatorNetPaise(), note + " [OPERATOR_ESCROW_PAYABLE]")
        );

        long totalDebit = rows.stream().mapToLong(LedgerEntry::getDebitPaise).sum();
        long totalCredit = rows.stream().mapToLong(LedgerEntry::getCreditPaise).sum();
        if (totalDebit != totalCredit) {
            throw new IllegalStateException("Double-entry invariant violated: debit=" + totalDebit + " != credit=" + totalCredit);
        }

        ledgerEntryRepository.saveAll(rows);
        return groupId;
    }

    private static long roundBps(long amountPaise, int bps) {
        return (Math.multiplyExact(amountPaise, (long) bps) + 5_000L) / 10_000L;
    }

    private static CommissionRule defaultRuleFor(String category) {
        int rateBps = switch (category) {
            case "HOTEL" -> 1000;
            case "CAB" -> 1200;
            case "BIKE", "TOUR" -> 1500;
            default -> 1000;
        };
        return new CommissionRule(category, rateBps, 1800, 50);
    }
}
