package com.safar.trip;

import android.Manifest;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import com.safar.R;
import com.safar.data.api.RetrofitClient;
import com.safar.tracking.LocationTrackingService;
import com.safar.tracking.TrackingManager;
import com.safar.utils.PermissionHelper;

public class TripTrackingFragment extends Fragment {
    private TextView status;
    private EditText backendUrlInput;
    private TrackingManager trackingManager;

    private final ActivityResultLauncher<String[]> fineLocationLauncher =
        registerForActivityResult(new ActivityResultContracts.RequestMultiplePermissions(), result -> {
            if (PermissionHelper.hasLocation(requireContext())) {
                requestBackgroundOrNext();
            } else {
                status.setText("Location permission denied. Enable it in Settings to track.");
                Toast.makeText(requireContext(), "Location permission is required.", Toast.LENGTH_LONG).show();
            }
        });

    private final ActivityResultLauncher<String> backgroundPermissionLauncher =
        registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
            if (!granted) {
                Toast.makeText(requireContext(),
                    "Background location ('Allow all the time') is recommended for screen-off tracking.",
                    Toast.LENGTH_LONG).show();
            }
            requestNotificationOrStart();
        });

    private final ActivityResultLauncher<String> notificationPermissionLauncher =
        registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
            if (!granted) {
                Toast.makeText(requireContext(),
                    "Notifications permission is recommended to display the tracking status.",
                    Toast.LENGTH_LONG).show();
            }
            startServiceIfReady();
        });

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container, Bundle state) {
        View view = inflater.inflate(R.layout.fragment_trip_tracking, container, false);
        trackingManager = new TrackingManager(requireContext());
        status = view.findViewById(R.id.trackingStatus);
        backendUrlInput = view.findViewById(R.id.backendUrlInput);
        backendUrlInput.setText(RetrofitClient.getBaseUrl(requireContext()));

        Button saveUrl = view.findViewById(R.id.saveBackendUrl);
        Button start = view.findViewById(R.id.startTracking);
        Button stop = view.findViewById(R.id.stopTracking);
        Button flush = view.findViewById(R.id.flushQueue);
        Button battery = view.findViewById(R.id.batterySettings);

        saveUrl.setOnClickListener(v -> {
            RetrofitClient.setBaseUrl(requireContext(), backendUrlInput.getText().toString());
            Toast.makeText(requireContext(),
                "Backend URL set to " + RetrofitClient.getBaseUrl(requireContext()),
                Toast.LENGTH_SHORT).show();
        });

        start.setOnClickListener(v -> requestPermissionsAndStart());

        stop.setOnClickListener(v -> {
            requireContext().stopService(new Intent(requireContext(), LocationTrackingService.class));
            status.setText("Tracking stopped.");
        });

        flush.setOnClickListener(v -> {
            trackingManager.flushPendingAsync();
            Toast.makeText(requireContext(), "Flushing queued pings if online.", Toast.LENGTH_SHORT).show();
        });

        battery.setOnClickListener(v -> openBatteryOptimizationSettings());

        if (LocationTrackingService.isRunning()) {
            status.setText("Tracking service is already running.");
        }
        return view;
    }

    private void requestPermissionsAndStart() {
        if (!PermissionHelper.hasLocation(requireContext())) {
            fineLocationLauncher.launch(new String[] {
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION
            });
        } else {
            requestBackgroundOrNext();
        }
    }

    private void requestBackgroundOrNext() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
            && !PermissionHelper.hasBackgroundLocation(requireContext())) {
            backgroundPermissionLauncher.launch(Manifest.permission.ACCESS_BACKGROUND_LOCATION);
        } else {
            requestNotificationOrStart();
        }
    }

    private void requestNotificationOrStart() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
            && !PermissionHelper.hasNotifications(requireContext())) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS);
        } else {
            startServiceIfReady();
        }
    }

    private void startServiceIfReady() {
        if (!PermissionHelper.isLocationEnabled(requireContext())) {
            status.setText("Device location (GPS) is turned off. Please enable Location.");
            startActivity(new Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS));
            return;
        }
        if (LocationTrackingService.isRunning()) {
            status.setText("Tracking service is already running.");
            return;
        }
        Intent intent = new Intent(requireContext(), LocationTrackingService.class);
        ContextCompat.startForegroundService(requireContext(), intent);
        status.setText("Tracking service started. Keep location permission enabled.");
    }

    private void openBatteryOptimizationSettings() {
        Intent intent = new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS);
        if (intent.resolveActivity(requireContext().getPackageManager()) != null) {
            startActivity(intent);
        } else {
            Intent appSettings = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.fromParts("package", requireContext().getPackageName(), null));
            startActivity(appSettings);
        }
    }
}
