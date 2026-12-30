package com.safar.ui;

import android.graphics.Color;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.safar.net.ApiClient;
import com.safar.net.SafarApiService;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class CheckInOtpFragment extends Fragment {

    private TextView otpValueView;
    private TextView otpMetaView;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        LinearLayout box = new LinearLayout(requireContext());
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(32, 24, 32, 24);
        box.setBackgroundColor(Color.parseColor("#FFFBEB"));

        TextView title = new TextView(requireContext());
        title.setText("Dual-Factor 6-Digit Bike Rental OTP (P4 Escrow Lock)");
        title.setTextSize(15f);
        box.addView(title);

        otpValueView = new TextView(requireContext());
        otpValueView.setTextSize(26f);
        otpValueView.setTextColor(Color.parseColor("#0F766E"));
        otpValueView.setPadding(0, 12, 0, 6);
        otpValueView.setText("------");
        box.addView(otpValueView);

        otpMetaView = new TextView(requireContext());
        otpMetaView.setText("Tap Refresh OTP when rental operator initiates handover.");
        box.addView(otpMetaView);

        Button refreshBtn = new Button(requireContext());
        refreshBtn.setText("Refresh Active 6-Digit OTP");
        refreshBtn.setOnClickListener(v -> fetchActiveOtp());
        box.addView(refreshBtn);

        fetchActiveOtp();
        return box;
    }

    public void fetchActiveOtp() {
        ApiClient.get(requireContext()).getActiveBikeOtp()
                .enqueue(new Callback<SafarApiService.ActiveOtpDto>() {
                    @Override
                    public void onResponse(Call<SafarApiService.ActiveOtpDto> call,
                                           Response<SafarApiService.ActiveOtpDto> response) {
                        if (!isAdded()) return;
                        if (response.code() == 204 || response.body() == null) {
                            otpValueView.setText("No Active OTP");
                            otpMetaView.setText("Share OTP only after inspecting rental bike.");
                            return;
                        }
                        SafarApiService.ActiveOtpDto otp = response.body();
                        otpValueView.setText(otp.otpCode);
                        otpMetaView.setText("Purpose: " + otp.purpose + " · Expires: " + otp.expiresAt);
                    }

                    @Override
                    public void onFailure(Call<SafarApiService.ActiveOtpDto> call, Throwable t) {
                        if (isAdded()) {
                            otpMetaView.setText("Could not check OTP: " + t.getMessage());
                        }
                    }
                });
    }
}
