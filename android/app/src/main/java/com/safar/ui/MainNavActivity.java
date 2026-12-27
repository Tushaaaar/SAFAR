package com.safar.ui;

import android.os.Bundle;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.Fragment;

import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.safar.R;

public class MainNavActivity extends AppCompatActivity {

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main_nav);

        BottomNavigationView bottomNav = findViewById(R.id.bottom_nav);
        bottomNav.setOnItemSelectedListener(item -> {
            int id = item.getItemId();
            if (id == R.id.nav_digital_id) {
                showTab("com.safar.ui.DigitalIdFragment", "SAFAR Digital Tourist ID (Offline Signed QR)");
                return true;
            } else if (id == R.id.nav_bookings_otp) {
                showTab("com.safar.ui.TouristBookingsFragment", "Verified Bookings, Bike OTP & Razorpay Escrow");
                return true;
            } else if (id == R.id.nav_trip_tracking) {
                showTab("com.safar.ui.TripTrackingFragment", "Screen-Off Foreground GPS & Offline Queue");
                return true;
            } else if (id == R.id.nav_safety_alerts) {
                showTab("com.safar.ui.AlertsFragment", "One-Thumb SOS & Dual-PIN Coercion Shield");
                return true;
            }
            return false;
        });

        if (savedInstanceState == null) {
            bottomNav.setSelectedItemId(R.id.nav_digital_id);
        }
    }

    private void showTab(String fragmentClassName, String fallbackLabel) {
        Fragment fragment;
        try {
            Class<?> clazz = Class.forName(fragmentClassName);
            fragment = (Fragment) clazz.getDeclaredConstructor().newInstance();
        } catch (Exception ignored) {
            fragment = TabSlotFragment.newInstance(fallbackLabel);
        }
        getSupportFragmentManager()
                .beginTransaction()
                .replace(R.id.nav_host_container, fragment)
                .commit();
    }

    public static class TabSlotFragment extends Fragment {
        private static final String ARG_TITLE = "title";

        public static TabSlotFragment newInstance(String title) {
            TabSlotFragment f = new TabSlotFragment();
            Bundle args = new Bundle();
            args.putString(ARG_TITLE, title);
            f.setArguments(args);
            return f;
        }

        @Nullable
        @Override
        public View onCreateView(@NonNull LayoutInflater inflater,
                                 @Nullable ViewGroup container,
                                 @Nullable Bundle savedInstanceState) {
            TextView tv = new TextView(requireContext());
            tv.setGravity(Gravity.CENTER);
            tv.setPadding(48, 48, 48, 48);
            tv.setTextSize(16f);
            String title = getArguments() != null ? getArguments().getString(ARG_TITLE, "SAFAR") : "SAFAR";
            tv.setText(title);
            return tv;
        }
    }
}
