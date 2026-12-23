package com.safar.tracking;

import android.annotation.SuppressLint;
import android.content.Context;
import android.location.Location;
import com.google.android.gms.location.*;
import java.util.function.Consumer;

public class LocationHelper {
    private final FusedLocationProviderClient client;
    public LocationHelper(Context context) {
        client = LocationServices.getFusedLocationProviderClient(context);
    }
    @SuppressLint("MissingPermission")
    public void getLastLocation(Consumer<Location> callback) {
        client.getLastLocation().addOnSuccessListener(callback::accept);
    }
    @SuppressLint("MissingPermission")
    public void requestUpdates(LocationCallback callback) {
        LocationRequest request = new LocationRequest.Builder(
            Priority.PRIORITY_HIGH_ACCURACY, 15_000L)
            .setMinUpdateIntervalMillis(10_000L)
            .setWaitForAccurateLocation(false).build();
        client.requestLocationUpdates(request, callback, android.os.Looper.getMainLooper());
    }
    public void removeUpdates(LocationCallback callback) { client.removeLocationUpdates(callback); }
}
