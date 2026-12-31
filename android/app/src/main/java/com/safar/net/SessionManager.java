package com.safar.net;

import android.content.Context;
import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;

import com.safar.BuildConfig;

import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import java.util.Arrays;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

public class SessionManager {

    private static final String PREFS_NAME = "safar_session_prefs";
    private static final String KEYSTORE_PROVIDER = "AndroidKeyStore";
    private static final String KEYSTORE_ALIAS = "safar_session_aes256_v1";
    private static final String TRANSFORMATION = "AES/GCM/NoPadding";
    private static final String ENC_PREFIX = "enc1:";
    private static final int GCM_IV_LEN = 12;
    private static final int GCM_TAG_BITS = 128;

    private static final String KEY_BASE_URL = "api_base_url";
    private static final String KEY_JWT = "jwt_token";
    private static final String KEY_USERNAME = "username";
    private static final String KEY_ROLE = "role";
    private static final String KEY_TOURIST_CODE = "tourist_code";
    private static final String KEY_FULL_NAME = "full_name";
    private static final String KEY_QR_TOKEN = "offline_qr_token";
    private static final String KEY_CHAIN_STATUS = "chain_sync_status";
    private static final String KEY_TRACKING_CONSENT = "tracking_consent";

    private static final String DEFAULT_BASE_URL = BuildConfig.API_BASE_URL;
    private static final String DEBUG_SEED_QR =
            "SAFAR-2026-0001.1830297599.b9LymKZFTWrd_rGtgcQyR4xCwjEKH_tiso5Z5wH4GjM";

    private final SharedPreferences prefs;

    public SessionManager(Context context) {
        this.prefs = context.getApplicationContext()
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    public String getBaseUrl() {
        if (!BuildConfig.DEBUG) {
            return ensureTrailingSlash(DEFAULT_BASE_URL);
        }
        String url = prefs.getString(KEY_BASE_URL, DEFAULT_BASE_URL);
        if (url == null || url.trim().isEmpty()) {
            return ensureTrailingSlash(DEFAULT_BASE_URL);
        }
        return ensureTrailingSlash(url.trim());
    }

    public void setBaseUrl(String baseUrl) {
        if (!BuildConfig.DEBUG) {
            return;
        }
        String clean = (baseUrl == null || baseUrl.trim().isEmpty()) ? DEFAULT_BASE_URL : baseUrl.trim();
        prefs.edit().putString(KEY_BASE_URL, ensureTrailingSlash(clean)).apply();
    }

    public void saveAuthSession(String token, String username, String role) {
        prefs.edit()
                .putString(KEY_JWT, encryptSecret(token))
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
                .putString(KEY_QR_TOKEN, encryptSecret(qrToken))
                .putString(KEY_CHAIN_STATUS, chainSyncStatus)
                .putBoolean(KEY_TRACKING_CONSENT, trackingConsent)
                .apply();
    }

    public String getToken() {
        return decryptSecret(prefs.getString(KEY_JWT, null));
    }

    public boolean isLoggedIn() {
        String t = getToken();
        return t != null && !t.trim().isEmpty();
    }

    public String getUsername() {
        return prefs.getString(KEY_USERNAME, BuildConfig.DEBUG ? "tourist1" : "");
    }

    public String getTouristCode() {
        return prefs.getString(KEY_TOURIST_CODE, BuildConfig.DEBUG ? "SAFAR-2026-0001" : "");
    }

    public String getFullName() {
        return prefs.getString(KEY_FULL_NAME, BuildConfig.DEBUG ? "Emily Watson" : "");
    }

    public String getCachedQrToken() {
        String stored = decryptSecret(prefs.getString(KEY_QR_TOKEN, null));
        if (stored != null && !stored.isEmpty()) {
            return stored;
        }
        return BuildConfig.DEBUG ? DEBUG_SEED_QR : "";
    }

    public String getChainStatus() {
        return prefs.getString(KEY_CHAIN_STATUS, BuildConfig.DEBUG ? "ANCHORED" : "PENDING");
    }

    public boolean hasTrackingConsent() {
        return prefs.getBoolean(KEY_TRACKING_CONSENT, false);
    }

    public void clearSession() {
        String currentUrl = getBaseUrl();
        SharedPreferences.Editor editor = prefs.edit().clear();
        if (BuildConfig.DEBUG) {
            editor.putString(KEY_BASE_URL, currentUrl);
        }
        editor.apply();
    }

    private static String ensureTrailingSlash(String url) {
        return url.endsWith("/") ? url : (url + "/");
    }

    private static String encryptSecret(String plain) {
        if (plain == null || plain.isEmpty()) {
            return null;
        }
        try {
            SecretKey key = getOrCreateKeystoreKey();
            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(Cipher.ENCRYPT_MODE, key);
            byte[] iv = cipher.getIV();
            byte[] ct = cipher.doFinal(plain.getBytes(StandardCharsets.UTF_8));
            byte[] combined = new byte[iv.length + ct.length];
            System.arraycopy(iv, 0, combined, 0, iv.length);
            System.arraycopy(ct, 0, combined, iv.length, ct.length);
            return ENC_PREFIX + Base64.encodeToString(combined, Base64.NO_WRAP);
        } catch (Exception ex) {
            throw new IllegalStateException("AndroidKeyStore encryption failed", ex);
        }
    }

    private static String decryptSecret(String stored) {
        if (stored == null || stored.isEmpty()) {
            return null;
        }
        if (!stored.startsWith(ENC_PREFIX)) {
            return BuildConfig.DEBUG ? stored : null;
        }
        try {
            byte[] combined = Base64.decode(stored.substring(ENC_PREFIX.length()), Base64.NO_WRAP);
            if (combined.length <= GCM_IV_LEN) {
                return null;
            }
            byte[] iv = Arrays.copyOfRange(combined, 0, GCM_IV_LEN);
            byte[] ct = Arrays.copyOfRange(combined, GCM_IV_LEN, combined.length);
            SecretKey key = getOrCreateKeystoreKey();
            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(GCM_TAG_BITS, iv));
            return new String(cipher.doFinal(ct), StandardCharsets.UTF_8);
        } catch (Exception ex) {
            return null;
        }
    }

    private static SecretKey getOrCreateKeystoreKey() throws Exception {
        KeyStore ks = KeyStore.getInstance(KEYSTORE_PROVIDER);
        ks.load(null);
        if (ks.containsAlias(KEYSTORE_ALIAS)) {
            KeyStore.SecretKeyEntry entry = (KeyStore.SecretKeyEntry) ks.getEntry(KEYSTORE_ALIAS, null);
            if (entry != null) {
                return entry.getSecretKey();
            }
        }
        KeyGenerator keyGen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE_PROVIDER);
        KeyGenParameterSpec spec = new KeyGenParameterSpec.Builder(
                KEYSTORE_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT
        )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build();
        keyGen.init(spec);
        return keyGen.generateKey();
    }
}
