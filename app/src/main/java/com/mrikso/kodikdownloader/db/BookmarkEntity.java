package com.mrikso.kodikdownloader.db;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.PrimaryKey;

@Entity(tableName = "bookmarks")
public class BookmarkEntity {
    @PrimaryKey
    @NonNull
    public String groupKey = "";

    public String title;
    public String titleOrig;
    public String otherTitle;
    public int year;
    public String type;
    public String posterUrl;
    public int episodesCount;
    public int lastSeason;

    public String shikimoriId;
    public String kinopoiskId;
    public String imdbId;

    @NonNull
    public String status = "planned";

    public int preferredTranslationId;
    public String preferredTranslationTitle;
    public String preferredVariantId;
    public String preferredVariantLink;

    public String description;
    public String genres;
    public String studios;
    public String animeKind;
    public String statusText;
    public Integer duration;
    public Integer minimalAge;
    public String ratingMpaa;
    public Double shikimoriRating;
    public Double kinopoiskRating;
    public Double imdbRating;

    public long updatedAt;
}
