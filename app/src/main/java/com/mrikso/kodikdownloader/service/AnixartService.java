package com.mrikso.kodikdownloader.service;

import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mrikso.kodikdownloader.model.AnixartVoiceInfo;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

public class AnixartService {

    public interface Callback {
        void onResult(List<AnixartVoiceInfo> voices);
    }

    private static final String BASE_URL = "https://api-s.anixsekai.com";
    private static final String USER_AGENT =
            "AnixartApp/8.5.2-26032112 (Android 14; SDK 34; arm64-v8a; Google Pixel 8; ru)";
    private static final MediaType JSON_MEDIA_TYPE =
            MediaType.parse("application/json; charset=utf-8");

    private static final long MISS_CACHE_TTL_MS = 10L * 60L * 1000L;
    private static final int MIN_MATCH_SCORE = 35;

    private static final Pattern BRACKETS_PATTERN = Pattern.compile("\\[[^\\]]*\\]");
    private static final Pattern PARENS_PATTERN = Pattern.compile("\\([^\\)]*\\)");
    private static final Pattern NON_ALNUM = Pattern.compile("[^\\p{L}\\p{Nd}]+");
    private static final Pattern TV_SEASON_PATTERN =
            Pattern.compile("(?iu)(?:тв|tv)\\s*[-–]?\\s*(\\d+)");
    private static final Pattern SEASON_NUM_PATTERN =
            Pattern.compile("(?iu)(\\d+)\\s*(?:сезон|season|s)");
    private static final Pattern SEASON_WORD_PATTERN =
            Pattern.compile("(?iu)(?:сезон|season)\\s*(\\d+)");

    private static volatile AnixartService instance;

    private final OkHttpClient client;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final Map<String, List<AnixartVoiceInfo>> positiveCache = new ConcurrentHashMap<>();
    private final Map<String, Long> missCache = new ConcurrentHashMap<>();

    public static AnixartService getInstance() {
        if (instance == null) {
            synchronized (AnixartService.class) {
                if (instance == null) {
                    instance = new AnixartService();
                }
            }
        }
        return instance;
    }

    private AnixartService() {
        client =
                new OkHttpClient.Builder()
                        .followRedirects(true)
                        .connectTimeout(8L, TimeUnit.SECONDS)
                        .readTimeout(10L, TimeUnit.SECONDS)
                        .callTimeout(15L, TimeUnit.SECONDS)
                        .build();
    }

    public void fetchVoicesForTitle(
            String cacheKey,
            String titleRu,
            String titleOrig,
            int year,
            int episodesCount,
            boolean isSerial,
            Callback callback) {
        if (callback == null) return;
        final String key = cacheKey != null ? cacheKey : "";

        List<AnixartVoiceInfo> cached = positiveCache.get(key);
        if (cached != null) {
            mainHandler.post(() -> callback.onResult(cached));
            return;
        }
        Long missedAt = missCache.get(key);
        if (missedAt != null && (System.currentTimeMillis() - missedAt) < MISS_CACHE_TTL_MS) {
            mainHandler.post(() -> callback.onResult(Collections.emptyList()));
            return;
        }

        executor.execute(
                () -> {
                    List<AnixartVoiceInfo> voices = Collections.emptyList();
                    try {
                        voices =
                                loadVoicesInternal(
                                        titleRu, titleOrig, year, episodesCount, isSerial);
                    } catch (Throwable ignored) {
                        voices = Collections.emptyList();
                    }

                    if (!key.isEmpty()) {
                        if (!voices.isEmpty()) {
                            positiveCache.put(key, voices);
                            missCache.remove(key);
                        } else {
                            missCache.put(key, System.currentTimeMillis());
                        }
                    }

                    final List<AnixartVoiceInfo> delivered = voices;
                    mainHandler.post(() -> callback.onResult(delivered));
                });
    }

    private List<AnixartVoiceInfo> loadVoicesInternal(
            String titleRu, String titleOrig, int year, int episodesCount, boolean isSerial) {
        List<String> queries = new ArrayList<>();
        String cleanRu = cleanQueryTitle(titleRu);
        String cleanOrig = cleanQueryTitle(titleOrig);
        if (!cleanRu.isEmpty()) queries.add(cleanRu);
        if (!cleanOrig.isEmpty() && !cleanOrig.equalsIgnoreCase(cleanRu)) queries.add(cleanOrig);

        if (queries.isEmpty()) {
            return Collections.emptyList();
        }

        int targetSeason = extractSeasonNumber(titleRu);
        if (targetSeason == 0) {
            targetSeason = extractSeasonNumber(titleOrig);
        }

        ReleaseCandidate bestCandidate = null;
        int bestScore = Integer.MIN_VALUE;

        for (String query : queries) {
            List<ReleaseCandidate> candidates = searchReleases(query);
            for (ReleaseCandidate c : candidates) {
                int score =
                        scoreCandidate(
                                c, titleRu, titleOrig, year, episodesCount, isSerial, targetSeason);
                if (score > bestScore) {
                    bestScore = score;
                    bestCandidate = c;
                }
            }
            if (bestScore >= 90) {
                break;
            }
        }

        if (bestCandidate == null || bestScore < MIN_MATCH_SCORE || bestCandidate.id <= 0) {
            return Collections.emptyList();
        }

        return fetchEpisodeTypes(bestCandidate.id);
    }

    private List<ReleaseCandidate> searchReleases(String query) {
        List<ReleaseCandidate> list = new ArrayList<>();
        try {
            JsonObject bodyObj = new JsonObject();
            bodyObj.addProperty("query", query);
            bodyObj.addProperty("searchBy", 0);

            RequestBody body = RequestBody.create(bodyObj.toString(), JSON_MEDIA_TYPE);
            Request request =
                    new Request.Builder()
                            .url(BASE_URL + "/search/releases/0?token=")
                            .addHeader("User-Agent", USER_AGENT)
                            .addHeader("API-Version", "v2")
                            .post(body)
                            .build();

            try (Response response = client.newCall(request).execute()) {
                if (!response.isSuccessful() || response.body() == null) {
                    return list;
                }
                String raw = response.body().string();
                JsonObject root = parseJsonObject(raw);
                if (root == null || getInt(root, "code", -1) != 0) {
                    return list;
                }
                JsonArray releases = getArray(root, "releases");
                if (releases == null) {
                    return list;
                }
                for (JsonElement el : releases) {
                    if (!el.isJsonObject()) continue;
                    JsonObject obj = el.getAsJsonObject();
                    int id = getInt(obj, "id", 0);
                    if (id <= 0) continue;

                    ReleaseCandidate c = new ReleaseCandidate();
                    c.id = id;
                    c.titleRu = getString(obj, "title_ru");
                    if (c.titleRu.isEmpty()) c.titleRu = getString(obj, "title");
                    c.titleOrig = getString(obj, "title_original");
                    c.year = getInt(obj, "year", 0);
                    c.episodesTotal = getInt(obj, "episodes_total", 0);
                    c.episodesReleased = getInt(obj, "episodes_released", 0);
                    c.categoryName = extractLabel(obj.get("category"));
                    list.add(c);
                }
            }
        } catch (Throwable ignored) {
            return Collections.emptyList();
        }
        return list;
    }

    private List<AnixartVoiceInfo> fetchEpisodeTypes(int releaseId) {
        List<AnixartVoiceInfo> list = new ArrayList<>();
        try {
            Request request =
                    new Request.Builder()
                            .url(BASE_URL + "/episode/" + releaseId)
                            .addHeader("User-Agent", USER_AGENT)
                            .get()
                            .build();

            try (Response response = client.newCall(request).execute()) {
                if (!response.isSuccessful() || response.body() == null) {
                    return list;
                }
                String raw = response.body().string();
                JsonObject root = parseJsonObject(raw);
                if (root == null || getInt(root, "code", -1) != 0) {
                    return list;
                }
                JsonArray types = getArray(root, "types");
                if (types == null) {
                    return list;
                }
                for (JsonElement el : types) {
                    if (!el.isJsonObject()) continue;
                    JsonObject obj = el.getAsJsonObject();
                    int id = getInt(obj, "id", 0);
                    String name = getString(obj, "name");
                    boolean isSub = getBoolean(obj, "is_sub", false);
                    long views = getLong(obj, "view_count", 0L);
                    int eps = getInt(obj, "episodes_count", 0);
                    if (!name.isEmpty()) {
                        list.add(new AnixartVoiceInfo(id, name, isSub, views, eps));
                    }
                }
            }
        } catch (Throwable ignored) {
            return Collections.emptyList();
        }
        return list;
    }

    private int scoreCandidate(
            ReleaseCandidate c,
            String kodikRu,
            String kodikOrig,
            int kodikYear,
            int kodikEps,
            boolean kodikIsSerial,
            int kodikSeason) {
        int score = 0;

        String kOrigKey = normalizeTitle(cleanQueryTitle(kodikOrig));
        String cOrigKey = normalizeTitle(cleanQueryTitle(c.titleOrig));
        String kRuKey = normalizeTitle(cleanQueryTitle(kodikRu));
        String cRuKey = normalizeTitle(cleanQueryTitle(c.titleRu));

        boolean exactOrig = !kOrigKey.isEmpty() && kOrigKey.equals(cOrigKey);
        boolean exactRu = !kRuKey.isEmpty() && kRuKey.equals(cRuKey);

        if (exactOrig) {
            score += 60;
        } else if (!kOrigKey.isEmpty()
                && !cOrigKey.isEmpty()
                && collapseRepeats(kOrigKey).equals(collapseRepeats(cOrigKey))) {
            score += 50;
        } else if (!kOrigKey.isEmpty()
                && !cOrigKey.isEmpty()
                && (kOrigKey.contains(cOrigKey) || cOrigKey.contains(kOrigKey))) {
            score += 20;
        }

        if (exactRu) {
            score += 55;
        } else if (!kRuKey.isEmpty()
                && !cRuKey.isEmpty()
                && (kRuKey.contains(cRuKey) || cRuKey.contains(kRuKey))) {
            score += 20;
        }

        if (kodikYear > 0 && c.year > 0) {
            int diff = Math.abs(kodikYear - c.year);
            if (diff == 0) {
                score += 40;
            } else if (diff == 1) {
                score += 15;
            } else if (diff > 2) {
                score -= 40;
            }
        }

        int cEps = c.episodesTotal > 0 ? c.episodesTotal : c.episodesReleased;
        if (kodikEps > 0 && cEps > 0) {
            int epDiff = Math.abs(kodikEps - cEps);
            if (epDiff == 0) {
                score += 30;
            } else if (epDiff <= 2) {
                score += 15;
            } else if (epDiff > 10 && kodikEps > 12) {
                score -= 20;
            }
        }

        if (!c.categoryName.isEmpty()) {
            String cat = c.categoryName.toLowerCase(Locale.ROOT);
            boolean cIsMovie = cat.contains("фильм") || cat.contains("movie");
            boolean cIsSerial = cat.contains("сериал") || cat.contains("serial");
            if (kodikIsSerial && cIsSerial) {
                score += 15;
            } else if (!kodikIsSerial && cIsMovie) {
                score += 15;
            } else if ((kodikIsSerial && cIsMovie) || (!kodikIsSerial && cIsSerial)) {
                score -= 25;
            }
        }

        int cSeason = extractSeasonNumber(c.titleRu);
        if (cSeason == 0) {
            cSeason = extractSeasonNumber(c.titleOrig);
        }
        if (kodikSeason >= 2 && cSeason == kodikSeason) {
            score += 25;
        } else if (kodikSeason >= 2 && cSeason > 0 && cSeason != kodikSeason) {
            score -= 25;
        } else if (kodikSeason <= 1 && cSeason >= 2) {
            score -= 20;
        }

        return score;
    }

    private String cleanQueryTitle(String raw) {
        if (TextUtils.isEmpty(raw)) return "";
        String s = BRACKETS_PATTERN.matcher(raw).replaceAll(" ");
        s = PARENS_PATTERN.matcher(s).replaceAll(" ");
        s = s.replaceAll("\\s+", " ").trim();
        return s;
    }

    private String normalizeTitle(String raw) {
        if (TextUtils.isEmpty(raw)) return "";
        String s = raw.toLowerCase(Locale.ROOT).replace('ё', 'е');
        return NON_ALNUM.matcher(s).replaceAll("");
    }

    private String collapseRepeats(String s) {
        if (s.length() <= 1) return s;
        StringBuilder out = new StringBuilder(s.length());
        char prev = 0;
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            if (ch != prev) {
                out.append(ch);
                prev = ch;
            }
        }
        return out.toString();
    }

    private int extractSeasonNumber(String raw) {
        if (TextUtils.isEmpty(raw)) return 0;
        String lower = raw.toLowerCase(Locale.ROOT);
        Matcher m = TV_SEASON_PATTERN.matcher(lower);
        if (m.find()) return parsePositiveInt(m.group(1));
        m = SEASON_NUM_PATTERN.matcher(lower);
        if (m.find()) return parsePositiveInt(m.group(1));
        m = SEASON_WORD_PATTERN.matcher(lower);
        if (m.find()) return parsePositiveInt(m.group(1));
        if (lower.contains("пятый сезон") || lower.contains("5 сезон")) return 5;
        if (lower.contains("четвертый сезон") || lower.contains("четвёртый сезон")) return 4;
        if (lower.contains("третий сезон")) return 3;
        if (lower.contains("второй сезон")) return 2;
        if (lower.contains("первый сезон")) return 1;
        return 0;
    }

    private int parsePositiveInt(String s) {
        if (s == null) return 0;
        try {
            return Integer.parseInt(s);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private JsonObject parseJsonObject(String raw) {
        if (TextUtils.isEmpty(raw)) return null;
        String trimmed = raw.trim();
        if (!trimmed.startsWith("{")) return null;
        JsonElement el = JsonParser.parseString(trimmed);
        return el.isJsonObject() ? el.getAsJsonObject() : null;
    }

    private JsonArray getArray(JsonObject obj, String key) {
        if (obj == null || !obj.has(key) || obj.get(key).isJsonNull()) return null;
        JsonElement el = obj.get(key);
        return el.isJsonArray() ? el.getAsJsonArray() : null;
    }

    private String getString(JsonObject obj, String key) {
        if (obj == null || !obj.has(key) || obj.get(key).isJsonNull()) return "";
        try {
            return obj.get(key).getAsString().trim();
        } catch (Exception e) {
            return "";
        }
    }

    private int getInt(JsonObject obj, String key, int fallback) {
        if (obj == null || !obj.has(key) || obj.get(key).isJsonNull()) return fallback;
        try {
            return obj.get(key).getAsInt();
        } catch (Exception e) {
            try {
                return Integer.parseInt(obj.get(key).getAsString().trim());
            } catch (Exception ignored) {
                return fallback;
            }
        }
    }

    private long getLong(JsonObject obj, String key, long fallback) {
        if (obj == null || !obj.has(key) || obj.get(key).isJsonNull()) return fallback;
        try {
            return obj.get(key).getAsLong();
        } catch (Exception e) {
            try {
                return Long.parseLong(obj.get(key).getAsString().trim());
            } catch (Exception ignored) {
                return fallback;
            }
        }
    }

    private boolean getBoolean(JsonObject obj, String key, boolean fallback) {
        if (obj == null || !obj.has(key) || obj.get(key).isJsonNull()) return fallback;
        try {
            return obj.get(key).getAsBoolean();
        } catch (Exception e) {
            return fallback;
        }
    }

    private String extractLabel(JsonElement el) {
        if (el == null || el.isJsonNull()) return "";
        if (el.isJsonPrimitive()) {
            return el.getAsString().trim();
        }
        if (el.isJsonObject()) {
            JsonObject o = el.getAsJsonObject();
            String name = getString(o, "name");
            return !name.isEmpty() ? name : getString(o, "title");
        }
        return "";
    }

    private static class ReleaseCandidate {
        int id;
        String titleRu = "";
        String titleOrig = "";
        int year;
        int episodesTotal;
        int episodesReleased;
        String categoryName = "";
    }
}
