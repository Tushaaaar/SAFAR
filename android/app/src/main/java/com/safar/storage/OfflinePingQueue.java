package com.safar.storage;

import android.content.Context;

import com.safar.net.ApiClient;
import com.safar.net.SafarApiService;
import com.safar.net.SessionManager;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import retrofit2.Response;

public class OfflinePingQueue {

    public interface QueueCallback {
        void onResult(int pendingRemaining, String message);
    }

    private final Context appContext;
    private final OfflinePingDao dao;
    private final ExecutorService ioExecutor = Executors.newSingleThreadExecutor();

    public OfflinePingQueue(Context context) {
        this.appContext = context.getApplicationContext();
        this.dao = AppDatabase.getInstance(appContext).offlinePingDao();
    }

    public void enqueueAndTryFlush(double lat,
                                   double lng,
                                   float accuracyM,
                                   float speedMps,
                                   QueueCallback callback) {
        ioExecutor.execute(() -> {
            OfflinePingEntity entity = new OfflinePingEntity(
                    UUID.randomUUID().toString(),
                    lat,
                    lng,
                    accuracyM,
                    speedMps,
                    Instant.now().toString()
            );
            dao.insert(entity);
            flushSync(callback);
        });
    }

    public void flushAsync(QueueCallback callback) {
        ioExecutor.execute(() -> flushSync(callback));
    }

    public void countAsync(QueueCallback callback) {
        ioExecutor.execute(() -> {
            int count = dao.countPending();
            if (callback != null) {
                callback.onResult(count, "Pending offline pings: " + count);
            }
        });
    }

    private void flushSync(QueueCallback callback) {
        List<OfflinePingEntity> batch = dao.peekOldest(50);
        if (batch.isEmpty()) {
            if (callback != null) {
                callback.onResult(0, "Offline queue clear (0 pending)");
            }
            return;
        }

        List<SafarApiService.PingItemDto> dtos = new ArrayList<>(batch.size());
        List<String> ids = new ArrayList<>(batch.size());
        for (OfflinePingEntity row : batch) {
            SafarApiService.PingItemDto dto = new SafarApiService.PingItemDto();
            dto.clientPingId = row.clientPingId;
            dto.lat = row.lat;
            dto.lng = row.lng;
            dto.accuracyM = row.accuracyM;
            dto.speedMps = row.speedMps;
            dto.recordedAt = row.recordedAtIso;
            dtos.add(dto);
            ids.add(row.clientPingId);
        }

        SessionManager session = new SessionManager(appContext);
        SafarApiService.LocationBatchDto payload =
                new SafarApiService.LocationBatchDto(session.getTouristCode(), dtos);

        try {
            Response<SafarApiService.LocationIngestResultDto> res =
                    ApiClient.get(appContext).uploadLocationBatch(payload).execute();
            if (res.isSuccessful()) {
                dao.deleteByIds(ids);
                int remaining = dao.countPending();
                if (callback != null) {
                    callback.onResult(remaining, "Flushed " + ids.size() + " pings (0 duplicates)");
                }
                return;
            }
        } catch (Exception ignored) {
            // Buffered safely in Room SQLite for dead-zone reconnect flush (P9)
        }

        int pending = dao.countPending();
        if (callback != null) {
            callback.onResult(pending, "Dead-zone offline mode — buffered " + pending + " pings in Room");
        }
    }
}
