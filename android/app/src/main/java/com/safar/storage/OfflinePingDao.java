package com.safar.storage;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

import java.util.List;

@Dao
public interface OfflinePingDao {

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    void insert(OfflinePingEntity entity);

    @Query("SELECT * FROM offline_pings ORDER BY recorded_at_iso ASC LIMIT :limit")
    List<OfflinePingEntity> peekOldest(int limit);

    @Query("DELETE FROM offline_pings WHERE client_ping_id IN (:ids)")
    void deleteByIds(List<String> ids);

    @Query("SELECT COUNT(*) FROM offline_pings")
    int countPending();
}
