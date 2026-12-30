package com.safar.service;

import android.Manifest;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ServiceInfo;
import android.location.Location;
import android.os.IBinder;
import android.os.Looper;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.app.NotificationCompat;
import androidx.core.app.ServiceCompat;
import androidx.core.content.ContextCompat;

import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationCallback;
import com.google.android.gms.location.LocationRequest;
import com.google.android.gms.location.LocationResult;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.location.Priority;
import com.safar.storage.OfflinePingQueue;

public class LocationTrackingService extends Service {

    public static final String ACTION_START = "com.safar.action.START_GPS";
    public static final String ACTION_STOP = "com.safar.action.STOP_GPS";

    private static final String CHANNEL_ID = "safar_corridor_gps_channel";
    private static final int NOTIF_ID = 3301;
    private static volatile boolean running = false;

    private FusedLocationProviderClient fusedLocationClient;
    private OfflinePingQueue offlinePingQueue;
    private LocationCallback locationCallback;

    public static boolean isRunning() {
        return running;
    }

    @Override
    public void onCreate() {
        super.onCreate();
        ensureNotificationChannel();
        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this);
        offlinePingQueue = new OfflinePingQueue(this);
        locationCallback = new LocationCallback() {
            @Override
            public void onLocationResult(@NonNull LocationResult result) {
                Location loc = result.getLastLocation();
                if (loc != null) {
                    offlinePingQueue.enqueueAndTryFlush(
                            loc.getLatitude(),
                            loc.getLongitude(),
                            loc.getAccuracy(),
                            loc.getSpeed(),
                            null
                    );
                }
            }
        };
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && ACTION_STOP.equals(intent.getAction())) {
            stopTrackingAndSelf();
            return START_NOT_STICKY;
        }

        // Android 14-16 (targetSdk 36) guard: verify ACCESS_FINE_LOCATION before ServiceCompat.startForeground
        int finePerm = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION);
        if (finePerm != PackageManager.PERMISSION_GRANTED) {
            running = false;
            stopSelf();
            return START_NOT_STICKY;
        }

        Notification notification = new NotificationCompat.Builder(this, CHANNEL_ID)
                .setContentTitle("SAFAR Corridor Safety Telemetry Active")
                .setContentText("Screen-off hill corridor GPS & dead-zone Room queue active (15s interval)")
                .setSmallIcon(android.R.drawable.ic_menu_mylocation)
                .setOngoing(true)
                .build();

        ServiceCompat.startForeground(
                this,
                NOTIF_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
        );

        beginLocationUpdates();
        running = true;
        return START_STICKY;
    }

    private void beginLocationUpdates() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                != PackageManager.PERMISSION_GRANTED) {
            return;
        }
        LocationRequest request = new LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 15_000L)
                .setMinUpdateIntervalMillis(10_000L)
                .build();
        fusedLocationClient.requestLocationUpdates(request, locationCallback, Looper.getMainLooper());
    }

    private void stopTrackingAndSelf() {
        running = false;
        if (fusedLocationClient != null && locationCallback != null) {
            fusedLocationClient.removeLocationUpdates(locationCallback);
        }
        stopForeground(STOP_FOREGROUND_REMOVE);
        stopSelf();
    }

    @Override
    public void onDestroy() {
        running = false;
        if (fusedLocationClient != null && locationCallback != null) {
            fusedLocationClient.removeLocationUpdates(locationCallback);
        }
        super.onDestroy();
    }

    @Nullable
    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    private void ensureNotificationChannel() {
        NotificationManager nm = getSystemService(NotificationManager.class);
        if (nm == null) return;
        NotificationChannel channel = new NotificationChannel(
                CHANNEL_ID,
                "SAFAR Corridor Safety Tracking",
                NotificationManager.IMPORTANCE_LOW
        );
        nm.createNotificationChannel(channel);
    }
}
