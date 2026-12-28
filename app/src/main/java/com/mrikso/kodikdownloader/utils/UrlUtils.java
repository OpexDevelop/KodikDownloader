package com.mrikso.kodikdownloader.utils;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class UrlUtils {

    public static class ParsedQuery {
        public final int mode;
        public final String id;

        public ParsedQuery(int mode, String id) {
            this.mode = mode;
            this.id = id;
        }
    }

    private static final Pattern IMDB_PATTERN =
            Pattern.compile("(?:https?://)?(?:www\\.|m\\.)?imdb\\.com/title/(tt\\d+)", Pattern.CASE_INSENSITIVE);
    private static final Pattern KINOPOISK_PATTERN =
            Pattern.compile("(?:https?://)?(?:www\\.)?kinopoisk\\.ru/(?:film|series)/(\\d+)", Pattern.CASE_INSENSITIVE);
    private static final Pattern SHIKIMORI_PATTERN =
            Pattern.compile("(?:https?://)?(?:www\\.)?shikimori\\.[a-z]+/animes?/[a-z]?(\\d+)", Pattern.CASE_INSENSITIVE);

    public static ParsedQuery parse(String input) {
        if (input == null) return null;
        String trimmed = input.trim();
        if (trimmed.isEmpty()) return null;

        String shiki = getShikimoriIdFromUrl(trimmed);
        if (shiki != null) return new ParsedQuery(1, shiki);

        String kp = getKinopoiskIdFromUrl(trimmed);
        if (kp != null) return new ParsedQuery(2, kp);

        String imdb = getImdbIdFromUrl(trimmed);
        if (imdb != null) return new ParsedQuery(3, imdb);

        return null;
    }

    public static String getImdbIdFromUrl(String url) {
        if (url == null) return null;
        Matcher matcher = IMDB_PATTERN.matcher(url);
        return matcher.find() ? matcher.group(1) : null;
    }

    public static String getKinopoiskIdFromUrl(String url) {
        if (url == null) return null;
        Matcher matcher = KINOPOISK_PATTERN.matcher(url);
        return matcher.find() ? matcher.group(1) : null;
    }

    public static String getShikimoriIdFromUrl(String url) {
        if (url == null) return null;
        Matcher matcher = SHIKIMORI_PATTERN.matcher(url);
        return matcher.find() ? matcher.group(1) : null;
    }
}
