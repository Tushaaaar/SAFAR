package com.safar.net;

import android.content.Context;
import android.content.SharedPreferences;

public class SessionManager {

    private static final String PREFS_NAME = "safar_session_prefs";
    private static final String KEY_BASE_URL = "api_base_url";
    private static final String KEY_JWT = "jwt_token";
    private static final String KEY_USERNAME = "username";
    private static final String KEY_ROLE = "role";
    private static final String KEY_TOURIST_CODE = "tourist_code";
    private static final String KEY_FULL_NAME = "full_name";
    private static final String KEY_QR_TOKEN = "offline_qr_token";
    private static final String KEY_CHAIN_STATUS = "chain_sync_status";
    private static final String KEY_TRACKING_CONSENT = "tracking_consent";

    private static final String DEFAULT_BASE_URL = "http://10.0.2.2:8080/";

    private final SharedPreferences prefs;

    public SessionManager(Context context) {
        this.prefs = context.getApplicationContext()
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    public String getBaseUrl() {
        String url = prefs.getString(KEY_BASE_URL, DEFAULT_BASE_URL);
        if (url == null || url.trim().isEmpty()) {
            return DEFAULT_BASE_URL;
        }
        String trimmed = url.trim();
        return trimmed.endsWith("/") ? trimmed : (trimmed + "/");
    }

    public void setBaseUrl(String baseUrl) {
        String clean = (baseUrl == null || baseUrl.trim().isEmpty()) ? DEFAULT_BASE_URL : baseUrl.trim();
        if (!clean.endsWith("/")) {
            clean = clean + "/";
        }
        prefs.edit().putString(KEY_BASE_URL, clean).apply();
    }

    public void saveAuthSession(String token, String username, String role) {
        prefs.edit()
                .putString(KEY_JWT, token)
                .putString(KEY_USERNAME, username)
                .putString(KEY_ROLE, role)
                .apply();
    }

    public void cacheOfflineTouristPass(String touristCode,
                                        String fullName,
                                        String qrToken,
                                        String chainSyncStatus,
                                        boolean trackingConsent) {
        prefs.edit()
                .putString(KEY_TOURIST_CODE, touristCode)
                .putString(KEY_FULL_NAME, fullName)
                .putString(KEY_QR_TOKEN, qrToken)
                .putString(KEY_CHAIN_STATUS, chainSyncStatus)
                .putBoolean(KEY_TRACKING_CONSENT, trackingConsent)
                .apply();
    }

    public String getToken() {
        return prefs.getString(KEY_JWT, null);
    }

    public boolean isLoggedIn() {
        String t = getToken();
        return t != null && !t.trim().isEmpty();
    }

    public String getUsername() {
        return prefs.getString(KEY_USERNAME, "tourist1");
    }

    public String getTouristCode() {
        return prefs.getString(KEY_TOURIST_CODE, "SAFAR-2026-0001");
    }

    public String getFullName() {
        return prefs.getString(KEY_FULL_NAME, "Emily Watson");
    }

    public String getCachedQrToken() {
        return prefs.getString(
                KEY_QR_TOKEN,
                "SAFAR-2026-0001.1830297599.b9LymKZFTWrd_rGtgcQyR4xCwjEKH_tiso5Z5wH4GjM"
        );
    }

    public String getChainStatus() {
        return prefs.getString(KEY_CHAIN_STATUS, "ANCHORED");
    }

    public boolean hasTrackingConsent() {
        return prefs.getBoolean(KEY_TRACKING_CONSENT, true);
    }

    public void clearSession() {
        String currentUrl = getBaseUrl();
        prefs.edit().clear().putString(KEY_BASE_URL, currentUrl).apply();
    }
}
