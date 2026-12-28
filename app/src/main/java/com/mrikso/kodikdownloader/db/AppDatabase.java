package com.mrikso.kodikdownloader.db;

import android.content.Context;

import androidx.room.Database;
import androidx.room.Room;
import androidx.room.RoomDatabase;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

@Database(
        entities = {
            BookmarkEntity.class,
            WatchHistoryEntity.class,
            EpisodeProgressEntity.class,
            SearchHistoryEntity.class
        },
        version = 1,
        exportSchema = false)
public abstract class AppDatabase extends RoomDatabase {

    private static volatile AppDatabase instance;
    private static final ExecutorService DB_EXECUTOR = Executors.newSingleThreadExecutor();

    public abstract KodikDao kodikDao();

    public static AppDatabase getInstance(Context context) {
        if (instance == null) {
            synchronized (AppDatabase.class) {
                if (instance == null) {
                    instance =
                            Room.databaseBuilder(
                                            context.getApplicationContext(),
                                            AppDatabase.class,
                                            "kodik_downloader.db")
                                    .fallbackToDestructiveMigration()
                                    .build();
                }
            }
        }
        return instance;
    }

    public static ExecutorService executor() {
        return DB_EXECUTOR;
    }
}
