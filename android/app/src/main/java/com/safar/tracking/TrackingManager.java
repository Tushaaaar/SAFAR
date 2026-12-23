package com.safar.tracking;

import android.content.Context;
import com.safar.data.api.LocationBatchBody;
import com.safar.data.api.RetrofitClient;
import com.safar.data.database.AppDatabase;
import com.safar.data.database.OfflinePingQueue;
import com.safar.data.model.LocationPingRequest;
import com.safar.utils.NetworkHelper;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import retrofit2.Response;

public class TrackingManager {
    private static final int BATCH_LIMIT = 50;
    private final Context appContext;
    private final AppDatabase database;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();

    public TrackingManager(Context context) {
        this.appContext = context.getApplicationContext();
        this.database = AppDatabase.get(appContext);
    }

    public void accept(LocationPing ping) {
        executor.execute(() -> {
            database.pingDao().insert(new OfflinePingQueue(
                ping.clientPingId,
                ping.tripId,
                ping.latitude,
                ping.longitude,
                ping.accuracyM,
                ping.speedMps,
                ping.recordedAt
            ));
            flush();
        });
    }

    public void flushPendingAsync() {
        executor.execute(this::flush);
    }

    private void flush() {
        if (!NetworkHelper.isOnline(appContext)) {
            return;
        }
        while (true) {
            List<OfflinePingQueue> rows = database.pingDao().oldest(BATCH_LIMIT);
            if (rows.isEmpty()) {
                return;
            }
            List<LocationPingRequest> batch = new ArrayList<>(rows.size());
            for (OfflinePingQueue row : rows) {
                batch.add(new LocationPingRequest(
                    row.clientPingId,
                    row.tripId,
                    row.latitude,
                    row.longitude,
                    row.accuracyM,
                    row.speedMps,
                    row.recordedAt
                ));
            }
            try {
                // Remove only after a successful HTTP response.
                Response<Void> response = RetrofitClient.api(appContext)
                    .uploadBatch(new LocationBatchBody(batch))
                    .execute();
                if (!response.isSuccessful()) {
                    return;
                }
                List<String> ids = new ArrayList<>(rows.size());
                for (OfflinePingQueue row : rows) {
                    ids.add(row.clientPingId);
                }
                database.pingDao().deleteIds(ids);
                if (rows.size() < BATCH_LIMIT) {
                    return;
                }
            } catch (Exception ignored) {
                // Keep rows queued; the next location fix or network recovery retries the upload.
                return;
            }
        }
    }
}
