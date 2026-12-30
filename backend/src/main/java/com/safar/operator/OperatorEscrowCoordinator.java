package com.safar.operator;

import com.safar.billing.PaymentBillingService;
import com.safar.marketplace.BookingRepository;
import com.safar.marketplace.OperatorOrgRepository;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Component
public class OperatorEscrowCoordinator {

    private final OperatorOrgRepository operatorOrgRepository;
    private final BookingRepository bookingRepository;
    private final PaymentBillingService paymentBillingService;

    public OperatorEscrowCoordinator(OperatorOrgRepository operatorOrgRepository,
                                     BookingRepository bookingRepository,
                                     PaymentBillingService paymentBillingService) {
        this.operatorOrgRepository = operatorOrgRepository;
        this.bookingRepository = bookingRepository;
        this.paymentBillingService = paymentBillingService;
    }

    @Transactional
    public void onQrVerified(UUID touristId, UUID operatorUserId, String actionType, UUID verificationLogId) {
        // SEC-10 / P4 / P8: HOTEL_CHECKIN releases Homestay/Tour escrow; BIKE_RENTAL QR alone keeps ESCROW_HELD!
        if (touristId == null || operatorUserId == null || !"HOTEL_CHECKIN".equalsIgnoreCase(actionType)) {
            return;
        }
        operatorOrgRepository.findByOwnerUserId(operatorUserId).ifPresent(org ->
                bookingRepository.findFirstByTouristIdAndOrgIdAndStatusOrderByCreatedAtDesc(touristId, org.getId(), "CONFIRMED")
                        .ifPresent(booking -> {
                            booking.setStatus("CHECKED_IN");
                            booking.setVerificationLogId(verificationLogId);
                            bookingRepository.save(booking);
                            paymentBillingService.releaseSettlementForBooking(booking.getId(), "QR_HOTEL_CHECKIN");
                        })
        );
    }

    @Transactional
    public void onOtpVerified(UUID touristId, UUID operatorUserId, String purpose) {
        // SEC-10 / P4: 6-digit OTP verification releases Bike rental escrow
        if (touristId == null || operatorUserId == null || !"BIKE_RENTAL".equalsIgnoreCase(purpose)) {
            return;
        }
        operatorOrgRepository.findByOwnerUserId(operatorUserId).ifPresent(org ->
                bookingRepository.findFirstByTouristIdAndOrgIdAndStatusOrderByCreatedAtDesc(touristId, org.getId(), "CONFIRMED")
                        .ifPresent(booking -> {
                            booking.setStatus("CHECKED_IN");
                            bookingRepository.save(booking);
                            paymentBillingService.releaseSettlementForBooking(booking.getId(), "BIKE_OTP_VERIFIED");
                        })
        );
    }
}
