package com.safar.ui;

import android.content.Context;
import android.graphics.Color;
import android.widget.LinearLayout;
import android.widget.TextView;

public class SafetyTrustCard extends LinearLayout {

    private final TextView chainLabel;
    private final TextView piiShieldLabel;
    private final TextView escrowLabel;

    public SafetyTrustCard(Context context) {
        super(context);
        setOrientation(VERTICAL);
        setPadding(32, 28, 32, 28);
        setBackgroundColor(Color.parseColor("#EEF3F9"));

        TextView title = new TextView(context);
        title.setText("SAFAR v3.3 Trust & Escrow Guarantees");
        title.setTextSize(15f);
        title.setTextColor(Color.parseColor("#0F172A"));
        addView(title);

        chainLabel = new TextView(context);
        chainLabel.setPadding(0, 10, 0, 4);
        addView(chainLabel);

        piiShieldLabel = new TextView(context);
        piiShieldLabel.setText("Zero-PII Shield: Raw Passport/Aadhaar Encrypted (AES-256-GCM)");
        piiShieldLabel.setTextColor(Color.parseColor("#15803D"));
        addView(piiShieldLabel);

        escrowLabel = new TextView(context);
        escrowLabel.setPadding(0, 4, 0, 0);
        escrowLabel.setText("Escrow Rule: Payouts Held Until QR / 6-Digit Bike OTP / Safe Arrival");
        addView(escrowLabel);

        bindStatus("ANCHORED", true);
    }

    public void bindStatus(String chainSyncStatus, boolean trackingConsent) {
        String status = (chainSyncStatus == null || chainSyncStatus.isEmpty()) ? "PENDING" : chainSyncStatus;
        chainLabel.setText("On-Chain Registry: " + status + " · GPS Consent: " + (trackingConsent ? "ON" : "PAUSED"));
    }
}
