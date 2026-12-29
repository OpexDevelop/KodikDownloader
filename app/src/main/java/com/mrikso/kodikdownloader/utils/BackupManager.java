package com.mrikso.kodikdownloader.utils;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.Uri;
import android.text.TextUtils;

import androidx.preference.PreferenceManager;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.mrikso.kodikdownloader.db.AppDatabase;
import com.mrikso.kodikdownloader.db.BookmarkEntity;
import com.mrikso.kodikdownloader.db.EpisodeProgressEntity;
import com.mrikso.kodikdownloader.db.KodikDao;
import com.mrikso.kodikdownloader.db.SearchHistoryEntity;
import com.mrikso.kodikdownloader.db.WatchHistoryEntity;
import com.mrikso.kodikdownloader.model.BackupData;
import com.mrikso.kodikdownloader.model.BookmarkStatus;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class BackupManager {

    private static final String KEY_FAVORITES = "favorite_translations";
    private static final int MAX_BACKUP_CHARS = 50 * 1024 * 1024;
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private BackupManager() {}

    public static BackupData exportToUri(Context context, Uri uri) throws IOException {
        Context appCtx = context.getApplicationContext();
        AppDatabase db = AppDatabase.getInstance(appCtx);
        KodikDao dao = db.kodikDao();
        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(appCtx);

        BackupData data = new BackupData();
        data.format = BackupData.FORMAT_ID;
        data.version = BackupData.CURRENT_VERSION;
        data.exportedAt = System.currentTimeMillis();

        BackupData.PreferencesData prefsData = new BackupData.PreferencesData();
        if (prefs.contains(PlaybackPrefs.KEY_DOWNLOADER_MODE)) {
            prefsData.downloaderMode = prefs.getInt(PlaybackPrefs.KEY_DOWNLOADER_MODE, 5);
        }
        if (prefs.contains(PlaybackPrefs.KEY_PREFERRED_QUALITY)) {
            prefsData.preferredQuality =
                    prefs.getString(PlaybackPrefs.KEY_PREFERRED_QUALITY, PlaybackPrefs.QUALITY_MAX);
        }
        Set<String> favs = prefs.getStringSet(KEY_FAVORITES, null);
        prefsData.favoriteTranslations =
                favs != null ? new ArrayList<>(favs) : new ArrayList<>();
        data.preferences = prefsData;

        data.bookmarks = dao.getAllBookmarksSync();
        data.watchHistory = dao.getAllHistorySync();
        data.episodeProgress = dao.getAllEpisodeProgressSync();
        data.searchHistory = dao.getAllSearchHistorySync();

        String json = GSON.toJson(data);
        try (OutputStream os = appCtx.getContentResolver().openOutputStream(uri)) {
            if (os == null) {
                throw new IOException("Cannot open output stream");
            }
            try (BufferedWriter writer =
                    new BufferedWriter(new OutputStreamWriter(os, StandardCharsets.UTF_8))) {
                writer.write(json);
                writer.flush();
            }
        }
        return data;
    }

    public static BackupData readFromUri(Context context, Uri uri) throws IOException {
        Context appCtx = context.getApplicationContext();
        StringBuilder sb = new StringBuilder();
        try (InputStream is = appCtx.getContentResolver().openInputStream(uri)) {
            if (is == null) {
                throw new IOException("Cannot open input stream");
            }
            try (BufferedReader reader =
                    new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))) {
                char[] buf = new char[8192];
                int read;
                while ((read = reader.read(buf)) != -1) {
                    if (sb.length() + read > MAX_BACKUP_CHARS) {
                        throw new IOException("Backup file is too large");
                    }
                    sb.append(buf, 0, read);
                }
            }
        }

        BackupData data;
        try {
            data = GSON.fromJson(sb.toString(), BackupData.class);
        } catch (Exception e) {
            throw new IOException("Invalid JSON", e);
        }

        if (data == null) {
            throw new IOException("Empty backup");
        }
        boolean hasKnownFormat = BackupData.FORMAT_ID.equals(data.format);
        boolean hasAnySection =
                data.bookmarks != null
                        || data.watchHistory != null
                        || data.episodeProgress != null
                        || data.searchHistory != null
                        || data.preferences != null;
        if (!hasKnownFormat && !hasAnySection) {
            throw new IOException("Unrecognized backup format");
        }
        return data;
    }

    public static void restore(Context context, BackupData data, boolean replaceAll) {
        Context appCtx = context.getApplicationContext();
        AppDatabase db = AppDatabase.getInstance(appCtx);
        KodikDao dao = db.kodikDao();

        final List<BookmarkEntity> validBookmarks = new ArrayList<>();
        if (data.bookmarks != null) {
            for (BookmarkEntity b : data.bookmarks) {
                if (b == null || TextUtils.isEmpty(b.groupKey)) continue;
                if (TextUtils.isEmpty(b.status)) b.status = BookmarkStatus.PLANNED;
                validBookmarks.add(b);
            }
        }

        final List<WatchHistoryEntity> validHistory = new ArrayList<>();
        if (data.watchHistory != null) {
            for (WatchHistoryEntity h : data.watchHistory) {
                if (h == null || TextUtils.isEmpty(h.groupKey)) continue;
                validHistory.add(h);
            }
        }

        final List<EpisodeProgressEntity> validEpisodes = new ArrayList<>();
        if (data.episodeProgress != null) {
            for (EpisodeProgressEntity ep : data.episodeProgress) {
                if (ep == null || TextUtils.isEmpty(ep.groupKey)) continue;
                validEpisodes.add(ep);
            }
        }

        final List<SearchHistoryEntity> validSearch = new ArrayList<>();
        if (data.searchHistory != null) {
            for (SearchHistoryEntity s : data.searchHistory) {
                if (s == null || TextUtils.isEmpty(s.query)) continue;
                validSearch.add(s);
            }
        }

        db.runInTransaction(
                () -> {
                    if (replaceAll) {
                        dao.clearBookmarks();
                        dao.clearHistory();
                        dao.clearEpisodeProgress();
                        dao.clearSearchHistory();
                    }
                    if (!validBookmarks.isEmpty()) dao.insertBookmarks(validBookmarks);
                    if (!validHistory.isEmpty()) dao.insertHistoryList(validHistory);
                    if (!validEpisodes.isEmpty()) dao.upsertEpisodeProgressList(validEpisodes);
                    if (!validSearch.isEmpty()) dao.insertSearchHistoryList(validSearch);
                });

        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(appCtx);
        SharedPreferences.Editor editor = prefs.edit();
        if (replaceAll) {
            editor.remove(PlaybackPrefs.KEY_DOWNLOADER_MODE);
            editor.remove(PlaybackPrefs.KEY_PREFERRED_QUALITY);
            editor.remove(KEY_FAVORITES);
        }
        if (data.preferences != null) {
            if (data.preferences.downloaderMode != null) {
                editor.putInt(PlaybackPrefs.KEY_DOWNLOADER_MODE, data.preferences.downloaderMode);
            }
            if (!TextUtils.isEmpty(data.preferences.preferredQuality)) {
                editor.putString(
                        PlaybackPrefs.KEY_PREFERRED_QUALITY, data.preferences.preferredQuality);
            }
            if (data.preferences.favoriteTranslations != null) {
                Set<String> targetFavs = new HashSet<>();
                if (!replaceAll) {
                    Set<String> currentFavs = prefs.getStringSet(KEY_FAVORITES, null);
                    if (currentFavs != null) {
                        targetFavs.addAll(currentFavs);
                    }
                }
                for (String key : data.preferences.favoriteTranslations) {
                    if (!TextUtils.isEmpty(key)) {
                        targetFavs.add(key);
                    }
                }
                editor.putStringSet(KEY_FAVORITES, targetFavs);
            }
        }
        editor.apply();
    }
}
