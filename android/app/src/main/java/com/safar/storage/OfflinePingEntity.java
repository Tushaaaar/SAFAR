package com.safar.storage;

import androidx.annotation.NonNull;
import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.PrimaryKey;

@Entity(tableName = "offline_pings")
public class OfflinePingEntity {

    @PrimaryKey
    @NonNull
    @ColumnInfo(name = "client_ping_id")
    public String clientPingId;

    @ColumnInfo(name = "lat")
    public double lat;

    @ColumnInfo(name = "lng")
    public double lng;

    @ColumnInfo(name = "accuracy_m")
    public float accuracyM;

    @ColumnInfo(name = "speed_mps")
    public float speedMps;

    @NonNull
    @ColumnInfo(name = "recorded_at_iso")
    public String recordedAtIso;

    public OfflinePingEntity(@NonNull String clientPingId,
                             double lat,
                             double lng,
                             float accuracyM,
                             float speedMps,
                             @NonNull String recordedAtIso) {
        this.clientPingId = clientPingId;
        this.lat = lat;
        this.lng = lng;
        this.accuracyM = accuracyM;
        this.speedMps = speedMps;
        this.recordedAtIso = recordedAtIso;
    }
}
