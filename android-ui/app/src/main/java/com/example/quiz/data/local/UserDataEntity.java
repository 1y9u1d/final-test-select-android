package com.example.quiz.data.local;

import androidx.annotation.NonNull;
import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.Ignore;
import androidx.room.PrimaryKey;

/**
 * user_data 表兼容映射：done 存 0 基位置 JSON，wrong 存 1 基位置 JSON，
 * favorite 也存 1 基题号 JSON（v3.5 新增，默认 '[]'）。
 */
@Entity(tableName = "user_data")
public class UserDataEntity {
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "subject_id")
    public long subjectId;

    @ColumnInfo(name = "done")
    public String done;

    @ColumnInfo(name = "wrong")
    public String wrong;

    @ColumnInfo(name = "favorite", defaultValue = "'[]'")
    @NonNull
    public String favorite = "[]";

    public UserDataEntity() {
    }

    @Ignore
    public UserDataEntity(long subjectId, @NonNull String done, @NonNull String wrong) {
        this.subjectId = subjectId;
        this.done = done;
        this.wrong = wrong;
        this.favorite = "[]";
    }

    @Ignore
    public UserDataEntity(long subjectId, @NonNull String done, @NonNull String wrong, @NonNull String favorite) {
        this.subjectId = subjectId;
        this.done = done;
        this.wrong = wrong;
        this.favorite = favorite;
    }
}
