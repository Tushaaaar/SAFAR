package com.safar.geofence.service;

import org.springframework.stereotype.Service;

@Service
public class DeviationTracker {
    // Day 1 foundation only. Route-deviation calculation is scheduled for the next implementation phase.
    public boolean isDeviationDetected(double distanceFromRouteMeters, double allowedMeters) {
        if (distanceFromRouteMeters < 0 || allowedMeters < 0)
            throw new IllegalArgumentException("Distances cannot be negative");
        return distanceFromRouteMeters > allowedMeters;
    }
}
