package com.mrikso.kodikdownloader.model;

import com.mrikso.kodikdownloader.db.BookmarkEntity;
import com.mrikso.kodikdownloader.db.EpisodeProgressEntity;
import com.mrikso.kodikdownloader.db.SearchHistoryEntity;
import com.mrikso.kodikdownloader.db.WatchHistoryEntity;

import java.util.List;

public class BackupData {
    public static final String FORMAT_ID = "kodik_downloader_backup";
    public static final int CURRENT_VERSION = 1;

    public String format = FORMAT_ID;
    public int version = CURRENT_VERSION;
    public long exportedAt;
    public PreferencesData preferences;
    public List<BookmarkEntity> bookmarks;
    public List<WatchHistoryEntity> watchHistory;
    public List<EpisodeProgressEntity> episodeProgress;
    public List<SearchHistoryEntity> searchHistory;

    public static class PreferencesData {
        public Integer downloaderMode;
        public String preferredQuality;
        public List<String> favoriteTranslations;
    }

    public int countBookmarks() {
        return bookmarks != null ? bookmarks.size() : 0;
    }

    public int countHistory() {
        return watchHistory != null ? watchHistory.size() : 0;
    }

    public int countEpisodeProgress() {
        return episodeProgress != null ? episodeProgress.size() : 0;
    }

    public int countSearchHistory() {
        return searchHistory != null ? searchHistory.size() : 0;
    }

    public int countFavorites() {
        return preferences != null && preferences.favoriteTranslations != null
                ? preferences.favoriteTranslations.size()
                : 0;
    }
}
