package com.safar.data.api;

import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.POST;

public interface TrackingApi {
    @POST("api/tourist/locations")
    Call<Void> uploadBatch(@Body LocationBatchBody body);
}
