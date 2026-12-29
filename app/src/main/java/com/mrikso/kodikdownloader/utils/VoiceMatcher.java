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

    /**
     * Exact mapping: Kodik translation.id -> Anixart voiceover type.id
     * Built from the full kodik_translations.json & anixart_translations.json dumps.
     */
    private static final Map<Integer, Integer> KODIK_TO_ANIXART_ID = new HashMap<>();

    private static final Map<String, String> DUB_ALIASES = new HashMap<>();
    private static final Map<String, String> SUB_ALIASES = new HashMap<>();

    static {
        // --- Non-trivial / alias / transliteration / order mismatches ---
        KODIK_TO_ANIXART_ID.put(818, 8);     // Reanimedia -> Реанимедиа
        KODIK_TO_ANIXART_ID.put(1273, 32);   // Wakanim.Subtitles -> Субтитры | WA
        KODIK_TO_ANIXART_ID.put(1291, 46);   // Crunchyroll.Subtitles -> Субтитры | CR
        KODIK_TO_ANIXART_ID.put(1068, 68);   // Crunchyroll -> Проф. CR
        KODIK_TO_ANIXART_ID.put(1215, 64);   // Fronda Studio -> FRONDA
        KODIK_TO_ANIXART_ID.put(559, 16);    // KANSAI Studio -> Kansai
        KODIK_TO_ANIXART_ID.put(1396, 230);  // Толмачев Дмитрий -> Дмитрий Толмачев
        KODIK_TO_ANIXART_ID.put(2844, 304);  // BeyBeast.Subtitles -> Субтитры | BeyBeast Project
        KODIK_TO_ANIXART_ID.put(3605, 340);  // Подвал Мурой -> Muroi
        KODIK_TO_ANIXART_ID.put(3004, 285);  // Red Head Sound & Studio Band -> RHS & Studio Band
        KODIK_TO_ANIXART_ID.put(1892, 218);  // Perevodman -> Переводман
        KODIK_TO_ANIXART_ID.put(3084, 300);  // ТО Дубляжная -> Дубляжная
        KODIK_TO_ANIXART_ID.put(3359, 300);  // Дубляжная -> Дубляжная
        KODIK_TO_ANIXART_ID.put(610, 2);     // AniLibria.TV -> AniLibria
        KODIK_TO_ANIXART_ID.put(1354, 348);  // AniLibria.TV Old -> AniLibria Old
        KODIK_TO_ANIXART_ID.put(2495, 211);  // AniLibria.TV 18+ -> AniLibria 18+
        KODIK_TO_ANIXART_ID.put(3861, 365);  // AniLiberty -> AniLiberty
        KODIK_TO_ANIXART_ID.put(3961, 379);  // AniLiberty.Subtitles -> AniLiberty | Субтитры
        KODIK_TO_ANIXART_ID.put(1272, 31);   // AniLibria.Subtitles -> Субтитры | AniLibria
        KODIK_TO_ANIXART_ID.put(557, 22);    // JAM -> JAM CLUB
        KODIK_TO_ANIXART_ID.put(1009, 11);   // AniStar Многоголосый -> AniStar Многоголосый
        KODIK_TO_ANIXART_ID.put(910, 10);    // AniStar -> AniStar
        KODIK_TO_ANIXART_ID.put(2265, 182);  // AniStar Pro -> AniStar PRO
        KODIK_TO_ANIXART_ID.put(735, 23);    // 2x2 -> 2x2
        KODIK_TO_ANIXART_ID.put(2068, 171);  // 2x2 New -> 2x2 New
        KODIK_TO_ANIXART_ID.put(1920, 178);  // ТО Bamboo -> Bamboo
        KODIK_TO_ANIXART_ID.put(1356, 47);   // Kalabs Studio -> KalabStudio
        KODIK_TO_ANIXART_ID.put(3748, 419);  // AniHope Studio -> AniHope
        KODIK_TO_ANIXART_ID.put(1525, 369);  // AniLeague.TV -> AniLeague
        KODIK_TO_ANIXART_ID.put(869, 24);    // Субтитры -> Субтитры
        KODIK_TO_ANIXART_ID.put(2707, 346);  // AhsataNikaer.Subtitles -> AhsataNikaer | Субтитры
        KODIK_TO_ANIXART_ID.put(3991, 386);  // Amazon.Subtitles -> Amazon | Субтитры
        KODIK_TO_ANIXART_ID.put(3316, 375);  // LostLife Studio.Subtitles -> LostLife Studio | Субтитры
        KODIK_TO_ANIXART_ID.put(3320, 353);  // OPRUS.Subtitles -> OPRUS | Субтитры
        KODIK_TO_ANIXART_ID.put(3607, 341);  // VoiceLand.Subtitles -> VoiceLand | Субтитры
        KODIK_TO_ANIXART_ID.put(2845, 342);  // Gosha-nyan.Subtitles -> Gosha-nyan | Субтитры
        KODIK_TO_ANIXART_ID.put(2829, 311);  // RikuSempai.Subtitles -> RikuSempai | Субтитры
        KODIK_TO_ANIXART_ID.put(3295, 331);  // ёSub.Subtitles -> ёSub | Субтитры
        KODIK_TO_ANIXART_ID.put(3079, 296);  // Манипулятор.Subtitles -> Субтитры | МАНИПУЛЯТОР
        KODIK_TO_ANIXART_ID.put(1070, 19);   // MedusaSub.Subtitles -> Субтитры | MedusaSub
        KODIK_TO_ANIXART_ID.put(1554, 71);   // FSG Sanae.Subtitles -> Субтитры | Sanae
        KODIK_TO_ANIXART_ID.put(1669, 131);  // FSG VokiDoki.Subtitles -> FSG VokiDoki.Subtitles
        KODIK_TO_ANIXART_ID.put(1615, 88);   // FSG Younet Translate.Subtitles -> FSG Younet Translate.Subtitles
        KODIK_TO_ANIXART_ID.put(2777, 280);  // Alisma.Subtitles -> Alisma.Subtitles
        KODIK_TO_ANIXART_ID.put(2673, 259);  // FantomeSub.Subtitles -> FantomeSub.Subtitles
        KODIK_TO_ANIXART_ID.put(1724, 150);  // Naikō.Subtitles -> Субтитры | Naikō
        KODIK_TO_ANIXART_ID.put(1946, 141);  // Netflix.Subtitles -> Субтитры | Netflix
        KODIK_TO_ANIXART_ID.put(1601, 252);  // Pokefans Community.Subtitles -> Субтитры | Pokefans Community
        KODIK_TO_ANIXART_ID.put(1467, 7);    // SovetRomantica.Subtitles -> Субтитры | SovetRomantica
        KODIK_TO_ANIXART_ID.put(2820, 268);  // SubVost.Subtitles -> Субтитры | SubVost
        KODIK_TO_ANIXART_ID.put(1500, 108);  // YakuSub Studio.Subtitles -> Субтитры | YakuSub Studio
        KODIK_TO_ANIXART_ID.put(2148, 170);  // Ушастая озвучка.Subtitles -> Субтитры | Ушастая озвучка
        KODIK_TO_ANIXART_ID.put(1071, 20);   // AniRise.Subtitles -> Субтитры | AniRise
        KODIK_TO_ANIXART_ID.put(2458, 238);  // AniBoom.Subtitles -> Субтитры | AniBoom
        KODIK_TO_ANIXART_ID.put(2338, 221);  // AniBreeze.Subtitles -> Субтитры | AniBreeze
        KODIK_TO_ANIXART_ID.put(2808, 266);  // AniJoy.Subtitles -> Субтитры | AniJoy
        KODIK_TO_ANIXART_ID.put(1804, 148);  // AniMy.Subtitles -> Субтитры | AniMy
        KODIK_TO_ANIXART_ID.put(3191, 308);  // BanG Dream! Translations.Subtitles -> Субтитры | BanG Dream! Translations
        KODIK_TO_ANIXART_ID.put(3044, 291);  // FumoDub.Subtitles -> Субтитры | FumoDub
        KODIK_TO_ANIXART_ID.put(2529, 226);  // Kazoku Project.Subtitles -> Субтитры | Kazoku Project
        KODIK_TO_ANIXART_ID.put(1968, 158);  // Light Family.Subtitles -> Субтитры | Light Family
        KODIK_TO_ANIXART_ID.put(2447, 198);  // Akame.Subtitles -> Субтитры | Akame

        // --- Dubbing aliases ---
        DUB_ALIASES.put("anilibria", "anilibria");
        DUB_ALIASES.put("anilibriatv", "anilibria");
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
        DUB_ALIASES.put("профcr", "crunchyroll");
        DUB_ALIASES.put("amediateka", "amediateka");
        DUB_ALIASES.put("amedia", "amediateka");
        DUB_ALIASES.put("тодубляжная", "дубляжная");
        DUB_ALIASES.put("дубляжная", "дубляжная");
        DUB_ALIASES.put("jam", "jam");
        DUB_ALIASES.put("jamclub", "jam");
        DUB_ALIASES.put("fronda", "fronda");
        DUB_ALIASES.put("frondastudio", "fronda");
        DUB_ALIASES.put("kansai", "kansai");
        DUB_ALIASES.put("kansaistudio", "kansai");
        DUB_ALIASES.put("reanimedia", "reanimedia");
        DUB_ALIASES.put("реанимедиа", "reanimedia");
        DUB_ALIASES.put("perevodman", "perevodman");
        DUB_ALIASES.put("переводман", "perevodman");
        DUB_ALIASES.put("anileague", "anileague");
        DUB_ALIASES.put("anileaguetv", "anileague");
        DUB_ALIASES.put("anihope", "anihope");
        DUB_ALIASES.put("anihopestudio", "anihope");
        DUB_ALIASES.put("zonevision", "zonevision");
        DUB_ALIASES.put("zonevisionstudio", "zonevision");

        // --- Subtitle aliases ---
        SUB_ALIASES.put("cr", "crunchyroll");
        SUB_ALIASES.put("crunchyroll", "crunchyroll");
        SUB_ALIASES.put("crunch", "crunchyroll");
        SUB_ALIASES.put("wa", "wakanim");
        SUB_ALIASES.put("wak", "wakanim");
        SUB_ALIASES.put("wakanim", "wakanim");
        SUB_ALIASES.put("amedia", "amediateka");
        SUB_ALIASES.put("amediateka", "amediateka");
        SUB_ALIASES.put("aniliberty", "aniliberty");
        SUB_ALIASES.put("anilibria", "anilibria");
        SUB_ALIASES.put("beybeast", "beybeastproject");
        SUB_ALIASES.put("beybeastproject", "beybeastproject");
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

        Map<Integer, Long> viewsByAnixartId = new HashMap<>();
        Map<String, Long> dubExact = new HashMap<>();
        Map<String, Long> dubCanon = new HashMap<>();
        Map<String, Long> subExact = new HashMap<>();
        Map<String, Long> subCanon = new HashMap<>();

        for (AnixartVoiceInfo voice : anixartVoices) {
            if (voice == null) continue;
            if (voice.id > 0) {
                putMaxInt(viewsByAnixartId, voice.id, voice.viewCount);
            }
            if (TextUtils.isEmpty(voice.name)) continue;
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

            Long matched = null;

            // 1) Exact ID map from full Kodik <-> Anixart dumps
            Integer mappedAnixartId = KODIK_TO_ANIXART_ID.get(tr.getId());
            if (mappedAnixartId != null) {
                matched = viewsByAnixartId.get(mappedAnixartId);
            }

            // 2) Fallback: normalized name matching
            if (matched == null) {
                boolean isSub =
                        "subtitles".equalsIgnoreCase(tr.getType()) || looksLikeSubtitleName(title);
                Map<String, Long> exactMap = isSub ? subExact : dubExact;
                Map<String, Long> canonMap = isSub ? subCanon : dubCanon;

                matched = exactMap.get(compactKey(title));
                if (matched == null) {
                    for (String key : buildCanonicalKeys(title, isSub)) {
                        Long candidate = canonMap.get(key);
                        if (candidate != null) {
                            matched = candidate;
                            break;
                        }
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

    private static void putMaxInt(Map<Integer, Long> map, int key, long value) {
        Long prev = map.get(key);
        if (prev == null || value > prev) {
            map.put(key, value);
        }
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
