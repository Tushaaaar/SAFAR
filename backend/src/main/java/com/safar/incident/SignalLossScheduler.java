package com.safar.incident;

import com.safar.trip.SilentTripView;
import com.safar.trip.TripQueryService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.List;

@Component
public class SignalLossScheduler {

    private final TripQueryService tripQueryService;
    private final IncidentServiceImpl incidentService;
    private final long signalLossSeconds;

    public SignalLossScheduler(
            TripQueryService tripQueryService,
            IncidentServiceImpl incidentService,
            @Value("${safar.signal-loss.seconds:180}") long signalLossSeconds
    ) {
        this.tripQueryService = tripQueryService;
        this.incidentService = incidentService;
        this.signalLossSeconds = signalLossSeconds;
    }

    @Scheduled(fixedDelayString = "${safar.signal-loss.poll-ms:15000}")
    public void detectSilentTrips() {
        List<SilentTripView> silentTrips = tripQueryService.findSilentActiveTrips(Duration.ofSeconds(signalLossSeconds));
        for (SilentTripView silent : silentTrips) {
            double lat = silent.lastLat() != null ? silent.lastLat() : 25.5788;
            double lng = silent.lastLng() != null ? silent.lastLng() : 91.8933;
            String note = "Telemetry silence > " + signalLossSeconds + "s on vehicle " + silent.vehicleNo()
                    + " (Driver: " + (silent.driverName() != null ? silent.driverName() : "N/A")
                    + ", Phone: " + silent.driverPhone() + ")";
            incidentService.raiseWithDriverContact(
                    IncidentType.SIGNAL_LOSS,
                    silent.touristId(),
                    silent.tripId(),
                    lat,
                    lng,
                    silent.driverPhone(),
                    note
            );
        }
    }
}
