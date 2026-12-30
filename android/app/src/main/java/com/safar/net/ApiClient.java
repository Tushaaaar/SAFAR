package com.safar.net;

import android.content.Context;

import java.util.concurrent.TimeUnit;

import okhttp3.OkHttpClient;
import okhttp3.Request;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

public final class ApiClient {

    private static volatile String activeUrl;
    private static volatile SafarApiService cachedService;

    private ApiClient() {
    }

    public static synchronized SafarApiService get(Context context) {
        SessionManager session = new SessionManager(context);
        String baseUrl = session.getBaseUrl();
        if (cachedService == null || !baseUrl.equals(activeUrl)) {
            OkHttpClient okHttp = new OkHttpClient.Builder()
                    .connectTimeout(12, TimeUnit.SECONDS)
                    .readTimeout(15, TimeUnit.SECONDS)
                    .addInterceptor(chain -> {
                        Request original = chain.request();
                        String jwt = session.getToken();
                        if (jwt == null || jwt.trim().isEmpty()) {
                            return chain.proceed(original);
                        }
                        Request authed = original.newBuilder()
                                .header("Authorization", "Bearer " + jwt.trim())
                                .build();
                        return chain.proceed(authed);
                    })
                    .build();

            Retrofit retrofit = new Retrofit.Builder()
                    .baseUrl(baseUrl)
                    .client(okHttp)
                    .addConverterFactory(GsonConverterFactory.create())
                    .build();

            activeUrl = baseUrl;
            cachedService = retrofit.create(SafarApiService.class);
        }
        return cachedService;
    }

    public static synchronized void reset() {
        cachedService = null;
        activeUrl = null;
    }
}
