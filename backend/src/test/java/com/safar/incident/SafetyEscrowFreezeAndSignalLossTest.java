package com.safar.incident;

import com.safar.billing.PaymentBillingService;
import com.safar.marketplace.BookingQueryService;
import com.safar.touristid.PinResult;
import com.safar.touristid.TouristInternalView;
import com.safar.touristid.TouristLookupService;
import com.safar.trip.SilentTripView;
import com.safar.trip.TripQueryService;
import org.junit.jupiter.api.Test;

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
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class SafetyEscrowFreezeAndSignalLossTest {

    @Test
    void freezesActiveEscrowOnNullTripSosAndSilentDistressAndRaisesSignalLossFromScheduler() {
        IncidentRepository incRepo = mock(IncidentRepository.class);
        IncidentEventRepository eventRepo = mock(IncidentEventRepository.class);
        IncidentBroadcaster broadcaster = mock(IncidentBroadcaster.class);
        TouristLookupService lookup = mock(TouristLookupService.class);
        TripQueryService tripQuery = mock(TripQueryService.class);
        BookingQueryService bookingQuery = mock(BookingQueryService.class);
        PaymentBillingService billingService = mock(PaymentBillingService.class);

        UUID touristId = UUID.fromString("22222222-2222-2222-2222-222222222201");
        UUID bookingId = UUID.fromString("66666666-6666-6666-6666-666666666601");
        UUID tripId = UUID.fromString("77777777-7777-7777-7777-777777777701");

        Map<UUID, Incident> store = new ConcurrentHashMap<>();
        when(incRepo.save(any(Incident.class))).thenAnswer(inv -> {
            Incident i = inv.getArgument(0);
            store.put(i.getId(), i);
            return i;
        });
        when(incRepo.findById(any(UUID.class))).thenAnswer(inv -> Optional.ofNullable(store.get(inv.getArgument(0))));
        when(incRepo.findFirstByTouristIdAndTypeAndStatusIn(any(), any(), any()))
                .thenAnswer(inv -> {
                    UUID tid = inv.getArgument(0);
                    IncidentType type = inv.getArgument(1);
                    Collection<String> st = inv.getArgument(2);
                    return store.values().stream()
                            .filter(i -> i.getTouristId().equals(tid) && i.getType() == type && st.contains(i.getStatus()))
                            .findFirst();
                });
        when(eventRepo.save(any(IncidentEvent.class))).thenAnswer(inv -> inv.getArgument(0));

        when(lookup.findById(touristId)).thenReturn(Optional.of(new TouristInternalView(
                touristId, "SAFAR-2026-0001", "Emily Watson", "GB", true, "PASSPORT",
                "48cb", null, "+44-7700-900123", "+44-7700-900999", true, "ACTIVE",
                Instant.parse("2027-12-31T23:59:59Z"), "8c53", "ANCHORED", "0x1"
        )));
        when(lookup.evaluatePin(touristId, "9999")).thenReturn(PinResult.DISTRESS);
        when(bookingQuery.findActiveBookingToHold(touristId, null)).thenReturn(Optional.of(bookingId));

        IncidentServiceImpl service = new IncidentServiceImpl(
                incRepo, eventRepo, broadcaster, lookup, tripQuery, bookingQuery, billingService
        );

        // P13: Direct SOS with tripId == null MUST freeze active booking settlement (ON_HOLD_SAFETY)
        UUID sosId = service.raise(IncidentType.SOS_POLICE, touristId, null, 25.5788, 91.8933, "Direct SOS");
        verify(billingService, times(1)).holdSettlementForSafetyIncident(eq(bookingId), eq(sosId), anyString());

        // P13: Upgrading ROUTE_DEVIATION via Distress PIN 9999 ALSO freezes active booking settlement
        UUID devId = service.raise(IncidentType.ROUTE_DEVIATION, touristId, null, 25.5800, 91.8940, "Off route");
        service.acknowledgeByTourist(devId, touristId, "9999");
        verify(billingService, times(1)).holdSettlementForSafetyIncident(eq(bookingId), eq(devId), anyString());

        // P11: SignalLossScheduler polls TripQueryService and raises SIGNAL_LOSS with driver phone
        when(tripQuery.findSilentActiveTrips(any())).thenReturn(List.of(new SilentTripView(
                tripId, touristId, bookingId, "Banteidor", "+91-9863011223", "ML-05-A-7788",
                Instant.now().minusSeconds(240), 25.4410, 91.8020
        )));
        SignalLossScheduler scheduler = new SignalLossScheduler(tripQuery, service, 180L);
        scheduler.detectSilentTrips();

        assertThat(store.values())
                .anyMatch(i -> i.getType() == IncidentType.SIGNAL_LOSS && "+91-9863011223".equals(i.getDriverPhone()));
    }
}
