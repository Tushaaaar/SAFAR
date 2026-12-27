package com.safar.config;

import com.safar.billing.CommissionQuote;
import com.safar.billing.PaymentBillingService;
import com.safar.billing.PaymentOrderView;
import com.safar.billing.PaymentVerifyResult;
import com.safar.blockchain.BlockchainIdService;
import com.safar.blockchain.ChainVerification;
import com.safar.incident.IncidentTriggerService;
import com.safar.incident.IncidentType;
import com.safar.marketplace.BookingQueryService;
import com.safar.marketplace.BookingSummaryView;
import com.safar.touristid.PinResult;
import com.safar.touristid.TouristInternalView;
import com.safar.touristid.TouristLookupService;
import com.safar.trip.SilentTripView;
import com.safar.trip.TripQueryService;
import com.safar.trip.TripTelemetrySnapshot;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Duration;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

@Configuration
public class CrossBlockFallbackConfig {

    @Bean
    @ConditionalOnMissingBean(TouristLookupService.class)
    public TouristLookupService fallbackTouristLookupService() {
        return new TouristLookupService() {
            @Override
            public Optional<TouristInternalView> findByCode(String touristCode) {
                return Optional.empty();
            }

            @Override
            public Optional<TouristInternalView> findById(UUID touristId) {
                return Optional.empty();
            }

            @Override
            public PinResult evaluatePin(UUID touristId, String rawPin) {
                return PinResult.INVALID;
            }
        };
    }

    @Bean
    @ConditionalOnMissingBean(BookingQueryService.class)
    public BookingQueryService fallbackBookingQueryService() {
        return new BookingQueryService() {
            @Override
            public Optional<BookingSummaryView> findById(UUID bookingId) {
                return Optional.empty();
            }

            @Override
            public Optional<UUID> findActiveBookingToHold(UUID touristId, UUID tripId) {
                return Optional.empty();
            }

            @Override
            public void attachTripToBooking(UUID bookingId, UUID tripId, UUID operatorUserId) {
            }

            @Override
            public void markTripBookingCompleted(UUID bookingId) {
            }
        };
    }

    @Bean
    @ConditionalOnMissingBean(TripQueryService.class)
    public TripQueryService fallbackTripQueryService() {
        return new TripQueryService() {
            @Override
            public List<SilentTripView> findSilentActiveTrips(Duration silenceThreshold) {
                return List.of();
            }

            @Override
            public Optional<TripTelemetrySnapshot> getTelemetrySnapshot(UUID tripId) {
                return Optional.empty();
            }
        };
    }

    @Bean
    @ConditionalOnMissingBean(IncidentTriggerService.class)
    public IncidentTriggerService fallbackIncidentTriggerService() {
        return new IncidentTriggerService() {
            @Override
            public UUID raise(IncidentType type, UUID touristId, UUID tripId, double lat, double lng, String note) {
                return UUID.randomUUID();
            }

            @Override
            public Set<IncidentType> findOpenIncidentTypes(UUID touristId) {
                return Collections.emptySet();
            }
        };
    }

    @Bean
    @ConditionalOnMissingBean(BlockchainIdService.class)
    public BlockchainIdService fallbackBlockchainIdService() {
        return new BlockchainIdService() {
            @Override
            public String anchorId(String touristCode, String recordHash, long expiresAtEpoch) {
                return "0x0000000000000000000000000000000000000000000000000000000000000000";
            }

            @Override
            public String revokeId(String touristCode) {
                return "0x0000000000000000000000000000000000000000000000000000000000000000";
            }

            @Override
            public ChainVerification verify(String touristCode, String dbRecordHash) {
                return new ChainVerification(false, false, false, dbRecordHash, null, 0L, null, "FALLBACK");
            }
        };
    }

    @Bean
    @ConditionalOnMissingBean(PaymentBillingService.class)
    public PaymentBillingService fallbackPaymentBillingService() {
        return new PaymentBillingService() {
            @Override
            public CommissionQuote quoteCommission(String category, UUID orgId, long grossPaise) {
                long comm = Math.round(grossPaise * 0.10);
                long gst = Math.round(comm * 0.18);
                long tcs = Math.round(grossPaise * 0.005);
                return new CommissionQuote(category, grossPaise, 1000, comm, gst, tcs, grossPaise - comm - gst - tcs);
            }

            @Override
            public PaymentOrderView createPaymentOrder(UUID bookingId, UUID touristId, long grossPaise, String bookingCode) {
                return new PaymentOrderView("SANDBOX", "", "order_fallback_" + bookingId, grossPaise, "INR");
            }

            @Override
            public PaymentVerifyResult verifyAndCapture(UUID bookingId, UUID touristId, UUID orgId, CommissionQuote quote,
                                                        String orderId, String paymentId, String signature) {
                return new PaymentVerifyResult(true, "SANDBOX", orderId, paymentId, "ESCROW_HELD");
            }

            @Override
            public void releaseSettlementForBooking(UUID bookingId, String triggerReason) {
            }

            @Override
            public void holdSettlementForSafetyIncident(UUID bookingId, UUID incidentId, String reason) {
            }
        };
    }
}
