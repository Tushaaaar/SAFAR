package com.safar.data.model;

import java.time.Instant;

public class LocationPingRequest {
    public String clientPingId;
    public String tripId;
    public Double lat;
    public Double lng;
    public Float accuracyM;
    public Float speedMps;
    public String recordedAt;

    public LocationPingRequest(String clientPingId, String tripId, double lat, double lng,
                               float accuracyM, float speedMps, long recordedAtMillis) {
        this.clientPingId = clientPingId;
        this.tripId = tripId;
        this.lat = lat;
        this.lng = lng;
        this.accuracyM = accuracyM;
        this.speedMps = speedMps;
        this.recordedAt = Instant.ofEpochMilli(recordedAtMillis).toString();
    }
}
