package com.mrikso.kodikdownloader.utils;

import android.text.TextUtils;

import com.mrikso.kodikdownloader.model.AnixartVoiceInfo;
import com.mrikso.kodikdownloader.model.SearchResultModel;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

public final class VoiceMatcher {

    private static final String GENERIC_SUB_KEY = "__generic_sub__";
    private static final Pattern NON_ALNUM = Pattern.compile("[^\\p{L}\\p{Nd}]+");
    private static final Pattern DOMAIN_SUFFIX =
            Pattern.compile("\\.(tv|ru|org|net|com|me|cc|online)$", Pattern.CASE_INSENSITIVE);
    private static final Pattern SUB_TOKEN_PATTERN =
            Pattern.compile(
                    "(?iu)(?:^|[\\s.|\\-_/()\\[\\]]+)(субтитры|субтитр|subtitles|subtitle|subs|sub|суб)(?=$|[\\s.|\\-_/()\\[\\]]+)");
    private static final Pattern PREFIX_PATTERN =
            Pattern.compile("(?iu)^(?:то|творческое\\s+объединение|озвучка)\\s+");

    private static final Map<String, String> DUB_ALIASES = new HashMap<>();
    private static final Map<String, String> SUB_ALIASES = new HashMap<>();

    static {
        DUB_ALIASES.put("anilibria", "anilibria");
        DUB_ALIASES.put("anilibriatv", "anilibria");
        DUB_ALIASES.put("aniliberty", "anilibria");
        DUB_ALIASES.put("animevost", "animevost");
        DUB_ALIASES.put("animevostorg", "animevost");
        DUB_ALIASES.put("anidub", "anidub");
        DUB_ALIASES.put("anidubonline", "anidubonline");
        DUB_ALIASES.put("shizaproject", "shizaproject");
        DUB_ALIASES.put("shiza", "shizaproject");
        DUB_ALIASES.put("dreamcast", "dreamcast");
        DUB_ALIASES.put("studioband", "studioband");
        DUB_ALIASES.put("студийнаябанда", "studioband");
        DUB_ALIASES.put("crunchyroll", "crunchyroll");
        DUB_ALIASES.put("cr", "crunchyroll");
        DUB_ALIASES.put("amediateka", "amediateka");
        DUB_ALIASES.put("amedia", "amediateka");
        DUB_ALIASES.put("тодубляжная", "дубляжная");
        DUB_ALIASES.put("дубляжная", "дубляжная");
        DUB_ALIASES.put("jam", "jam");
        DUB_ALIASES.put("jamclub", "jam");

        SUB_ALIASES.put("cr", "crunchyroll");
        SUB_ALIASES.put("crunchyroll", "crunchyroll");
        SUB_ALIASES.put("crunch", "crunchyroll");
        SUB_ALIASES.put("wak", "wakanim");
        SUB_ALIASES.put("wakanim", "wakanim");
        SUB_ALIASES.put("amedia", "amediateka");
        SUB_ALIASES.put("amediateka", "amediateka");
        SUB_ALIASES.put("aniliberty", "anilibria");
        SUB_ALIASES.put("anilibria", "anilibria");
    }

    private VoiceMatcher() {}

    public static Map<String, Long> matchViews(
            List<SearchResultModel.Results> kodikVariants,
            List<AnixartVoiceInfo> anixartVoices) {
        Map<String, Long> result = new HashMap<>();
        if (kodikVariants == null
                || kodikVariants.isEmpty()
                || anixartVoices == null
                || anixartVoices.isEmpty()) {
            return result;
        }

        Map<String, Long> dubExact = new HashMap<>();
        Map<String, Long> dubCanon = new HashMap<>();
        Map<String, Long> subExact = new HashMap<>();
        Map<String, Long> subCanon = new HashMap<>();

        for (AnixartVoiceInfo voice : anixartVoices) {
            if (voice == null || TextUtils.isEmpty(voice.name)) continue;
            boolean isSub = voice.isSub || looksLikeSubtitleName(voice.name);
            Map<String, Long> exactMap = isSub ? subExact : dubExact;
            Map<String, Long> canonMap = isSub ? subCanon : dubCanon;

            String exactKey = compactKey(voice.name);
            if (!exactKey.isEmpty()) {
                putMax(exactMap, exactKey, voice.viewCount);
            }
            for (String key : buildCanonicalKeys(voice.name, isSub)) {
                putMax(canonMap, key, voice.viewCount);
            }
        }

        for (SearchResultModel.Results variant : kodikVariants) {
            if (variant == null || variant.getTranslation() == null) continue;
            SearchResultModel.Results.Translation tr = variant.getTranslation();
            String title = tr.getTitle();
            if (TextUtils.isEmpty(title)) continue;

            boolean isSub =
                    "subtitles".equalsIgnoreCase(tr.getType()) || looksLikeSubtitleName(title);
            Map<String, Long> exactMap = isSub ? subExact : dubExact;
            Map<String, Long> canonMap = isSub ? subCanon : dubCanon;

            Long matched = exactMap.get(compactKey(title));
            if (matched == null) {
                for (String key : buildCanonicalKeys(title, isSub)) {
                    Long candidate = canonMap.get(key);
                    if (candidate != null) {
                        matched = candidate;
                        break;
                    }
                }
            }

            if (matched != null && matched > 0L) {
                String variantKey = getVariantMapKey(variant);
                if (!TextUtils.isEmpty(variantKey)) {
                    result.put(variantKey, matched);
                }
            }
        }

        return result;
    }

    public static String getVariantMapKey(SearchResultModel.Results variant) {
        if (variant == null) return "";
        if (!TextUtils.isEmpty(variant.getId())) {
            return variant.getId();
        }
        return variant.getLink() != null ? variant.getLink() : "";
    }

    public static String formatViews(long views) {
        if (views <= 0L) {
            return "";
        }
        if (views < 1000L) {
            return String.valueOf(views);
        }
        if (views < 1_000_000L) {
            return (views / 1000L) + "K";
        }
        double millions = views / 1_000_000.0;
        String formatted = String.format(Locale.US, "%.1f", millions);
        if (formatted.endsWith(".0")) {
            formatted = formatted.substring(0, formatted.length() - 2);
        }
        return formatted + "M";
    }

    private static void putMax(Map<String, Long> map, String key, long value) {
        Long prev = map.get(key);
        if (prev == null || value > prev) {
            map.put(key, value);
        }
    }

    private static boolean looksLikeSubtitleName(String name) {
        if (TextUtils.isEmpty(name)) return false;
        String lower = name.toLowerCase(Locale.ROOT);
        return SUB_TOKEN_PATTERN.matcher(lower).find();
    }

    private static String compactKey(String raw) {
        if (raw == null) return "";
        String s = raw.trim().toLowerCase(Locale.ROOT).replace('ё', 'е');
        return NON_ALNUM.matcher(s).replaceAll("");
    }

    private static List<String> buildCanonicalKeys(String raw, boolean isSub) {
        List<String> keys = new ArrayList<>();
        if (TextUtils.isEmpty(raw)) return keys;

        String s = raw.trim().toLowerCase(Locale.ROOT).replace('ё', 'е');
        s = DOMAIN_SUFFIX.matcher(s).replaceAll("");
        s = PREFIX_PATTERN.matcher(s).replaceAll("");

        if (isSub) {
            String strippedSub = SUB_TOKEN_PATTERN.matcher(s).replaceAll(" ").trim();
            String subCompact = NON_ALNUM.matcher(strippedSub).replaceAll("");
            if (subCompact.isEmpty()) {
                keys.add(GENERIC_SUB_KEY);
                return keys;
            }
            keys.add(subCompact);
            String alias = SUB_ALIASES.get(subCompact);
            if (alias != null && !alias.equals(subCompact)) {
                keys.add(alias);
            }
            return keys;
        }

        String compact = NON_ALNUM.matcher(s).replaceAll("");
        if (!compact.isEmpty()) {
            keys.add(compact);
            String alias = DUB_ALIASES.get(compact);
            if (alias != null && !alias.equals(compact)) {
                keys.add(alias);
            }
        }
        return keys;
    }
}
