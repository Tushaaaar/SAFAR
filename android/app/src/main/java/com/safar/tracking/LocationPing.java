package com.safar.tracking;

import java.util.UUID;

public class LocationPing {
    public final String clientPingId;
    public final String tripId;
    public final double latitude;
    public final double longitude;
    public final float accuracyM;
    public final float speedMps;
    public final long recordedAt;

    public LocationPing(double latitude, double longitude, float accuracyM, float speedMps,
                        long recordedAt, String tripId) {
        this.clientPingId = UUID.randomUUID().toString();
        this.tripId = tripId;
        this.latitude = latitude;
        this.longitude = longitude;
        this.accuracyM = accuracyM;
        this.speedMps = speedMps;
        this.recordedAt = recordedAt;
    }
}
