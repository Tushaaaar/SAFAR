package com.safar.ui;

import android.graphics.Bitmap;
import android.os.Bundle;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.google.zxing.BarcodeFormat;
import com.journeyapps.barcodescanner.BarcodeEncoder;
import com.safar.net.ApiClient;
import com.safar.net.SafarApiService;
import com.safar.net.SessionManager;

import java.util.Collections;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class DigitalIdFragment extends Fragment {

    private SessionManager sessionManager;
    private ImageView qrImageView;
    private TextView identitySummary;
    private SafetyTrustCard trustCard;
    private float previousBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        sessionManager = new SessionManager(requireContext());

        ScrollView scroll = new ScrollView(requireContext());
        LinearLayout root = new LinearLayout(requireContext());
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER_HORIZONTAL);
        root.setPadding(40, 36, 40, 36);

        TextView header = new TextView(requireContext());
        header.setText("Zero-PII Digital Tourist ID (100% Offline Signed QR)");
        header.setTextSize(18f);
        root.addView(header);

        qrImageView = new ImageView(requireContext());
        qrImageView.setPadding(0, 28, 0, 20);
        root.addView(qrImageView);

        identitySummary = new TextView(requireContext());
        identitySummary.setPadding(0, 0, 0, 20);
        root.addView(identitySummary);

        Button boostBtn = new Button(requireContext());
        boostBtn.setText("Boost Screen Brightness for Booth/Hotel Scan");
        boostBtn.setOnClickListener(v -> boostScreenBrightness());
        root.addView(boostBtn);

        Button consentBtn = new Button(requireContext());
        consentBtn.setText("Toggle Corridor GPS Tracking Consent");
        consentBtn.setOnClickListener(v -> toggleTrackingConsent());
        root.addView(consentBtn);

        trustCard = new SafetyTrustCard(requireContext());
        LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        );
        cardParams.topMargin = 24;
        root.addView(trustCard, cardParams);

        scroll.addView(root);

        // Render immediately from offline cache, then refresh from live server if reachable
        renderFromCache();
        syncProfileFromServer();
        return scroll;
    }

    private void renderFromCache() {
        String qrToken = sessionManager.getCachedQrToken();
        try {
            BarcodeEncoder encoder = new BarcodeEncoder();
            Bitmap bitmap = encoder.encodeBitmap(qrToken, BarcodeFormat.QR_CODE, 560, 560);
            qrImageView.setImageBitmap(bitmap);
        } catch (Exception ignored) {
            // Fallback text remains visible
        }

        identitySummary.setText(
                "Tourist Code: " + sessionManager.getTouristCode() + "\n"
                        + "Verified Name: " + sessionManager.getFullName() + "\n"
                        + "Signed HMAC Token Ready Offline"
        );
        trustCard.bindStatus(sessionManager.getChainStatus(), sessionManager.hasTrackingConsent());
    }

    private void syncProfileFromServer() {
        ApiClient.get(requireContext()).getTouristSelfProfile()
                .enqueue(new Callback<SafarApiService.TouristProfileDto>() {
                    @Override
                    public void onResponse(Call<SafarApiService.TouristProfileDto> call,
                                           Response<SafarApiService.TouristProfileDto> response) {
                        if (!isAdded() || !response.isSuccessful() || response.body() == null) {
                            return;
                        }
                        SafarApiService.TouristProfileDto p = response.body();
                        sessionManager.cacheOfflineTouristPass(
                                p.touristCode,
                                p.fullName,
                                p.qrToken != null ? p.qrToken : sessionManager.getCachedQrToken(),
                                p.chainSyncStatus,
                                p.trackingConsent
                        );
                        renderFromCache();
                    }

                    @Override
                    public void onFailure(Call<SafarApiService.TouristProfileDto> call, Throwable t) {
                        // Offline mode continues using cached signed QR token seamlessly
                    }
                });
    }

    private void toggleTrackingConsent() {
        boolean target = !sessionManager.hasTrackingConsent();
        ApiClient.get(requireContext())
                .updateTrackingConsent(Collections.singletonMap("trackingConsent", target))
                .enqueue(new Callback<SafarApiService.TouristProfileDto>() {
                    @Override
                    public void onResponse(Call<SafarApiService.TouristProfileDto> call,
                                           Response<SafarApiService.TouristProfileDto> response) {
                        if (!isAdded()) return;
                        if (response.isSuccessful() && response.body() != null) {
                            SafarApiService.TouristProfileDto p = response.body();
                            sessionManager.cacheOfflineTouristPass(
                                    p.touristCode,
                                    p.fullName,
                                    p.qrToken != null ? p.qrToken : sessionManager.getCachedQrToken(),
                                    p.chainSyncStatus,
                                    p.trackingConsent
                            );
                            renderFromCache();
                            Toast.makeText(requireContext(), "Tracking consent updated", Toast.LENGTH_SHORT).show();
                        }
                    }

                    @Override
                    public void onFailure(Call<SafarApiService.TouristProfileDto> call, Throwable t) {
                        if (isAdded()) {
                            Toast.makeText(requireContext(), "Offline — cannot update consent right now", Toast.LENGTH_SHORT).show();
                        }
                    }
                });
    }

    private void boostScreenBrightness() {
        if (getActivity() == null) return;
        WindowManager.LayoutParams lp = getActivity().getWindow().getAttributes();
        previousBrightness = lp.screenBrightness;
        lp.screenBrightness = 1.0f;
        getActivity().getWindow().setAttributes(lp);
    }

    @Override
    public void onDestroyView() {
        if (getActivity() != null && previousBrightness != WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE) {
            WindowManager.LayoutParams lp = getActivity().getWindow().getAttributes();
            lp.screenBrightness = previousBrightness;
            getActivity().getWindow().setAttributes(lp);
        }
        super.onDestroyView();
    }
}
