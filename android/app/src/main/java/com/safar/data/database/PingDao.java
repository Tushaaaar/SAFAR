package com.safar.data.database;

import androidx.room.*;
import java.util.List;

@Dao public interface PingDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE) void insert(OfflinePingQueue ping);
    @Query("SELECT * FROM offline_location_pings ORDER BY recordedAt ASC LIMIT :limit")
    List<OfflinePingQueue> oldest(int limit);
    @Query("DELETE FROM offline_location_pings WHERE clientPingId IN (:ids)")
    void deleteIds(List<String> ids);
    @Query("SELECT COUNT(*) FROM offline_location_pings") int count();
}
