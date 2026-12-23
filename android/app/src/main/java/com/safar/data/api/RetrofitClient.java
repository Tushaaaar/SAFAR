package com.safar.data.api;

import android.content.Context;
import android.content.SharedPreferences;
import com.safar.BuildConfig;
import okhttp3.OkHttpClient;
import okhttp3.logging.HttpLoggingInterceptor;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

public final class RetrofitClient {
    private static final String PREFS = "safar_tracking_prefs";
    private static final String KEY_BASE_URL = "backend_base_url";
    private static TrackingApi api;
    private static String currentBaseUrl;

    private RetrofitClient() {}

    public static synchronized String getBaseUrl(Context context) {
        SharedPreferences prefs = context.getApplicationContext()
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        String url = prefs.getString(KEY_BASE_URL, BuildConfig.BASE_URL);
        if (url == null || url.trim().isEmpty()) {
            url = BuildConfig.BASE_URL;
        }
        return url.endsWith("/") ? url : url + "/";
    }

    public static synchronized void setBaseUrl(Context context, String rawUrl) {
        String normalized = rawUrl == null ? "" : rawUrl.trim();
        if (!normalized.isEmpty() && !normalized.endsWith("/")) {
            normalized = normalized + "/";
        }
        context.getApplicationContext()
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_BASE_URL, normalized.isEmpty() ? BuildConfig.BASE_URL : normalized)
            .apply();
        api = null;
        currentBaseUrl = null;
    }

    public static synchronized TrackingApi api(Context context) {
        String targetUrl = getBaseUrl(context);
        if (api == null || !targetUrl.equals(currentBaseUrl)) {
            HttpLoggingInterceptor logging = new HttpLoggingInterceptor();
            logging.setLevel(BuildConfig.DEBUG
                ? HttpLoggingInterceptor.Level.BASIC
                : HttpLoggingInterceptor.Level.NONE);
            OkHttpClient client = new OkHttpClient.Builder()
                .addInterceptor(logging)
                .build();
            api = new Retrofit.Builder()
                .baseUrl(targetUrl)
                .client(client)
                .addConverterFactory(GsonConverterFactory.create())
                .build()
                .create(TrackingApi.class);
            currentBaseUrl = targetUrl;
        }
        return api;
    }
}
