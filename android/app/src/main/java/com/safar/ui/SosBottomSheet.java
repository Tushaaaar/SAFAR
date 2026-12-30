package com.safar.ui;

import android.graphics.Color;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.android.material.bottomsheet.BottomSheetDialogFragment;
import com.safar.net.ApiClient;

import java.util.HashMap;
import java.util.Map;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class SosBottomSheet extends BottomSheetDialogFragment {

    private static final long HOLD_DURATION_MS = 2_000L;
    private final Handler holdHandler = new Handler(Looper.getMainLooper());
    private Runnable pendingTrigger;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        LinearLayout root = new LinearLayout(requireContext());
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(48, 40, 48, 56);

        TextView title = new TextView(requireContext());
        title.setText("Emergency SOS — Press & Hold 2 Seconds");
        title.setTextSize(19f);
        root.addView(title);

        TextView hint = new TextView(requireContext());
        hint.setPadding(0, 12, 0, 24);
        hint.setText("Dispatches Meghalaya Police / Medical Command (<1s STOMP) and freezes active operator escrow (P13).");
        root.addView(hint);

        Button policeBtn = buildHoldButton("HOLD 2s — SOS POLICE EMERGENCY", "SOS_POLICE", "#DC2626");
        root.addView(policeBtn);

        Button ambulanceBtn = buildHoldButton("HOLD 2s — SOS MEDICAL / AMBULANCE", "SOS_AMBULANCE", "#D97706");
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        );
        params.topMargin = 20;
        root.addView(ambulanceBtn, params);

        return root;
    }

    private Button buildHoldButton(String label, String sosType, String hexColor) {
        Button btn = new Button(requireContext());
        btn.setText(label);
        btn.setMinHeight(168); // >= 56dp high-stress thumb target
        btn.setBackgroundColor(Color.parseColor(hexColor));
        btn.setTextColor(Color.WHITE);

        btn.setOnTouchListener((v, event) -> {
            int action = event.getActionMasked();
            if (action == MotionEvent.ACTION_DOWN) {
                pendingTrigger = () -> dispatchSos(sosType);
                holdHandler.postDelayed(pendingTrigger, HOLD_DURATION_MS);
                return true;
            } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                if (pendingTrigger != null) {
                    holdHandler.removeCallbacks(pendingTrigger);
                    pendingTrigger = null;
                }
                v.performClick();
                return true;
            }
            return false;
        });
        return btn;
    }

    private void dispatchSos(String sosType) {
        Map<String, Object> body = new HashMap<>();
        body.put("type", sosType);
        body.put("lat", 25.5788);
        body.put("lng", 91.8933);
        body.put("note", "Android 2-second hold emergency " + sosType);

        ApiClient.get(requireContext()).triggerSos(body)
                .enqueue(new Callback<Map<String, Object>>() {
                    @Override
                    public void onResponse(Call<Map<String, Object>> call, Response<Map<String, Object>> response) {
                        if (!isAdded()) return;
                        if (response.isSuccessful()) {
                            Toast.makeText(requireContext(), sosType + " dispatched & operator escrow placed ON_HOLD_SAFETY", Toast.LENGTH_LONG).show();
                            dismissAllowingStateLoss();
                        } else {
                            Toast.makeText(requireContext(), "SOS error (HTTP " + response.code() + ")", Toast.LENGTH_LONG).show();
                        }
                    }

                    @Override
                    public void onFailure(Call<Map<String, Object>> call, Throwable t) {
                        if (isAdded()) {
                            Toast.makeText(requireContext(), "Offline — dial 112 emergency fallback", Toast.LENGTH_LONG).show();
                        }
                    }
                });
    }

    @Override
    public void onDestroyView() {
        if (pendingTrigger != null) {
            holdHandler.removeCallbacks(pendingTrigger);
        }
        super.onDestroyView();
    }
}
