package com.safar.data.database;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.room.Entity;
import androidx.room.PrimaryKey;

@Entity(tableName = "offline_location_pings")
public class OfflinePingQueue {
    @PrimaryKey
    @NonNull
    public String clientPingId;
    @Nullable
    public String tripId;
    public double latitude;
    public double longitude;
    public float accuracyM;
    public float speedMps;
    public long recordedAt;

    public OfflinePingQueue(@NonNull String clientPingId, @Nullable String tripId,
                            double latitude, double longitude, float accuracyM,
                            float speedMps, long recordedAt) {
        this.clientPingId = clientPingId;
        this.tripId = tripId;
        this.latitude = latitude;
        this.longitude = longitude;
        this.accuracyM = accuracyM;
        this.speedMps = speedMps;
        this.recordedAt = recordedAt;
    }
}
