package com.safar.tracking;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.location.Location;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.NetworkRequest;
import android.os.Build;
import android.os.IBinder;
import androidx.annotation.Nullable;
import androidx.core.app.NotificationCompat;
import com.google.android.gms.location.LocationAvailability;
import com.google.android.gms.location.LocationCallback;
import com.google.android.gms.location.LocationResult;
import com.safar.utils.PermissionHelper;

public class LocationTrackingService extends Service {
    public static final String EXTRA_TRIP_ID = "extra_trip_id";
    private static final String CHANNEL = "safar_location_tracking";
    private static final int NOTIFICATION_ID = 31;
    private static volatile boolean running = false;

    private LocationHelper helper;
    private TrackingManager manager;
    private String activeTripId;
    private boolean updatesRegistered = false;
    private ConnectivityManager connectivityManager;
    private ConnectivityManager.NetworkCallback networkCallback;

    private final LocationCallback callback = new LocationCallback() {
        @Override
        public void onLocationResult(LocationResult result) {
            if (result == null) return;
            for (Location location : result.getLocations()) {
                if (location == null) continue;
                float accuracy = location.hasAccuracy() ? location.getAccuracy() : 0f;
                float speed = location.hasSpeed() ? location.getSpeed() : 0f;
                long time = location.getTime() > 0 ? location.getTime() : System.currentTimeMillis();
                manager.accept(new LocationPing(
                    location.getLatitude(),
                    location.getLongitude(),
                    accuracy,
                    speed,
                    time,
                    activeTripId
                ));
            }
        }

        @Override
        public void onLocationAvailability(LocationAvailability availability) {
            if (availability != null && !availability.isLocationAvailable()) {
                updateNotification("Location unavailable. Waiting for GPS signal...");
            } else {
                updateNotification("Location tracking is active");
            }
        }
    };

    public static boolean isRunning() {
        return running;
    }

    @Override
    public void onCreate() {
        super.onCreate();
        running = true;
        createChannel();
        Notification notification = buildNotification("Location tracking is active");
        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION);
        } else {
            startForeground(NOTIFICATION_ID, notification);
        }
        manager = new TrackingManager(this);
        helper = new LocationHelper(this);
        registerNetworkFlushCallback();
    }

    private void registerNetworkFlushCallback() {
        connectivityManager = getSystemService(ConnectivityManager.class);
        if (connectivityManager == null) {
            return;
        }
        networkCallback = new ConnectivityManager.NetworkCallback() {
            @Override
            public void onAvailable(Network network) {
                if (manager != null) {
                    manager.flushPendingAsync();
                }
            }
        };
        NetworkRequest request = new NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build();
        try {
            connectivityManager.registerNetworkCallback(request, networkCallback);
        } catch (SecurityException ignored) {
            // ACCESS_NETWORK_STATE is declared in the manifest; ignore if restricted by OEM.
        }
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && intent.hasExtra(EXTRA_TRIP_ID)) {
            activeTripId = intent.getStringExtra(EXTRA_TRIP_ID);
        }
        if (!PermissionHelper.hasLocation(this)) {
            stopSelf();
            return START_NOT_STICKY;
        }
        if (!updatesRegistered) {
            try {
                helper.requestUpdates(callback);
                updatesRegistered = true;
            } catch (SecurityException ex) {
                stopSelf();
                return START_NOT_STICKY;
            }
        }
        return START_STICKY;
    }

    private Notification buildNotification(String text) {
        return new NotificationCompat.Builder(this, CHANNEL)
            .setContentTitle("SAFAR trip tracking")
            .setContentText(text)
            .setSmallIcon(android.R.drawable.ic_menu_mylocation)
            .setOngoing(true)
            .build();
    }

    private void updateNotification(String text) {
        NotificationManager nm = getSystemService(NotificationManager.class);
        if (nm != null) {
            nm.notify(NOTIFICATION_ID, buildNotification(text));
        }
    }

    private void createChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel channel = new NotificationChannel(
                CHANNEL,
                "Location tracking",
                NotificationManager.IMPORTANCE_LOW
            );
            NotificationManager nm = getSystemService(NotificationManager.class);
            if (nm != null) {
                nm.createNotificationChannel(channel);
            }
        }
    }

    @Override
    public void onDestroy() {
        running = false;
        updatesRegistered = false;
        if (helper != null) {
            helper.removeUpdates(callback);
        }
        if (connectivityManager != null && networkCallback != null) {
            try {
                connectivityManager.unregisterNetworkCallback(networkCallback);
            } catch (IllegalArgumentException ignored) {
                // Callback was not registered.
            }
        }
        super.onDestroy();
    }

    @Nullable
    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
