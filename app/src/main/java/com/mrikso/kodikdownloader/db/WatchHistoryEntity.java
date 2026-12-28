package com.mrikso.kodikdownloader.db;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.PrimaryKey;

@Entity(tableName = "watch_history")
public class WatchHistoryEntity {
    @PrimaryKey
    @NonNull
    public String groupKey = "";

    public String title;
    public String titleOrig;
    public int year;
    public String type;
    public String posterUrl;

    public String shikimoriId;
    public String kinopoiskId;
    public String imdbId;

    public boolean isSerial;
    public int season;
    public int episode;
    public int episodesCount;

    public int translationId;
    public String translationTitle;
    public String variantId;
    public String variantLink;

    public String actionMode;
    public boolean watched;
    public long watchedAt;
}
