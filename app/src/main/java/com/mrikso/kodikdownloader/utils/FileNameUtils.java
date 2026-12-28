package com.mrikso.kodikdownloader.utils;

import android.content.Context;
import android.text.TextUtils;

import com.mrikso.kodikdownloader.R;
import com.mrikso.kodikdownloader.model.EpisodeItem;

public class FileNameUtils {

    private static final int MAX_BASE_LENGTH = 180;

    public static String sanitize(String input) {
        if (input == null) {
            return "";
        }
        String s = input.replace('/', '-').replace('\\', '-');
        s = s.replaceAll("[:*?\"<>|\\x00-\\x1F]", "");
        s = s.replaceAll("\\s+", " ").trim();
        while (s.endsWith(".")) {
            s = s.substring(0, s.length() - 1).trim();
        }
        if (s.length() > MAX_BASE_LENGTH) {
            s = s.substring(0, MAX_BASE_LENGTH).trim();
        }
        return s;
    }

    public static String buildEpisodeFileName(
            Context context,
            String title,
            String translationTitle,
            boolean isSerial,
            EpisodeItem episodeItem) {
        String safeTitle = sanitize(title);
        if (safeTitle.isEmpty()) {
            safeTitle = "video";
        }

        StringBuilder fileName = new StringBuilder(safeTitle);
        if (isSerial && episodeItem != null) {
            String episodeLabel = context.getString(R.string.episode_hint, episodeItem.getEpisode());
            String seasonTitle = episodeItem.getTitle();
            if (!TextUtils.isEmpty(seasonTitle)) {
                episodeLabel = String.format("%s %s", seasonTitle, episodeLabel);
            }
            fileName.append(" — ").append(sanitize(episodeLabel));
        }

        String safeTranslation = sanitize(translationTitle);
        if (!safeTranslation.isEmpty()) {
            fileName.append(" [").append(safeTranslation).append("]");
        }

        fileName.append(".mp4");
        return fileName.toString();
    }
}
