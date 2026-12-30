package com.safar.ui;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.provider.Settings;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;

import com.safar.service.LocationTrackingService;
import com.safar.storage.OfflinePingQueue;

import org.osmdroid.config.Configuration;
import org.osmdroid.tileprovider.tilesource.TileSourceFactory;
import org.osmdroid.util.GeoPoint;
import org.osmdroid.views.MapView;

public class TripTrackingFragment extends Fragment {

    private MapView mapView;
    private TextView statusLabel;
    private TextView queueLabel;
    private OfflinePingQueue offlinePingQueue;

    private final ActivityResultLauncher<String> permissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
                if (granted) {
                    startForegroundGps();
                } else {
                    Toast.makeText(requireContext(), "Location permission is required for corridor safety tracking", Toast.LENGTH_LONG).show();
                }
            });

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        // Mandatory osmdroid User-Agent setup BEFORE creating MapView to prevent HTTP 403 grey tiles
        Configuration.getInstance().setUserAgentValue(requireContext().getPackageName());

        offlinePingQueue = new OfflinePingQueue(requireContext());

        LinearLayout root = new LinearLayout(requireContext());
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(32, 24, 32, 24);

        TextView header = new TextView(requireContext());
        header.setText("Corridor Live GPS & Dead-Zone Offline Queue (P9)");
        header.setTextSize(18f);
        root.addView(header);

        statusLabel = new TextView(requireContext());
        statusLabel.setPadding(0, 12, 0, 8);
        root.addView(statusLabel);

        queueLabel = new TextView(requireContext());
        queueLabel.setPadding(0, 0, 0, 16);
        root.addView(queueLabel);

        LinearLayout controls = new LinearLayout(requireContext());
        controls.setOrientation(LinearLayout.HORIZONTAL);

        Button startBtn = new Button(requireContext());
        startBtn.setText("Start 15s GPS");
        startBtn.setOnClickListener(v -> ensurePermissionAndStart());
        controls.addView(startBtn);

        Button stopBtn = new Button(requireContext());
        stopBtn.setText("Stop GPS");
        stopBtn.setOnClickListener(v -> stopForegroundGps());
        controls.addView(stopBtn);

        Button flushBtn = new Button(requireContext());
        flushBtn.setText("Flush Queue");
        flushBtn.setOnClickListener(v -> flushOfflineQueue());
        controls.addView(flushBtn);

        root.addView(controls);

        Button batteryBtn = new Button(requireContext());
        batteryBtn.setText("Battery Optimization Settings (5-Min Locked Screen)");
        batteryBtn.setOnClickListener(v -> {
            Intent settingsIntent = new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS);
            startActivity(settingsIntent);
        });
        root.addView(batteryBtn);

        mapView = new MapView(requireContext());
        mapView.setTileSource(TileSourceFactory.MAPNIK);
        mapView.setMultiTouchControls(true);
        mapView.getController().setZoom(12.5);
        mapView.getController().setCenter(new GeoPoint(25.5788, 91.8933));

        LinearLayout.LayoutParams mapParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                0,
                1f
        );
        mapParams.topMargin = 16;
        root.addView(mapView, mapParams);

        refreshLabels();
        return root;
    }

    private void ensurePermissionAndStart() {
        if (ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED) {
            startForegroundGps();
        } else {
            permissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION);
        }
    }

    private void startForegroundGps() {
        Intent serviceIntent = new Intent(requireContext(), LocationTrackingService.class);
        serviceIntent.setAction(LocationTrackingService.ACTION_START);
        ContextCompat.startForegroundService(requireContext(), serviceIntent);
        statusLabel.setText("Foreground Telemetry: ACTIVE (Screen-Off Protected)");
    }

    private void stopForegroundGps() {
        Intent serviceIntent = new Intent(requireContext(), LocationTrackingService.class);
        serviceIntent.setAction(LocationTrackingService.ACTION_STOP);
        requireContext().startService(serviceIntent);
        statusLabel.setText("Foreground Telemetry: PAUSED");
    }

    private void flushOfflineQueue() {
        offlinePingQueue.flushAsync((remaining, msg) -> {
            if (isAdded()) {
                requireActivity().runOnUiThread(() -> queueLabel.setText(msg));
            }
        });
    }

    private void refreshLabels() {
        statusLabel.setText(LocationTrackingService.isRunning()
                ? "Foreground Telemetry: ACTIVE (Screen-Off Protected)"
                : "Foreground Telemetry: PAUSED");
        offlinePingQueue.countAsync((remaining, msg) -> {
            if (isAdded()) {
                requireActivity().runOnUiThread(() -> queueLabel.setText(msg));
            }
        });
    }

    @Override
    public void onResume() {
        super.onResume();
        if (mapView != null) {
            mapView.onResume();
        }
        refreshLabels();
    }

    @Override
    public void onPause() {
        if (mapView != null) {
            mapView.onPause();
        }
        super.onPause();
    }
}
