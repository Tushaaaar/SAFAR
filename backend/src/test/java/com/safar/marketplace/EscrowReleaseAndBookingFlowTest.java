package com.safar.marketplace;

import com.safar.billing.CommissionQuote;
import com.safar.billing.PaymentBillingService;
import com.safar.billing.PaymentVerifyResult;
import com.safar.operator.OperatorEscrowCoordinator;
import com.safar.operator.OtpChallenge;
import com.safar.operator.OtpChallengeRepository;
import com.safar.operator.OtpChallengeRequest;
import com.safar.operator.OtpChallengeResponse;
import com.safar.operator.OtpService;
import com.safar.operator.OtpVerifyRequest;
import com.safar.operator.VerificationLog;
import com.safar.operator.VerificationLogRepository;
import com.safar.operator.VerifyService;
import com.safar.operator.VerifyTouristRequest;
import com.safar.touristid.TouristInternalView;
import com.safar.touristid.TouristLookupService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class EscrowReleaseAndBookingFlowTest {

    private static final UUID TOURIST_USER_ID = UUID.fromString("11111111-1111-1111-1111-111111111105");
    private static final UUID TOURIST_ID = UUID.fromString("22222222-2222-2222-2222-222222222201");
    private static final UUID HOTEL_USER_ID = UUID.fromString("11111111-1111-1111-1111-111111111103");
    private static final UUID BIKE_USER_ID = UUID.fromString("11111111-1111-1111-1111-111111111106");
    private static final UUID HOTEL_ORG_ID = UUID.fromString("33333333-3333-3333-3333-333333333301");
    private static final UUID BIKE_ORG_ID = UUID.fromString("33333333-3333-3333-3333-333333333303");
    private static final UUID HOTEL_LISTING_ID = UUID.fromString("44444444-4444-4444-4444-444444444401");
    private static final UUID BIKE_LISTING_ID = UUID.fromString("44444444-4444-4444-4444-444444444403");
    private static final String SEED_QR = "SAFAR-2026-0001.1830297599.b9LymKZFTWrd_rGtgcQyR4xCwjEKH_tiso5Z5wH4GjM";

    private ListingRepository listingRepo;
    private OperatorOrgRepository orgRepo;
    private BookingRepository bookingRepo;
    private TouristLookupService lookupService;
    private PaymentBillingService billingService;
    private VerificationLogRepository logRepo;
    private OtpChallengeRepository otpRepo;

    private MarketplaceService marketplaceService;
    private BookingQueryServiceImpl bookingQueryService;
    private VerifyService verifyService;
    private OtpService otpService;

    private final Map<UUID, Booking> bookings = new ConcurrentHashMap<>();
    private final Map<UUID, OtpChallenge> otps = new ConcurrentHashMap<>();

    @BeforeEach
    void setUp() {
        bookings.clear();
        otps.clear();
        listingRepo = mock(ListingRepository.class);
        orgRepo = mock(OperatorOrgRepository.class);
        bookingRepo = mock(BookingRepository.class);
        lookupService = mock(TouristLookupService.class);
        billingService = mock(PaymentBillingService.class);
        logRepo = mock(VerificationLogRepository.class);
        otpRepo = mock(OtpChallengeRepository.class);

        OperatorOrg hotelOrg = new OperatorOrg(HOTEL_ORG_ID, HOTEL_USER_ID, "Pinewood Homestay", "HOTEL", "Shillong", "17H", "acc_h");
        OperatorOrg bikeOrg = new OperatorOrg(BIKE_ORG_ID, BIKE_USER_ID, "Himalayan Bikes", "BIKE", "Shillong", "17B", "acc_b");
        Listing hotelListing = new Listing(HOTEL_LISTING_ID, HOTEL_ORG_ID, "Deluxe Suite", "HOTEL", "Stay", 400_000L, null, null, true);
        Listing bikeListing = new Listing(BIKE_LISTING_ID, BIKE_ORG_ID, "Himalayan 411", "BIKE", "Bike", 100_000L, null, null, true);

        TouristInternalView tourist = new TouristInternalView(
                TOURIST_ID, "SAFAR-2026-0001", "Emily Watson", "GB", true, "PASSPORT",
                "48cb", null, "+44", "+44", true, "ACTIVE",
                Instant.ofEpochSecond(1830297599L), "8c53", "ANCHORED", "0x1"
        );

        when(orgRepo.findByOwnerUserId(HOTEL_USER_ID)).thenReturn(Optional.of(hotelOrg));
        when(orgRepo.findByOwnerUserId(BIKE_USER_ID)).thenReturn(Optional.of(bikeOrg));
        when(orgRepo.findById(HOTEL_ORG_ID)).thenReturn(Optional.of(hotelOrg));
        when(orgRepo.findById(BIKE_ORG_ID)).thenReturn(Optional.of(bikeOrg));
        when(listingRepo.findById(HOTEL_LISTING_ID)).thenReturn(Optional.of(hotelListing));
        when(listingRepo.findById(BIKE_LISTING_ID)).thenReturn(Optional.of(bikeListing));
        when(lookupService.findByCode("SAFAR-2026-0001")).thenReturn(Optional.of(tourist));
        when(lookupService.findById(TOURIST_USER_ID)).thenReturn(Optional.of(tourist));
        when(lookupService.findById(TOURIST_ID)).thenReturn(Optional.of(tourist));

        when(bookingRepo.save(any(Booking.class))).thenAnswer(inv -> {
            Booking b = inv.getArgument(0);
            bookings.put(b.getId(), b);
            return b;
        });
        when(bookingRepo.findById(any(UUID.class))).thenAnswer(inv -> Optional.ofNullable(bookings.get(inv.getArgument(0))));
        when(bookingRepo.findFirstByTouristIdAndOrgIdAndStatusOrderByCreatedAtDesc(any(), any(), anyString()))
                .thenAnswer(inv -> {
                    UUID tid = inv.getArgument(0);
                    UUID oid = inv.getArgument(1);
                    String st = inv.getArgument(2);
                    return bookings.values().stream()
                            .filter(b -> b.getTouristId().equals(tid) && b.getOrgId().equals(oid) && b.getStatus().equalsIgnoreCase(st))
                            .findFirst();
                });
        when(bookingRepo.findByTouristIdAndStatusInOrderByCreatedAtDesc(any(), any()))
                .thenAnswer(inv -> {
                    UUID tid = inv.getArgument(0);
                    Collection<String> statuses = inv.getArgument(1);
                    return bookings.values().stream()
                            .filter(b -> b.getTouristId().equals(tid) && statuses.contains(b.getStatus()))
                            .toList();
                });
        when(logRepo.save(any(VerificationLog.class))).thenAnswer(inv -> inv.getArgument(0));

        when(otpRepo.save(any(OtpChallenge.class))).thenAnswer(inv -> {
            OtpChallenge c = inv.getArgument(0);
            otps.put(c.getId(), c);
            return c;
        });
        when(otpRepo.findById(any(UUID.class))).thenAnswer(inv -> Optional.ofNullable(otps.get(inv.getArgument(0))));
        when(otpRepo.findTopByTouristIdAndConsumedFalseOrderByCreatedAtDesc(TOURIST_ID))
                .thenAnswer(inv -> otps.values().stream().filter(c -> !c.isConsumed()).findFirst());

        marketplaceService = new MarketplaceService(listingRepo, orgRepo, bookingRepo, lookupService, billingService);
        bookingQueryService = new BookingQueryServiceImpl(bookingRepo, listingRepo, orgRepo, billingService);
        OperatorEscrowCoordinator coordinator = new OperatorEscrowCoordinator(orgRepo, bookingRepo, billingService);
        verifyService = new VerifyService(lookupService, logRepo, "safar-dev-only-qr-hmac-secret-key", coordinator);
        otpService = new OtpService(otpRepo, logRepo, lookupService, new BCryptPasswordEncoder(), "safar-dev-only-aes256-key-32byte", coordinator);
    }

    @Test
    void releasesHotelEscrowOnQrCheckInButHoldsBikeEscrowUntilOtpVerifiesAndFindsActiveBookingOnNullTripSos() {
        Booking hotelBooking = new Booking(
                UUID.randomUUID(), "BK-H-1", TOURIST_ID, HOTEL_ORG_ID, HOTEL_LISTING_ID,
                1, 400_000L, 1000, 40_000L, 7_200L, 2_000L, 350_800L, "PENDING_PAYMENT"
        );
        bookings.put(hotelBooking.getId(), hotelBooking);

        when(billingService.verifyAndCapture(
                eq(hotelBooking.getId()), eq(TOURIST_ID), eq(HOTEL_ORG_ID), any(CommissionQuote.class),
                eq("order_1"), eq("pay_1"), eq("sig_1")
        )).thenReturn(new PaymentVerifyResult(true, "SANDBOX", "order_1", "pay_1", "ESCROW_HELD"));

        VerifyPaymentResponse payRes = marketplaceService.verifyBookingPayment(
                TOURIST_USER_ID, hotelBooking.getId(), new VerifyPaymentRequest("order_1", "pay_1", "sig_1")
        );
        assertThat(payRes.booking().status()).isEqualTo("CONFIRMED");

        // P8: Hotel QR check-in flips CONFIRMED -> CHECKED_IN and releases settlement!
        verifyService.verify(new VerifyTouristRequest(SEED_QR, "HOTEL_CHECKIN"), HOTEL_USER_ID);
        assertThat(hotelBooking.getStatus()).isEqualTo("CHECKED_IN");
        verify(billingService, times(1)).releaseSettlementForBooking(eq(hotelBooking.getId()), eq("QR_HOTEL_CHECKIN"));

        // P4: Bike QR scan alone MUST NOT release Bike escrow!
        Booking bikeBooking = new Booking(
                UUID.randomUUID(), "BK-B-1", TOURIST_ID, BIKE_ORG_ID, BIKE_LISTING_ID,
                1, 100_000L, 1500, 15_000L, 2_700L, 500L, 81_800L, "CONFIRMED"
        );
        bookings.put(bikeBooking.getId(), bikeBooking);

        verifyService.verify(new VerifyTouristRequest(SEED_QR, "BIKE_RENTAL"), BIKE_USER_ID);
        assertThat(bikeBooking.getStatus()).isEqualTo("CONFIRMED");
        verify(billingService, never()).releaseSettlementForBooking(eq(bikeBooking.getId()), anyString());

        // Only 6-digit OTP verification releases Bike escrow!
        OtpChallengeResponse ch = otpService.requestChallenge(new OtpChallengeRequest("SAFAR-2026-0001", "BIKE_RENTAL"), BIKE_USER_ID);
        String plainOtp = otpService.getActiveOtpForTourist(TOURIST_USER_ID, null).orElseThrow().otpCode();
        otpService.verifyChallenge(new OtpVerifyRequest(ch.challengeId(), plainOtp), BIKE_USER_ID);
        assertThat(bikeBooking.getStatus()).isEqualTo("CHECKED_IN");
        verify(billingService, times(1)).releaseSettlementForBooking(eq(bikeBooking.getId()), eq("BIKE_OTP_VERIFIED"));

        // P13 helper: findActiveBookingToHold finds active booking even when tripId == null
        Optional<UUID> toHold = bookingQueryService.findActiveBookingToHold(TOURIST_ID, null);
        assertThat(toHold).isPresent();
    }
}
