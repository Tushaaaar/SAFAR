package com.safar.ui;

import android.app.Dialog;
import android.os.Bundle;
import android.text.InputType;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.DialogFragment;

import com.safar.net.ApiClient;

import java.util.HashMap;
import java.util.Map;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class PinSettingsFragment extends DialogFragment {

    @NonNull
    @Override
    public Dialog onCreateDialog(@Nullable Bundle savedInstanceState) {
        LinearLayout layout = new LinearLayout(requireContext());
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(48, 32, 48, 16);

        EditText currentSafe = buildPinField("Current Safe PIN (e.g. 1234)");
        EditText newSafe = buildPinField("New Safe PIN (4-6 digits)");
        EditText newDistress = buildPinField("New Silent-Distress PIN (4-6 digits)");

        layout.addView(currentSafe);
        layout.addView(newSafe);
        layout.addView(newDistress);

        return new AlertDialog.Builder(requireContext())
                .setTitle("Rotate Safe & Silent-Distress Dual-PINs")
                .setView(layout)
                .setPositiveButton("Update PINs", (d, w) -> {
                    String cur = currentSafe.getText().toString().trim();
                    String safe = newSafe.getText().toString().trim();
                    String dist = newDistress.getText().toString().trim();
                    savePins(cur, safe, dist);
                })
                .setNegativeButton("Cancel", null)
                .create();
    }

    private EditText buildPinField(String hint) {
        EditText et = new EditText(requireContext());
        et.setHint(hint);
        et.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        return et;
    }

    private void savePins(String currentSafe, String newSafe, String newDistress) {
        if (newSafe.equals(newDistress)) {
            Toast.makeText(requireContext(), "Safe PIN and Distress PIN must be distinct", Toast.LENGTH_LONG).show();
            return;
        }
        Map<String, String> body = new HashMap<>();
        body.put("currentSafePin", currentSafe);
        body.put("newSafePin", newSafe);
        body.put("newDistressPin", newDistress);

        ApiClient.get(requireContext()).updateDualPins(body)
                .enqueue(new Callback<Map<String, Object>>() {
                    @Override
                    public void onResponse(Call<Map<String, Object>> call, Response<Map<String, Object>> response) {
                        if (getContext() == null) return;
                        if (response.isSuccessful()) {
                            Toast.makeText(getContext(), "Dual-PINs rotated securely", Toast.LENGTH_SHORT).show();
                        } else {
                            Toast.makeText(getContext(), "PIN update rejected (check current Safe PIN)", Toast.LENGTH_LONG).show();
                        }
                    }

                    @Override
                    public void onFailure(Call<Map<String, Object>> call, Throwable t) {
                        if (getContext() != null) {
                            Toast.makeText(getContext(), "Network error: " + t.getMessage(), Toast.LENGTH_SHORT).show();
                        }
                    }
                });
    }
}
