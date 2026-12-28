package com.mrikso.kodikdownloader.utils;

import android.text.TextUtils;

import java.util.Map;

public class QualitySelector {

    public static class Selection {
        public final String quality;
        public final String url;

        public Selection(String quality, String url) {
            this.quality = quality;
            this.url = url;
        }
    }

    public static Selection resolve(Map<String, String> videoMap, String preferredQuality) {
        if (videoMap == null || videoMap.isEmpty()) {
            return null;
        }
        if (PlaybackPrefs.QUALITY_ASK.equals(preferredQuality)) {
            return null;
        }
        if (TextUtils.isEmpty(preferredQuality)
                || PlaybackPrefs.QUALITY_MAX.equals(preferredQuality)) {
            return firstValid(videoMap);
        }

        String exact = videoMap.get(preferredQuality);
        if (!TextUtils.isEmpty(exact)) {
            return new Selection(preferredQuality, exact);
        }

        int target = parseNumber(preferredQuality);
        if (target <= 0) {
            return firstValid(videoMap);
        }

        Selection bestLowerOrEqual = null;
        int bestLowerVal = -1;
        Selection lowestHigher = null;
        int lowestHigherVal = Integer.MAX_VALUE;

        for (Map.Entry<String, String> entry : videoMap.entrySet()) {
            if (TextUtils.isEmpty(entry.getValue())) continue;
            int q = parseNumber(entry.getKey());
            if (q <= 0) continue;

            if (q <= target && q > bestLowerVal) {
                bestLowerVal = q;
                bestLowerOrEqual = new Selection(entry.getKey(), entry.getValue());
            } else if (q > target && q < lowestHigherVal) {
                lowestHigherVal = q;
                lowestHigher = new Selection(entry.getKey(), entry.getValue());
            }
        }

        if (bestLowerOrEqual != null) {
            return bestLowerOrEqual;
        }
        if (lowestHigher != null) {
            return lowestHigher;
        }
        return firstValid(videoMap);
    }

    private static Selection firstValid(Map<String, String> videoMap) {
        for (Map.Entry<String, String> entry : videoMap.entrySet()) {
            if (!TextUtils.isEmpty(entry.getValue())) {
                return new Selection(entry.getKey(), entry.getValue());
            }
        }
        return null;
    }

    public static int parseNumber(String q) {
        if (q == null) return -1;
        String digits = q.replaceAll("[^0-9]", "");
        if (digits.isEmpty()) return -1;
        try {
            return Integer.parseInt(digits);
        } catch (NumberFormatException e) {
            return -1;
        }
    }
}
