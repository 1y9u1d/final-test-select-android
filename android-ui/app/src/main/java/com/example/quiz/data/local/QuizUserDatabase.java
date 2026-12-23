package com.example.quiz.data.local;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.room.Database;
import androidx.room.Room;
import androidx.room.RoomDatabase;
import androidx.room.migration.Migration;
import androidx.sqlite.db.SupportSQLiteDatabase;

/**
 * 用户库：保持原 user_data / misc 表与列名、JSON 文本格式。
 * 版本 1 为首次 Android 建库；版本 2 为 user_data 增补 favorite 列。
 * 以后只允许显式 Migration，禁止 destructive fallback。
 */
@Database(entities = {UserDataEntity.class, MiscEntity.class}, version = 2, exportSchema = false)
public abstract class QuizUserDatabase extends RoomDatabase {
    private static volatile QuizUserDatabase instance;

    public static final Migration MIGRATION_1_2 = new Migration(1, 2) {
        @Override
        public void migrate(@NonNull SupportSQLiteDatabase db) {
            db.execSQL("ALTER TABLE user_data ADD COLUMN favorite TEXT NOT NULL DEFAULT '[]'");
        }
    };

    public abstract UserDataDao userDataDao();

    public abstract MiscDao miscDao();

    public static QuizUserDatabase getInstance(@NonNull Context context) {
        if (instance == null) {
            synchronized (QuizUserDatabase.class) {
                if (instance == null) {
                    Context appContext = context.getApplicationContext();
                    instance = Room.databaseBuilder(appContext, QuizUserDatabase.class, "user_data.db")
                            .addMigrations(MIGRATION_1_2)
                            .addCallback(new RoomDatabase.Callback() {
                                @Override
                                public void onCreate(@NonNull SupportSQLiteDatabase db) {
                                    super.onCreate(db);
                                    db.execSQL("INSERT OR IGNORE INTO misc (id, call_count, api_key, url, model) "
                                            + "VALUES (1, 0, '', '', '')");
                                }
                            })
                            .build();
                }
            }
        }
        return instance;
    }
}
