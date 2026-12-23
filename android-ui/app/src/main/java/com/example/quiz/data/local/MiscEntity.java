package com.example.quiz.data.local;

import androidx.annotation.NonNull;
import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.Ignore;
import androidx.room.PrimaryKey;

/** misc 表兼容映射：单行 id=1，保存 AI 配置与调用次数。 */
@Entity(tableName = "misc")
public class MiscEntity {
    @PrimaryKey
    @ColumnInfo(name = "id")
    public int id;

    @ColumnInfo(name = "call_count")
    public int callCount;

    @ColumnInfo(name = "api_key")
    public String apiKey;

    @ColumnInfo(name = "url")
    public String url;

    @ColumnInfo(name = "model")
    public String model;

    public MiscEntity() {
    }

    @Ignore
    public MiscEntity(int id, int callCount, @NonNull String apiKey, @NonNull String url, @NonNull String model) {
        this.id = id;
        this.callCount = callCount;
        this.apiKey = apiKey;
        this.url = url;
        this.model = model;
    }
}
