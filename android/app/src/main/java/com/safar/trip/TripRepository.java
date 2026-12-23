package com.safar.trip;

import com.safar.data.api.TrackingApi;

public class TripRepository {
    private final TrackingApi api;
    public TripRepository(TrackingApi api) { this.api = api; }
    public TrackingApi trackingApi() { return api; }
}
