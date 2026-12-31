package com.safar.incident;

import com.safar.common.PostgresClusterLocks;
import com.safar.trip.SilentTripView;
import com.safar.trip.TripQueryService;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.List;

@Component
public class SignalLossScheduler {

    private static final long ADVISORY_LOCK_KEY = 25002_01L;

    private final TripQueryService tripQueryService;
    private final IncidentServiceImpl incidentService;
    private final long signalLossSeconds;
    private final PostgresClusterLocks clusterLocks;

    public SignalLossScheduler(
            TripQueryService tripQueryService,
            IncidentServiceImpl incidentService,
            long signalLossSeconds
    ) {
        this(tripQueryService, incidentService, signalLossSeconds, new PostgresClusterLocks());
    }

    @Autowired
    public SignalLossScheduler(
            TripQueryService tripQueryService,
            IncidentServiceImpl incidentService,
            @Value("${safar.signal-loss.seconds:180}") long signalLossSeconds,
            ObjectProvider<PostgresClusterLocks> clusterLocksProvider
    ) {
        this(
                tripQueryService,
                incidentService,
                signalLossSeconds,
                clusterLocksProvider != null
                        ? clusterLocksProvider.getIfAvailable(PostgresClusterLocks::new)
                        : new PostgresClusterLocks()
        );
    }

    public SignalLossScheduler(
            TripQueryService tripQueryService,
            IncidentServiceImpl incidentService,
            long signalLossSeconds,
            PostgresClusterLocks clusterLocks
    ) {
        this.tripQueryService = tripQueryService;
        this.incidentService = incidentService;
        this.signalLossSeconds = signalLossSeconds;
        this.clusterLocks = clusterLocks != null ? clusterLocks : new PostgresClusterLocks();
    }

    @Scheduled(fixedDelayString = "${safar.signal-loss.poll-ms:15000}")
    public void detectSilentTrips() {
        clusterLocks.tryRunLocked(ADVISORY_LOCK_KEY, this::runDetectionPass);
    }

    private void runDetectionPass() {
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
