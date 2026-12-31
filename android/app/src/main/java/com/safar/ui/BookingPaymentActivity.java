package com.safar.ui;

import android.app.Activity;
import android.os.Bundle;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;

import com.razorpay.Checkout;
import com.razorpay.PaymentData;
import com.razorpay.PaymentResultWithDataListener;
import com.safar.BuildConfig;
import com.safar.net.ApiClient;

import org.json.JSONObject;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class BookingPaymentActivity extends AppCompatActivity implements PaymentResultWithDataListener {

    public static final String EXTRA_BOOKING_ID = "extra_booking_id";
    public static final String EXTRA_BOOKING_CODE = "extra_booking_code";
    public static final String EXTRA_LISTING_TITLE = "extra_listing_title";
    public static final String EXTRA_GATEWAY_MODE = "extra_gateway_mode";
    public static final String EXTRA_RAZORPAY_KEY = "extra_razorpay_key";
    public static final String EXTRA_ORDER_ID = "extra_order_id";
    public static final String EXTRA_AMOUNT_PAISE = "extra_amount_paise";

    private String bookingId;
    private String orderId;
    private TextView statusView;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Checkout.preload(getApplicationContext());

        bookingId = getIntent().getStringExtra(EXTRA_BOOKING_ID);
        String bookingCode = getIntent().getStringExtra(EXTRA_BOOKING_CODE);
        String listingTitle = getIntent().getStringExtra(EXTRA_LISTING_TITLE);
        String gatewayMode = getIntent().getStringExtra(EXTRA_GATEWAY_MODE);
        String razorpayKey = getIntent().getStringExtra(EXTRA_RAZORPAY_KEY);
        orderId = getIntent().getStringExtra(EXTRA_ORDER_ID);
        long amountPaise = getIntent().getLongExtra(EXTRA_AMOUNT_PAISE, 0L);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(48, 48, 48, 48);

        TextView heading = new TextView(this);
        heading.setText("SAFAR Verified Escrow Checkout");
        heading.setTextSize(20f);
        root.addView(heading);

        TextView summary = new TextView(this);
        summary.setPadding(0, 20, 0, 24);
        summary.setText(String.format(
                Locale.US,
                "Booking: %s\nService: %s\nOrder: %s (%s)\nServer-Locked Amount: INR %.2f",
                bookingCode != null ? bookingCode : "-",
                listingTitle != null ? listingTitle : "-",
                orderId != null ? orderId : "-",
                gatewayMode != null ? gatewayMode : "RAZORPAY",
                amountPaise / 100.0
        ));
        root.addView(summary);

        statusView = new TextView(this);
        statusView.setPadding(0, 0, 0, 24);
        root.addView(statusView);

        boolean canUseLiveRazorpay = "RAZORPAY".equalsIgnoreCase(gatewayMode)
                && razorpayKey != null
                && !razorpayKey.trim().isEmpty();

        if (canUseLiveRazorpay) {
            boolean isTestKey = razorpayKey.startsWith("rzp_test_");
            Button rzpBtn = new Button(this);
            rzpBtn.setText(isTestKey ? "Pay with Razorpay (Test Mode)" : "Pay with Razorpay");
            rzpBtn.setOnClickListener(v -> launchRazorpayCheckout(razorpayKey, amountPaise, bookingCode, listingTitle));
            root.addView(rzpBtn);
        }

        if (BuildConfig.DEBUG && "SANDBOX".equalsIgnoreCase(gatewayMode)) {
            Button sandboxBtn = new Button(this);
            sandboxBtn.setText("Pay via Offline Sandbox Escrow (HMAC Verified)");
            sandboxBtn.setOnClickListener(v -> captureOfflineSandbox());
            root.addView(sandboxBtn);
        }

        Button cancelBtn = new Button(this);
        cancelBtn.setText("Cancel");
        cancelBtn.setOnClickListener(v -> finish());
        root.addView(cancelBtn);

        setContentView(root);
    }

    private void launchRazorpayCheckout(String keyId, long amountPaise, String bookingCode, String title) {
        try {
            Checkout checkout = new Checkout();
            checkout.setKeyID(keyId);
            JSONObject options = new JSONObject();
            options.put("name", "SAFAR Meghalaya Escrow");
            options.put("description", bookingCode + " - " + title);
            options.put("order_id", orderId);
            options.put("currency", "INR");
            options.put("amount", amountPaise);
            checkout.open(this, options);
        } catch (Exception ex) {
            statusView.setText("Razorpay Checkout error: " + ex.getMessage());
        }
    }

    private void captureOfflineSandbox() {
        if (!BuildConfig.DEBUG) {
            return;
        }
        if (orderId == null || bookingId == null) {
            statusView.setText("Missing orderId or bookingId");
            return;
        }
        String paymentId = "pay_sandbox_" + UUID.randomUUID().toString().replace("-", "").substring(0, 10);
        String signature = "sandbox_sig_" + orderId + "_" + paymentId;
        submitVerificationToServer(orderId, paymentId, signature);
    }

    @Override
    public void onPaymentSuccess(String razorpayPaymentId, PaymentData paymentData) {
        String ord = paymentData != null && paymentData.getOrderId() != null ? paymentData.getOrderId() : orderId;
        String sig = paymentData != null ? paymentData.getSignature() : "";
        submitVerificationToServer(ord, razorpayPaymentId, sig);
    }

    @Override
    public void onPaymentError(int code, String response, PaymentData paymentData) {
        statusView.setText("Razorpay payment cancelled or failed (" + code + "). Please retry.");
    }

    private void submitVerificationToServer(String ordId, String payId, String sig) {
        statusView.setText("Verifying constant-time HMAC & posting 4-account ledger...");
        Map<String, String> body = new HashMap<>();
        body.put("gatewayOrderId", ordId);
        body.put("gatewayPaymentId", payId);
        body.put("gatewaySignature", sig);

        ApiClient.get(this).verifyBookingPayment(bookingId, body).enqueue(new Callback<Map<String, Object>>() {
            @Override
            public void onResponse(Call<Map<String, Object>> call, Response<Map<String, Object>> response) {
                if (response.isSuccessful()) {
                    Toast.makeText(BookingPaymentActivity.this, "Booking Confirmed into SAFAR Escrow!", Toast.LENGTH_LONG).show();
                    setResult(Activity.RESULT_OK);
                    finish();
                } else {
                    statusView.setText("Server rejected payment proof (HTTP " + response.code() + ")");
                }
            }

            @Override
            public void onFailure(Call<Map<String, Object>> call, Throwable t) {
                statusView.setText("Network error verifying payment: " + t.getMessage());
            }
        });
    }
}
