package com.mrikso.kodikdownloader.db;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

import java.util.List;

@Dao
public interface KodikDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void upsertBookmark(BookmarkEntity entity);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void insertBookmarks(List<BookmarkEntity> entities);

    @Query("SELECT * FROM bookmarks WHERE groupKey = :groupKey LIMIT 1")
    LiveData<BookmarkEntity> observeBookmark(String groupKey);

    @Query("SELECT * FROM bookmarks WHERE groupKey = :groupKey LIMIT 1")
    BookmarkEntity getBookmarkSync(String groupKey);

    @Query("SELECT * FROM bookmarks")
    List<BookmarkEntity> getAllBookmarksSync();

    @Query("SELECT * FROM bookmarks WHERE status = :status ORDER BY updatedAt DESC")
    LiveData<List<BookmarkEntity>> observeBookmarksByStatus(String status);

    @Query("DELETE FROM bookmarks WHERE groupKey = :groupKey")
    void deleteBookmark(String groupKey);

    @Query("DELETE FROM bookmarks")
    void clearBookmarks();

    @Query("UPDATE bookmarks SET status = :status, updatedAt = :updatedAt WHERE groupKey = :groupKey")
    void updateBookmarkStatus(String groupKey, String status, long updatedAt);

    @Query(
            "UPDATE bookmarks SET preferredTranslationId = :trId, "
                    + "preferredTranslationTitle = :trTitle, "
                    + "preferredVariantId = :variantId, "
                    + "preferredVariantLink = :variantLink, "
                    + "updatedAt = :updatedAt "
                    + "WHERE groupKey = :groupKey")
    void updatePreferredTranslation(
            String groupKey,
            int trId,
            String trTitle,
            String variantId,
            String variantLink,
            long updatedAt);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void upsertHistory(WatchHistoryEntity entity);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void insertHistoryList(List<WatchHistoryEntity> entities);

    @Query("SELECT * FROM watch_history ORDER BY watchedAt DESC")
    LiveData<List<WatchHistoryEntity>> observeAllHistory();

    @Query("SELECT * FROM watch_history")
    List<WatchHistoryEntity> getAllHistorySync();

    @Query("SELECT * FROM watch_history WHERE groupKey = :groupKey LIMIT 1")
    LiveData<WatchHistoryEntity> observeHistoryItem(String groupKey);

    @Query("SELECT * FROM watch_history WHERE groupKey = :groupKey LIMIT 1")
    WatchHistoryEntity getHistoryItemSync(String groupKey);

    @Query("DELETE FROM watch_history WHERE groupKey = :groupKey")
    void deleteHistoryItem(String groupKey);

    @Query("DELETE FROM watch_history")
    void clearHistory();

    @Query(
            "UPDATE watch_history SET watched = :watched "
                    + "WHERE groupKey = :groupKey AND season = :season AND episode = :episode")
    void updateHistoryWatchedFlag(String groupKey, int season, int episode, boolean watched);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void upsertEpisodeProgress(EpisodeProgressEntity entity);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void upsertEpisodeProgressList(List<EpisodeProgressEntity> entities);

    @Query("SELECT * FROM episode_progress WHERE groupKey = :groupKey")
    LiveData<List<EpisodeProgressEntity>> observeEpisodeProgress(String groupKey);

    @Query("SELECT * FROM episode_progress")
    List<EpisodeProgressEntity> getAllEpisodeProgressSync();

    @Query(
            "SELECT * FROM episode_progress "
                    + "WHERE groupKey = :groupKey AND season = :season AND episode = :episode LIMIT 1")
    EpisodeProgressEntity getEpisodeProgressSync(String groupKey, int season, int episode);

    @Query("DELETE FROM episode_progress")
    void clearEpisodeProgress();

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void upsertSearchQuery(SearchHistoryEntity entity);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void insertSearchHistoryList(List<SearchHistoryEntity> entities);

    @Query("SELECT * FROM search_history ORDER BY timestamp DESC LIMIT 20")
    LiveData<List<SearchHistoryEntity>> observeSearchHistory();

    @Query("SELECT * FROM search_history ORDER BY timestamp DESC")
    List<SearchHistoryEntity> getAllSearchHistorySync();

    @Query("DELETE FROM search_history WHERE `query` = :query")
    void deleteSearchQuery(String query);

    @Query("DELETE FROM search_history")
    void clearSearchHistory();
}
