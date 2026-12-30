package com.safar.ui;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.safar.net.ApiClient;
import com.safar.net.SafarApiService;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class TouristBookingsFragment extends Fragment {

    private static final int OTP_CONTAINER_ID = 4401;

    private LinearLayout listingsContainer;
    private LinearLayout bookingsContainer;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        ScrollView scroll = new ScrollView(requireContext());
        LinearLayout root = new LinearLayout(requireContext());
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(36, 28, 36, 36);

        FrameLayout otpSlot = new FrameLayout(requireContext());
        otpSlot.setId(OTP_CONTAINER_ID);
        root.addView(otpSlot);

        if (savedInstanceState == null) {
            getChildFragmentManager()
                    .beginTransaction()
                    .replace(OTP_CONTAINER_ID, new CheckInOtpFragment())
                    .commit();
        }

        TextView marketHeader = new TextView(requireContext());
        marketHeader.setText("SAFAR-Verified Marketplace (Server-Priced Escrow)");
        marketHeader.setTextSize(18f);
        marketHeader.setPadding(0, 28, 0, 12);
        root.addView(marketHeader);

        listingsContainer = new LinearLayout(requireContext());
        listingsContainer.setOrientation(LinearLayout.VERTICAL);
        root.addView(listingsContainer);

        TextView myBookingsHeader = new TextView(requireContext());
        myBookingsHeader.setText("My Escrow Bookings");
        myBookingsHeader.setTextSize(18f);
        myBookingsHeader.setPadding(0, 28, 0, 12);
        root.addView(myBookingsHeader);

        bookingsContainer = new LinearLayout(requireContext());
        bookingsContainer.setOrientation(LinearLayout.VERTICAL);
        root.addView(bookingsContainer);

        scroll.addView(root);
        loadMarketplaceAndBookings();
        return scroll;
    }

    @Override
    public void onResume() {
        super.onResume();
        loadMarketplaceAndBookings();
    }

    private void loadMarketplaceAndBookings() {
        ApiClient.get(requireContext()).getPublicListings()
                .enqueue(new Callback<List<SafarApiService.ListingDto>>() {
                    @Override
                    public void onResponse(Call<List<SafarApiService.ListingDto>> call,
                                           Response<List<SafarApiService.ListingDto>> response) {
                        if (!isAdded() || !response.isSuccessful() || response.body() == null) return;
                        listingsContainer.removeAllViews();
                        for (SafarApiService.ListingDto item : response.body()) {
                            LinearLayout card = new LinearLayout(requireContext());
                            card.setOrientation(LinearLayout.VERTICAL);
                            card.setPadding(0, 12, 0, 16);

                            TextView tv = new TextView(requireContext());
                            tv.setText(String.format(
                                    Locale.US,
                                    "[%s] %s — INR %.2f\n%s (%s)",
                                    item.category,
                                    item.title,
                                    item.pricePaise / 100.0,
                                    item.orgName,
                                    item.city
                            ));
                            card.addView(tv);

                            Button bookBtn = new Button(requireContext());
                            bookBtn.setText("Book & Pay via Razorpay Escrow");
                            bookBtn.setOnClickListener(v -> initiateBooking(item));
                            card.addView(bookBtn);

                            listingsContainer.addView(card);
                        }
                    }

                    @Override
                    public void onFailure(Call<List<SafarApiService.ListingDto>> call, Throwable t) {
                        // Ignore transient error
                    }
                });

        ApiClient.get(requireContext()).getMyBookings()
                .enqueue(new Callback<List<SafarApiService.BookingDto>>() {
                    @Override
                    public void onResponse(Call<List<SafarApiService.BookingDto>> call,
                                           Response<List<SafarApiService.BookingDto>> response) {
                        if (!isAdded() || !response.isSuccessful() || response.body() == null) return;
                        bookingsContainer.removeAllViews();
                        for (SafarApiService.BookingDto b : response.body()) {
                            TextView row = new TextView(requireContext());
                            row.setPadding(0, 10, 0, 10);
                            row.setText(String.format(
                                    Locale.US,
                                    "%s · %s (%s) — INR %.2f [%s]",
                                    b.bookingCode,
                                    b.listingTitle,
                                    b.category,
                                    b.grossPaise / 100.0,
                                    b.status
                            ));
                            bookingsContainer.addView(row);
                        }
                    }

                    @Override
                    public void onFailure(Call<List<SafarApiService.BookingDto>> call, Throwable t) {
                        // Ignore transient error
                    }
                });
    }

    private void initiateBooking(SafarApiService.ListingDto listing) {
        Map<String, Object> req = new HashMap<>();
        req.put("listingId", listing.id);
        req.put("units", 1);

        ApiClient.get(requireContext()).createBooking(req)
                .enqueue(new Callback<SafarApiService.CreateBookingResponseDto>() {
                    @Override
                    public void onResponse(Call<SafarApiService.CreateBookingResponseDto> call,
                                           Response<SafarApiService.CreateBookingResponseDto> response) {
                        if (!isAdded()) return;
                        if (response.isSuccessful() && response.body() != null) {
                            SafarApiService.CreateBookingResponseDto data = response.body();
                            Intent payIntent = new Intent();
                            payIntent.setClassName(requireContext(), "com.safar.ui.BookingPaymentActivity");
                            payIntent.putExtra("extra_booking_id", data.booking.id);
                            payIntent.putExtra("extra_booking_code", data.booking.bookingCode);
                            payIntent.putExtra("extra_listing_title", data.booking.listingTitle);
                            payIntent.putExtra("extra_gateway_mode", data.paymentOrder.gatewayMode);
                            payIntent.putExtra("extra_razorpay_key", data.paymentOrder.razorpayKeyId);
                            payIntent.putExtra("extra_order_id", data.paymentOrder.gatewayOrderId);
                            payIntent.putExtra("extra_amount_paise", data.paymentOrder.amountPaise);
                            startActivity(payIntent);
                        } else {
                            Toast.makeText(requireContext(), "Booking creation failed", Toast.LENGTH_SHORT).show();
                        }
                    }

                    @Override
                    public void onFailure(Call<SafarApiService.CreateBookingResponseDto> call, Throwable t) {
                        if (isAdded()) {
                            Toast.makeText(requireContext(), "Network error: " + t.getMessage(), Toast.LENGTH_SHORT).show();
                        }
                    }
                });
    }
}
