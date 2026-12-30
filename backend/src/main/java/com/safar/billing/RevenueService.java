package com.safar.billing;

import com.safar.marketplace.BookingQueryService;
import com.safar.marketplace.BookingSummaryView;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
public class RevenueService {

    private static final String SAFAR_PLATFORM_GSTIN = "17AABCS2026F1Z8";

    private final SettlementRepository settlementRepository;
    private final LedgerEntryRepository ledgerEntryRepository;
    private final BookingQueryService bookingQueryService;

    public RevenueService(SettlementRepository settlementRepository,
                          LedgerEntryRepository ledgerEntryRepository,
                          BookingQueryService bookingQueryService) {
        this.settlementRepository = settlementRepository;
        this.ledgerEntryRepository = ledgerEntryRepository;
        this.bookingQueryService = bookingQueryService;
    }

    @Transactional(readOnly = true)
    public RevenueSummaryDto getRevenueSummary() {
        List<Settlement> settlements = settlementRepository.findAllByOrderByUpdatedAtDesc();
        long gmv = 0L;
        long comm = 0L;
        long gst = 0L;
        long tcs = 0L;
        long opNet = 0L;
        long escrowNet = 0L;
        long releasedNet = 0L;
        long holdNet = 0L;

        for (Settlement s : settlements) {
            gmv += s.getGrossPaise();
            comm += s.getSafarCommissionPaise();
            gst += s.getGstPaise();
            tcs += s.getTcsPaise();
            opNet += s.getOperatorNetPaise();
            String st = s.getStatus() != null ? s.getStatus().toUpperCase() : "";
            switch (st) {
                case "ESCROW_HELD" -> escrowNet += s.getOperatorNetPaise();
                case "RELEASED" -> releasedNet += s.getOperatorNetPaise();
                case "ON_HOLD_SAFETY" -> holdNet += s.getOperatorNetPaise();
                default -> {
                }
            }
        }

        long totalDebit = ledgerEntryRepository.sumTotalDebitPaise();
        long totalCredit = ledgerEntryRepository.sumTotalCreditPaise();

        return new RevenueSummaryDto(
                gmv,
                comm,
                gst,
                tcs,
                opNet,
                escrowNet,
                releasedNet,
                holdNet,
                totalDebit,
                totalCredit,
                totalDebit == totalCredit,
                settlements.size()
        );
    }

    @Transactional(readOnly = true)
    public List<LedgerEntryDto> listRecentLedgerEntries() {
        return ledgerEntryRepository.findTop100ByOrderByIdDesc()
                .stream()
                .map(le -> new LedgerEntryDto(
                        le.getId(),
                        le.getEntryGroupId(),
                        le.getBookingId(),
                        le.getAccountCode(),
                        le.getDebitPaise(),
                        le.getCreditPaise(),
                        le.getNote(),
                        le.getCreatedAt()
                ))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<SettlementDto> listAllSettlements() {
        return settlementRepository.findAllByOrderByUpdatedAtDesc()
                .stream()
                .map(this::toSettlementDto)
                .toList();
    }

    @Transactional(readOnly = true)
    public OperatorPayoutDashboardDto getOperatorPayoutDashboard(UUID ownerUserId) {
        Optional<UUID> orgIdOpt = bookingQueryService.findOrgIdByOwnerUserId(ownerUserId);
        if (orgIdOpt.isEmpty()) {
            return new OperatorPayoutDashboardDto(null, 0L, 0L, 0L, List.of());
        }
        UUID orgId = orgIdOpt.get();
        List<SettlementDto> rows = settlementRepository.findByOrgIdOrderByUpdatedAtDesc(orgId)
                .stream()
                .map(this::toSettlementDto)
                .toList();

        long escrow = 0L;
        long released = 0L;
        long hold = 0L;
        for (SettlementDto s : rows) {
            if ("ESCROW_HELD".equalsIgnoreCase(s.status())) {
                escrow += s.operatorNetPaise();
            } else if ("RELEASED".equalsIgnoreCase(s.status())) {
                released += s.operatorNetPaise();
            } else if ("ON_HOLD_SAFETY".equalsIgnoreCase(s.status())) {
                hold += s.operatorNetPaise();
            }
        }
        return new OperatorPayoutDashboardDto(orgId, escrow, released, hold, rows);
    }

    @Transactional(readOnly = true)
    public InvoiceDto getInvoice(UUID bookingId) {
        Settlement s = settlementRepository.findByBookingId(bookingId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Settlement invoice not found for booking"));
        BookingSummaryView booking = bookingQueryService.findById(bookingId).orElse(null);
        return new InvoiceDto(
                s.getInvoiceNo(),
                s.getBookingId(),
                booking != null ? booking.bookingCode() : null,
                booking != null ? booking.category() : null,
                s.getOrgId(),
                SAFAR_PLATFORM_GSTIN,
                s.getGrossPaise(),
                s.getSafarCommissionPaise(),
                s.getGstPaise(),
                s.getTcsPaise(),
                s.getOperatorNetPaise(),
                s.getStatus(),
                s.getUpdatedAt()
        );
    }

    private SettlementDto toSettlementDto(Settlement s) {
        BookingSummaryView booking = bookingQueryService.findById(s.getBookingId()).orElse(null);
        return new SettlementDto(
                s.getId(),
                s.getBookingId(),
                booking != null ? booking.bookingCode() : null,
                booking != null ? booking.category() : null,
                s.getOrgId(),
                s.getGrossPaise(),
                s.getSafarCommissionPaise(),
                s.getGstPaise(),
                s.getTcsPaise(),
                s.getOperatorNetPaise(),
                s.getStatus(),
                s.getHoldIncidentId(),
                s.getHoldReason(),
                s.getInvoiceNo(),
                s.getUpdatedAt(),
                s.getReleasedAt()
        );
    }
}
