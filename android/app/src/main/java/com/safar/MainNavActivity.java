package com.safar;

import android.os.Bundle;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.Fragment;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.safar.trip.TripTrackingFragment;

public class MainNavActivity extends AppCompatActivity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main_nav);

        BottomNavigationView bottomNav = findViewById(R.id.bottom_navigation);
        bottomNav.setOnItemSelectedListener(item -> {
            Fragment selected = fragmentForNavId(item.getItemId());
            if (selected == null) return false;
            getSupportFragmentManager().beginTransaction()
                .replace(R.id.nav_host_container, selected)
                .commit();
            return true;
        });

        if (savedInstanceState == null) {
            bottomNav.setSelectedItemId(R.id.nav_trip);
        }
    }

    private Fragment fragmentForNavId(int itemId) {
        if (itemId == R.id.nav_digital_id) {
            return PlaceholderSlotFragment.newInstance("Digital ID", "Digital Tourist ID & QR slot (Member 1/2 integration).");
        } else if (itemId == R.id.nav_trip) {
            return new TripTrackingFragment();
        } else if (itemId == R.id.nav_sos) {
            return PlaceholderSlotFragment.newInstance("SOS", "Emergency SOS slot (Member 4 integration).");
        } else if (itemId == R.id.nav_alerts) {
            return PlaceholderSlotFragment.newInstance("Alerts", "Safety & geofence alerts slot (Member 3/4 integration).");
        }
        return null;
    }
}
