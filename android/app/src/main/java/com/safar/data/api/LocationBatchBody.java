package com.safar.data.api;

import com.safar.data.model.LocationPingRequest;
import java.util.List;

public class LocationBatchBody {
    public List<LocationPingRequest> pings;

    public LocationBatchBody(List<LocationPingRequest> pings) {
        this.pings = pings;
    }
}
