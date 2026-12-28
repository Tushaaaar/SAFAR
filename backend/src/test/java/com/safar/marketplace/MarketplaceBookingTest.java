package com.safar.marketplace;

import com.safar.billing.CommissionQuote;
import com.safar.billing.PaymentBillingService;
import com.safar.billing.PaymentOrderView;
import com.safar.touristid.TouristInternalView;
import com.safar.touristid.TouristLookupService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.GeometryFactory;
import org.locationtech.jts.geom.Point;
import org.locationtech.jts.geom.PrecisionModel;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class MarketplaceBookingTest {

    private static final GeometryFactory GF = new GeometryFactory(new PrecisionModel(), 4326);
    private static final UUID TOURIST_USER_ID = UUID.fromString("11111111-1111-1111-1111-111111111105");
    private static final UUID TOURIST_ID = UUID.fromString("22222222-2222-2222-2222-222222222201");
    private static final UUID CAB_ORG_ID = UUID.fromString("33333333-3333-3333-3333-333333333302");
    private static final UUID CAB_LISTING_ID = UUID.fromString("44444444-4444-4444-4444-444444444402");

    private ListingRepository listingRepository;
    private OperatorOrgRepository operatorOrgRepository;
    private BookingRepository bookingRepository;
    private TouristLookupService touristLookupService;
    private PaymentBillingService paymentBillingService;
    private MarketplaceService marketplaceService;

    @BeforeEach
    void setUp() {
        listingRepository = mock(ListingRepository.class);
        operatorOrgRepository = mock(OperatorOrgRepository.class);
        bookingRepository = mock(BookingRepository.class);
        touristLookupService = mock(TouristLookupService.class);
        paymentBillingService = mock(PaymentBillingService.class);

        marketplaceService = new MarketplaceService(
                listingRepository, operatorOrgRepository, bookingRepository, touristLookupService, paymentBillingService
        );
    }

    @Test
    void computesGrossPriceStrictlyServerSideAndNeverExposesRawJtsPoint() {
        Point pt = GF.createPoint(new Coordinate(91.8933, 25.5788));
        Listing cabListing = new Listing(
                CAB_LISTING_ID, CAB_ORG_ID, "Guwahati Airport -> Shillong Safe Cab",
                "CAB", "Monitored cab", 200_000L, "[[26.1061,91.5859],[25.5788,91.8933]]", pt, true
        );
        OperatorOrg cabOrg = new OperatorOrg(
                CAB_ORG_ID, UUID.fromString("11111111-1111-1111-1111-111111111104"),
                "Khasi Hills Safe Cabs", "CAB", "Shillong", "17AABCK5678C1Z2", "acc_test_cab_02"
        );
        TouristInternalView tourist = new TouristInternalView(
                TOURIST_ID, "SAFAR-2026-0001", "Emily Watson", "GB", true, "PASSPORT",
                "48cb", null, "+44", "+44", true, "ACTIVE",
                Instant.parse("2027-12-31T23:59:59Z"), "8c53", "ANCHORED", "0x1"
        );

        when(listingRepository.findByActiveTrueOrderByCreatedAtAsc()).thenReturn(List.of(cabListing));
        when(listingRepository.findById(CAB_LISTING_ID)).thenReturn(Optional.of(cabListing));
        when(operatorOrgRepository.findAllById(any())).thenReturn(List.of(cabOrg));
        when(operatorOrgRepository.findById(CAB_ORG_ID)).thenReturn(Optional.of(cabOrg));
        when(touristLookupService.findById(TOURIST_USER_ID)).thenReturn(Optional.of(tourist));

        // 2 units * 200,000 paise = 400,000 paise (Rs 4,000) computed strictly server-side (SEC-9)
        when(paymentBillingService.quoteCommission("CAB", CAB_ORG_ID, 400_000L))
                .thenReturn(new CommissionQuote("CAB", 400_000L, 1200, 48_000L, 8_640L, 2_000L, 341_360L));
        when(bookingRepository.save(any(Booking.class))).thenAnswer(inv -> inv.getArgument(0));
        when(paymentBillingService.createPaymentOrder(any(UUID.class), eq(TOURIST_ID), eq(400_000L), anyString()))
                .thenReturn(new PaymentOrderView("SANDBOX", "", "order_sandbox_123", 400_000L, "INR"));

        List<ListingResponse> catalog = marketplaceService.listPublicListings("CAB");
        assertThat(catalog).hasSize(1);
        assertThat(catalog.getFirst().lat()).isEqualTo(25.5788);
        assertThat(catalog.getFirst().lng()).isEqualTo(91.8933);

        JsonNode listingJson = JsonMapper.builder().build().readTree(
                JsonMapper.builder().build().writeValueAsString(catalog.getFirst())
        );
        assertThat(listingJson.has("location")).isFalse();

        CreateBookingResponse created = marketplaceService.createBooking(
                TOURIST_USER_ID, new CreateBookingRequest(CAB_LISTING_ID, 2, null)
        );
        assertThat(created.booking().grossPaise()).isEqualTo(400_000L);
        assertThat(created.booking().touristId()).isEqualTo(TOURIST_ID);
        assertThat(created.paymentOrder().amountPaise()).isEqualTo(400_000L);
        verify(paymentBillingService).quoteCommission(eq("CAB"), eq(CAB_ORG_ID), eq(400_000L));
        verify(paymentBillingService).createPaymentOrder(any(UUID.class), eq(TOURIST_ID), eq(400_000L), anyString());
    }
}
