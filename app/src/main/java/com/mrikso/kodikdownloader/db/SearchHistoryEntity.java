package com.mrikso.kodikdownloader.db;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.PrimaryKey;

@Entity(tableName = "search_history")
public class SearchHistoryEntity {
    @PrimaryKey
    @NonNull
    public String query = "";

    public int mode;
    public long timestamp;

    public SearchHistoryEntity() {}

    public SearchHistoryEntity(@NonNull String query, int mode, long timestamp) {
        this.query = query;
        this.mode = mode;
        this.timestamp = timestamp;
    }
}
