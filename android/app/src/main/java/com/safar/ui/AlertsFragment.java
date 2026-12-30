package com.safar.ui;

import android.graphics.Color;
import android.os.Bundle;
import android.text.InputType;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.safar.net.ApiClient;
import com.safar.net.SafarApiService;

import java.util.Collections;
import java.util.List;
import java.util.Map;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class AlertsFragment extends Fragment {

    private LinearLayout alertsContainer;
    private TextView calmStatusBanner;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        ScrollView scroll = new ScrollView(requireContext());
        LinearLayout root = new LinearLayout(requireContext());
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(40, 32, 40, 40);

        Button sosLaunchBtn = new Button(requireContext());
        sosLaunchBtn.setText("OPEN ONE-THUMB EMERGENCY SOS SHEET");
        sosLaunchBtn.setMinHeight(168);
        sosLaunchBtn.setBackgroundColor(Color.parseColor("#DC2626"));
        sosLaunchBtn.setTextColor(Color.WHITE);
        sosLaunchBtn.setOnClickListener(v ->
                new SosBottomSheet().show(getParentFragmentManager(), "safar_sos_sheet")
        );
        root.addView(sosLaunchBtn);

        Button pinSettingsBtn = new Button(requireContext());
        pinSettingsBtn.setText("Configure Safe & Silent-Distress Dual-PINs");
        pinSettingsBtn.setOnClickListener(v ->
                new PinSettingsFragment().show(getParentFragmentManager(), "safar_pin_settings")
        );
        root.addView(pinSettingsBtn);

        calmStatusBanner = new TextView(requireContext());
        calmStatusBanner.setPadding(24, 20, 24, 20);
        calmStatusBanner.setBackgroundColor(Color.parseColor("#F0FDF4"));
        calmStatusBanner.setTextColor(Color.parseColor("#15803D"));
        calmStatusBanner.setVisibility(View.GONE);
        root.addView(calmStatusBanner);

        TextView listHeader = new TextView(requireContext());
        listHeader.setText("Active Safety Check Prompts");
        listHeader.setTextSize(17f);
        listHeader.setPadding(0, 28, 0, 12);
        root.addView(listHeader);

        Button refreshBtn = new Button(requireContext());
        refreshBtn.setText("Refresh Safety Prompts");
        refreshBtn.setOnClickListener(v -> loadAlerts());
        root.addView(refreshBtn);

        alertsContainer = new LinearLayout(requireContext());
        alertsContainer.setOrientation(LinearLayout.VERTICAL);
        root.addView(alertsContainer);

        scroll.addView(root);
        loadAlerts();
        return scroll;
    }

    private void loadAlerts() {
        ApiClient.get(requireContext()).getActiveAlerts()
                .enqueue(new Callback<List<SafarApiService.TouristAlertDto>>() {
                    @Override
                    public void onResponse(Call<List<SafarApiService.TouristAlertDto>> call,
                                           Response<List<SafarApiService.TouristAlertDto>> response) {
                        if (!isAdded() || !response.isSuccessful() || response.body() == null) return;
                        alertsContainer.removeAllViews();
                        List<SafarApiService.TouristAlertDto> list = response.body();
                        if (list.isEmpty()) {
                            TextView empty = new TextView(requireContext());
                            empty.setPadding(0, 16, 0, 16);
                            empty.setText("All clear — no pending safety prompts.");
                            alertsContainer.addView(empty);
                            return;
                        }
                        for (SafarApiService.TouristAlertDto alert : list) {
                            alertsContainer.addView(buildAlertCard(alert));
                        }
                    }

                    @Override
                    public void onFailure(Call<List<SafarApiService.TouristAlertDto>> call, Throwable t) {
                        // Non-fatal offline state
                    }
                });
    }

    private View buildAlertCard(SafarApiService.TouristAlertDto alert) {
        LinearLayout card = new LinearLayout(requireContext());
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(24, 20, 24, 20);
        card.setBackgroundColor(Color.parseColor("#FFFBEB"));

        TextView title = new TextView(requireContext());
        title.setText(alert.type + " — Please confirm you are safe");
        card.addView(title);

        EditText pinInput = new EditText(requireContext());
        pinInput.setHint("Enter PIN");
        pinInput.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        card.addView(pinInput);

        Button ackBtn = new Button(requireContext());
        ackBtn.setText("Confirm PIN");
        ackBtn.setOnClickListener(v -> submitCamouflagedPin(alert.incidentId, pinInput.getText().toString().trim()));
        card.addView(ackBtn);

        return card;
    }

    private void submitCamouflagedPin(String incidentId, String pin) {
        if (pin.isEmpty()) return;
        ApiClient.get(requireContext())
                .acknowledgeAlertWithPin(incidentId, Collections.singletonMap("pin", pin))
                .enqueue(new Callback<Map<String, Object>>() {
                    @Override
                    public void onResponse(Call<Map<String, Object>> call, Response<Map<String, Object>> response) {
                        if (!isAdded()) return;
                        if (response.isSuccessful()) {
                            // SEC-4 / P12: Identical calm green confirmation whether Safe PIN or Coerced Distress PIN was entered!
                            calmStatusBanner.setText("Safety check acknowledged. Thank you — have a pleasant journey.");
                            calmStatusBanner.setVisibility(View.VISIBLE);
                            loadAlerts();
                        } else {
                            Toast.makeText(requireContext(), "Invalid PIN (" + response.code() + ")", Toast.LENGTH_SHORT).show();
                        }
                    }

                    @Override
                    public void onFailure(Call<Map<String, Object>> call, Throwable t) {
                        if (isAdded()) {
                            Toast.makeText(requireContext(), "Network error submitting PIN", Toast.LENGTH_SHORT).show();
                        }
                    }
                });
    }
}
