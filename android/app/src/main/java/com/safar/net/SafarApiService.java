package com.safar.net;

import java.util.List;
import java.util.Map;

import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.GET;
import retrofit2.http.PATCH;
import retrofit2.http.POST;
import retrofit2.http.PUT;
import retrofit2.http.Path;

public interface SafarApiService {

    class LoginRequest {
        public final String username;
        public final String password;

        public LoginRequest(String username, String password) {
            this.username = username;
            this.password = password;
        }
    }

    class LoginResponse {
        public String token;
        public String userId;
        public String username;
        public String role;
        public String subRole;
        public String expiresAt;
    }

    class TouristProfileDto {
        public String touristId;
        public String touristCode;
        public String fullName;
        public String nationality;
        public boolean isForeign;
        public String docType;
        public boolean trackingConsent;
        public String status;
        public String expiresAt;
        public String qrToken;
        public String recordHash;
        public String chainSyncStatus;
        public String blockchainTxHash;
    }

    class ListingDto {
        public String id;
        public String orgName;
        public String city;
        public String title;
        public String category;
        public String description;
        public long pricePaise;
    }

    class BookingDto {
        public String id;
        public String bookingCode;
        public String listingTitle;
        public String orgName;
        public String category;
        public int units;
        public long grossPaise;
        public long operatorNetPaise;
        public String status;
    }

    class PaymentOrderDto {
        public String gatewayMode;
        public String razorpayKeyId;
        public String gatewayOrderId;
        public long amountPaise;
        public String currency;
    }

    class CreateBookingResponseDto {
        public BookingDto booking;
        public PaymentOrderDto paymentOrder;
    }

    class ActiveOtpDto {
        public String challengeId;
        public String purpose;
        public String otpCode;
        public String expiresAt;
        public int attemptsUsed;
        public int maxAttempts;
    }

    class PingItemDto {
        public String clientPingId;
        public String tripId;
        public double lat;
        public double lng;
        public Float accuracyM;
        public Float speedMps;
        public String recordedAt;
    }

    class LocationBatchDto {
        public String touristCode;
        public List<PingItemDto> pings;

        public LocationBatchDto(String touristCode, List<PingItemDto> pings) {
            this.touristCode = touristCode;
            this.pings = pings;
        }
    }

    class LocationIngestResultDto {
        public int received;
        public int accepted;
        public int duplicatesIgnored;
    }

    class TouristAlertDto {
        public String incidentId;
        public String type;
        public String severity;
        public String status;
        public String summaryNote;
        public boolean pinAllowed;
    }

    @POST("api/auth/login")
    Call<LoginResponse> login(@Body LoginRequest request);

    @GET("api/tourist/id")
    Call<TouristProfileDto> getTouristSelfProfile();

    @PATCH("api/tourist/consent")
    Call<TouristProfileDto> updateTrackingConsent(@Body Map<String, Object> body);

    @PUT("api/tourist/pins")
    Call<Map<String, Object>> updateDualPins(@Body Map<String, String> body);

    @GET("api/marketplace/listings")
    Call<List<ListingDto>> getPublicListings();

    @GET("api/tourist/bookings")
    Call<List<BookingDto>> getMyBookings();

    @POST("api/tourist/bookings")
    Call<CreateBookingResponseDto> createBooking(@Body Map<String, Object> body);

    @POST("api/tourist/bookings/{bookingId}/verify-payment")
    Call<Map<String, Object>> verifyBookingPayment(
            @Path("bookingId") String bookingId,
            @Body Map<String, String> proof
    );

    @GET("api/tourist/otps/active")
    Call<ActiveOtpDto> getActiveBikeOtp();

    @POST("api/tourist/locations")
    Call<LocationIngestResultDto> uploadLocationBatch(@Body LocationBatchDto batch);

    @POST("api/tourist/sos")
    Call<Map<String, Object>> triggerSos(@Body Map<String, Object> body);

    @GET("api/tourist/alerts")
    Call<List<TouristAlertDto>> getActiveAlerts();

    @POST("api/tourist/alerts/{incidentId}/ack-pin")
    Call<Map<String, Object>> acknowledgeAlertWithPin(
            @Path("incidentId") String incidentId,
            @Body Map<String, String> body
    );
}
