package com.safar.trip;

import com.safar.incident.IncidentTriggerService;
import com.safar.incident.IncidentType;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.LineString;
import org.locationtech.jts.geom.Point;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.Locale;

@Component
public class DeviationTracker {

    public static final float MAX_USABLE_ACCURACY_METERS = 100.0f;
    private static final double EARTH_RADIUS_METERS = 6_371_008.8;

    private final TripRepository tripRepository;
    private final IncidentTriggerService incidentTriggerService;
    private final double deviationMeters;
    private final long deviationSeconds;

    public DeviationTracker(
            TripRepository tripRepository,
            IncidentTriggerService incidentTriggerService,
            @Value("${safar.deviation.meters:500}") double deviationMeters,
            @Value("${safar.deviation.seconds:120}") long deviationSeconds
    ) {
        this.tripRepository = tripRepository;
        this.incidentTriggerService = incidentTriggerService;
        this.deviationMeters = deviationMeters;
        this.deviationSeconds = deviationSeconds;
    }

    public void evaluatePing(Trip trip, LocationPing ping) {
        if (trip == null || ping == null || ping.getPoint() == null) {
            return;
        }
        if (!"ACTIVE".equalsIgnoreCase(trip.getStatus())) {
            return;
        }
        // P10: Ignore noisy GPS jitter spikes with horizontal accuracy > 100m
        if (ping.getAccuracyM() != null && ping.getAccuracyM() > MAX_USABLE_ACCURACY_METERS) {
            return;
        }

        Point point = ping.getPoint();
        double lng = point.getX();
        double lat = point.getY();

        double offRouteMeters = tripRepository.computeOffRouteMeters(trip.getId(), lng, lat)
                .orElseGet(() -> geodesicPointToLineMeters(lat, lng, trip.getAssignedRoute()));

        if (offRouteMeters <= deviationMeters) {
            if (trip.getOffRouteSince() != null) {
                trip.setOffRouteSince(null);
                tripRepository.save(trip);
            }
            return;
        }

        Instant recordedAt = ping.getRecordedAt();
        if (trip.getOffRouteSince() == null) {
            trip.setOffRouteSince(recordedAt);
            tripRepository.save(trip);
            return;
        }

        if (!recordedAt.isBefore(trip.getOffRouteSince())) {
            long sustainedSec = Duration.between(trip.getOffRouteSince(), recordedAt).getSeconds();
            if (sustainedSec >= deviationSeconds) {
                String note = String.format(
                        Locale.ROOT,
                        "Sustained %.0fm off assigned route for %ds (vehicle %s)",
                        offRouteMeters,
                        sustainedSec,
                        trip.getVehicleNo()
                );
                incidentTriggerService.raise(
                        IncidentType.ROUTE_DEVIATION,
                        trip.getTouristId(),
                        trip.getId(),
                        lat,
                        lng,
                        note
                );
            }
        }
    }

    static double geodesicPointToLineMeters(double lat, double lng, LineString route) {
        if (route == null || route.getNumPoints() == 0) {
            return 0.0;
        }
        Coordinate[] coords = route.getCoordinates();
        if (coords.length == 1) {
            return haversineMeters(lat, lng, coords[0].y, coords[0].x);
        }
        double min = Double.MAX_VALUE;
        for (int i = 0; i < coords.length - 1; i++) {
            double d = pointToSegmentMeters(lat, lng, coords[i].y, coords[i].x, coords[i + 1].y, coords[i + 1].x);
            if (d < min) {
                min = d;
            }
        }
        return min;
    }

    private static double pointToSegmentMeters(double pLat, double pLng,
                                               double aLat, double aLng,
                                               double bLat, double bLng) {
        double meanLatRad = Math.toRadians((pLat + aLat + bLat) / 3.0);
        double cosLat = Math.cos(meanLatRad);
        double metersPerDegLat = Math.toRadians(1.0) * EARTH_RADIUS_METERS;
        double metersPerDegLng = metersPerDegLat * cosLat;

        double px = (pLng - aLng) * metersPerDegLng;
        double py = (pLat - aLat) * metersPerDegLat;
        double bx = (bLng - aLng) * metersPerDegLng;
        double by = (bLat - aLat) * metersPerDegLat;

        double segLenSq = bx * bx + by * by;
        if (segLenSq <= 1e-9) {
            return Math.hypot(px, py);
        }
        double t = Math.max(0.0, Math.min(1.0, (px * bx + py * by) / segLenSq));
        double projX = t * bx;
        double projY = t * by;
        return Math.hypot(px - projX, py - projY);
    }

    private static double haversineMeters(double lat1, double lng1, double lat2, double lng2) {
        double dLat = Math.toRadians(lat2 - lat1);
        double dLng = Math.toRadians(lng2 - lng1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(dLng / 2) * Math.sin(dLng / 2);
        return 2.0 * EARTH_RADIUS_METERS * Math.atan2(Math.sqrt(a), Math.sqrt(1.0 - a));
    }
}
