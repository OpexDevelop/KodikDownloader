package com.mrikso.kodikdownloader.db;

import androidx.annotation.NonNull;
import androidx.room.Entity;

@Entity(tableName = "episode_progress", primaryKeys = {"groupKey", "season", "episode"})
public class EpisodeProgressEntity {
    @NonNull
    public String groupKey = "";

    public int season;
    public int episode;

    public boolean launched;
    public boolean watched;
    public String actionMode;
    public long updatedAt;

    public EpisodeProgressEntity() {}

    public EpisodeProgressEntity(
            @NonNull String groupKey,
            int season,
            int episode,
            boolean launched,
            boolean watched,
            String actionMode,
            long updatedAt) {
        this.groupKey = groupKey;
        this.season = season;
        this.episode = episode;
        this.launched = launched;
        this.watched = watched;
        this.actionMode = actionMode;
        this.updatedAt = updatedAt;
    }
}
