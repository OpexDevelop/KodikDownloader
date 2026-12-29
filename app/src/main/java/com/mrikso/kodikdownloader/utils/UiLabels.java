package com.mrikso.kodikdownloader.utils;

import android.content.Context;
import android.text.TextUtils;

import com.mrikso.kodikdownloader.R;
import com.mrikso.kodikdownloader.downloader.DownloaderMode;
import com.mrikso.kodikdownloader.model.BookmarkStatus;

public final class UiLabels {

    private UiLabels() {}

    public static String statusLabel(Context context, String status) {
        if (BookmarkStatus.WATCHING.equals(status)) {
            return context.getString(R.string.status_watching);
        }
        if (BookmarkStatus.COMPLETED.equals(status)) {
            return context.getString(R.string.status_completed);
        }
        if (BookmarkStatus.ON_HOLD.equals(status)) {
            return context.getString(R.string.status_on_hold);
        }
        if (BookmarkStatus.DROPPED.equals(status)) {
            return context.getString(R.string.status_dropped);
        }
        return context.getString(R.string.status_planned);
    }

    public static String modeShortLabel(Context context, DownloaderMode mode) {
        if (mode == null) {
            return context.getString(R.string.mode_short_player);
        }
        switch (mode) {
            case IDM:
                return context.getString(R.string.mode_short_idm);
            case BROWSER:
                return context.getString(R.string.mode_short_browser);
            case COPY:
                return context.getString(R.string.mode_short_copy);
            case SHARE:
                return context.getString(R.string.mode_short_share);
            case PLAYER:
            default:
                return context.getString(R.string.mode_short_player);
        }
    }

    public static String modeFullLabel(Context context, DownloaderMode mode) {
        if (mode == null) {
            return context.getString(R.string.menu_downloder_player);
        }
        switch (mode) {
            case IDM:
                return context.getString(R.string.menu_downloder_idm);
            case BROWSER:
                return context.getString(R.string.menu_downloder_browser);
            case COPY:
                return context.getString(R.string.menu_downloder_copy);
            case SHARE:
                return context.getString(R.string.menu_downloder_share);
            case PLAYER:
            default:
                return context.getString(R.string.menu_downloder_player);
        }
    }

    public static String modeShortLabelFromName(Context context, String modeName) {
        if (TextUtils.isEmpty(modeName)) {
            return "";
        }
        try {
            return modeShortLabel(context, DownloaderMode.valueOf(modeName));
        } catch (IllegalArgumentException e) {
            return modeName;
        }
    }

    public static String qualityLabel(Context context, String quality) {
        if (TextUtils.isEmpty(quality) || PlaybackPrefs.QUALITY_MAX.equals(quality)) {
            return context.getString(R.string.quality_max);
        }
        if (PlaybackPrefs.QUALITY_ASK.equals(quality)) {
            return context.getString(R.string.quality_ask);
        }
        return context.getString(R.string.quality_label_p, quality);
    }
}
