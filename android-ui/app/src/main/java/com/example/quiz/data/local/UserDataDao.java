package com.example.quiz.data.local;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

import java.util.List;

@Dao
public interface UserDataDao {

    @Query("SELECT * FROM user_data ORDER BY subject_id")
    List<UserDataEntity> findAll();

    @Query("SELECT * FROM user_data WHERE subject_id = :subjectId LIMIT 1")
    UserDataEntity find(int subjectId);

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    long insert(UserDataEntity entity);

    @Query("UPDATE user_data SET done = :done, wrong = :wrong WHERE subject_id = :subjectId")
    int update(int subjectId, String done, String wrong);

    @Query("UPDATE user_data SET favorite = :favorite WHERE subject_id = :subjectId")
    int updateFavorite(int subjectId, String favorite);

    @Query("UPDATE user_data SET done = '[]', wrong = '[]' WHERE subject_id = :subjectId")
    int clear(int subjectId);

    @Query("DELETE FROM user_data WHERE subject_id = :subjectId")
    int delete(int subjectId);

    @Query("DELETE FROM user_data")
    int clearAll();
}
