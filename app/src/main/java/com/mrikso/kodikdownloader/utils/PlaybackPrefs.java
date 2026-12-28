package com.mrikso.kodikdownloader.utils;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.preference.PreferenceManager;

import com.mrikso.kodikdownloader.downloader.DownloaderMode;

public class PlaybackPrefs {
    public static final String KEY_DOWNLOADER_MODE = "downloader_mode";
    public static final String KEY_PREFERRED_QUALITY = "preferred_quality";

    public static final String QUALITY_MAX = "MAX";
    public static final String QUALITY_ASK = "ASK";
    public static final String QUALITY_720 = "720";
    public static final String QUALITY_480 = "480";
    public static final String QUALITY_360 = "360";

    public static final String[] QUALITY_OPTIONS =
            new String[] {QUALITY_MAX, QUALITY_720, QUALITY_480, QUALITY_360, QUALITY_ASK};

    private final SharedPreferences prefs;

    public PlaybackPrefs(Context context) {
        this.prefs = PreferenceManager.getDefaultSharedPreferences(context.getApplicationContext());
    }

    public DownloaderMode getDownloaderMode() {
        int raw = prefs.getInt(KEY_DOWNLOADER_MODE, DownloaderMode.PLAYER.getMode());
        DownloaderMode mode = DownloaderMode.fromInt(raw);
        if (mode == DownloaderMode.ADM) {
            return DownloaderMode.PLAYER;
        }
        return mode;
    }

    public void setDownloaderMode(DownloaderMode mode) {
        prefs.edit().putInt(KEY_DOWNLOADER_MODE, mode.getMode()).apply();
    }

    public String getPreferredQuality() {
        String value = prefs.getString(KEY_PREFERRED_QUALITY, QUALITY_MAX);
        if (value == null || value.isEmpty()) {
            return QUALITY_MAX;
        }
        return value;
    }

    public void setPreferredQuality(String quality) {
        prefs.edit().putString(KEY_PREFERRED_QUALITY, quality).apply();
    }
}
