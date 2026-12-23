package com.example.quiz.data.local;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

@Dao
public interface MiscDao {

    @Query("SELECT * FROM misc WHERE id = 1 LIMIT 1")
    MiscEntity find();

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    long insert(MiscEntity entity);

    @Query("UPDATE misc SET api_key = :apiKey, url = :url, model = :model WHERE id = 1")
    int updateServiceConfig(String apiKey, String url, String model);

    @Query("UPDATE misc SET call_count = call_count + 1 WHERE id = 1")
    int incrementCallCount();
}
