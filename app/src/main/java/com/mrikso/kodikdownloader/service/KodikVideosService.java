package com.mrikso.kodikdownloader.service;

import android.util.Base64;
import com.google.gson.Gson;
import com.mrikso.kodikdownloader.model.KodikUrlParams;

import java.io.IOException;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import okhttp3.FormBody;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

public class KodikVideosService {

    private static final String URL_PATTERN = "\"([0-9]+)p?\":\\[\\{\"src\":\"([^\"]+)";
    private static final String PLAYER_JS_PATTERN = "src=\"/(assets/js/app\\.player_[^\"]+\\.js)\"";
    private static final String USER_AGENT =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36";

    private final Gson gson;
    private final OkHttpClient client;

    public KodikVideosService() {
        gson = new Gson();
        client =
                new OkHttpClient.Builder()
                        .followRedirects(true)
                        .connectTimeout(15L, TimeUnit.SECONDS)
                        .readTimeout(20L, TimeUnit.SECONDS)
                        .callTimeout(25L, TimeUnit.SECONDS)
                        .build();
    }

    private static KodikVideosService kodikVideosService;

    public static KodikVideosService getInstance() {
        if (kodikVideosService == null) {
            kodikVideosService = new KodikVideosService();
        }
        return kodikVideosService;
    }

    public static Map<String, String> createDescendingQualityMap() {
        return new TreeMap<>(
                (a, b) -> {
                    int qa = parseQuality(a);
                    int qb = parseQuality(b);
                    if (qa != qb) {
                        return Integer.compare(qb, qa);
                    }
                    return b.compareToIgnoreCase(a);
                });
    }

    private static int parseQuality(String q) {
        if (q == null) return -1;
        String digits = q.replaceAll("[^0-9]", "");
        if (digits.isEmpty()) return -1;
        try {
            return Integer.parseInt(digits);
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    public String getVideos(String baseUrl) throws IOException {
        if (baseUrl == null || baseUrl.trim().isEmpty()) {
            return null;
        }
        String normalizedUrl = baseUrl.trim();
        if (normalizedUrl.startsWith("//")) {
            normalizedUrl = "https:" + normalizedUrl;
        }

        String ifRame = loadPage(normalizedUrl);
        if (ifRame == null || ifRame.isEmpty()) {
            return null;
        }

        String urlParamsJson = getMatcherResult("var urlParams = '([^']*)'", ifRame, 1);
        if (urlParamsJson == null || urlParamsJson.isEmpty()) {
            return null;
        }

        KodikUrlParams params = gson.fromJson(urlParamsJson, KodikUrlParams.class);
        if (params == null) {
            return null;
        }

        String type = getMatcherResult("vInfo\\.type = '([^']+)'", ifRame, 1);
        String hash = getMatcherResult("vInfo\\.hash = '([^']+)'", ifRame, 1);
        String id = getMatcherResult("vInfo\\.id = '([^']+)'", ifRame, 1);
        String playerJsUrl = getMatcherResult(PLAYER_JS_PATTERN, ifRame, 1);

        if (type == null || hash == null || id == null || playerJsUrl == null || playerJsUrl.isEmpty()) {
            return null;
        }

        String domain = extractDomain(normalizedUrl);
        String playerJs = loadPage(String.format("https://%s/%s", domain, playerJsUrl));
        if (playerJs == null || playerJs.isEmpty()) {
            return null;
        }

        String encodedEndpoint =
                getMatcherResult("type:\"POST\",url:atob\\(\"([^\"]+)\"\\)", playerJs, 1);
        String decodedUrl = decodeBase64(encodedEndpoint);
        if (decodedUrl == null || decodedUrl.isEmpty()) {
            return null;
        }

        String url = String.format("https://%s%s", domain, decodedUrl);
        RequestBody formBody =
                new FormBody.Builder()
                        .add("d", safe(params.getD()))
                        .add("d_sign", safe(params.getDSign()))
                        .add("pd", safe(params.getPd()))
                        .add("pd_sign", safe(params.getPdSign()))
                        .add("ref", safe(params.getRef()))
                        .add("ref_sign", safe(params.getRefSign()))
                        .add("bad_user", "false")
                        .add("cdn_is_working", "true")
                        .add("type", type)
                        .add("hash", hash)
                        .add("id", id)
                        .add("info", "{}")
                        .build();
        return loadPage(url, formBody);
    }

    public Map<String, String> getVideosMap(String url) {
        Map<String, String> videoLinksMap = createDescendingQualityMap();
        try {
            String json = getVideos(url);
            if (json == null || json.isEmpty()) {
                return videoLinksMap;
            }
            Pattern pat = Pattern.compile(URL_PATTERN);
            Matcher mat = pat.matcher(json);
            while (mat.find()) {
                String quality = mat.group(1);
                String decoded = decodeUrl(mat.group(2));
                if (quality != null && decoded != null && !decoded.isEmpty()) {
                    videoLinksMap.put(quality, decoded);
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        return videoLinksMap;
    }

    private String loadPage(String url, RequestBody formBody) throws IOException {
        Request request =
                new Request.Builder()
                        .addHeader("User-Agent", USER_AGENT)
                        .addHeader("X-Requested-With", "XMLHttpRequest")
                        .url(url)
                        .post(formBody)
                        .build();
        try (Response response = client.newCall(request).execute()) {
            if (!response.isSuccessful() || response.body() == null) {
                return null;
            }
            return response.body().string();
        }
    }

    private String loadPage(String url) throws IOException {
        Request request =
                new Request.Builder()
                        .addHeader("User-Agent", USER_AGENT)
                        .url(url)
                        .build();
        try (Response response = client.newCall(request).execute()) {
            if (!response.isSuccessful() || response.body() == null) {
                return null;
            }
            return response.body().string();
        }
    }

    private String getMatcherResult(String regex, String content, int group) {
        if (content == null) return null;
        Pattern pattern = Pattern.compile(regex);
        Matcher matcher = pattern.matcher(content);
        if (matcher.find()) {
            return matcher.group(group);
        }
        return null;
    }

    private String decodeUrl(String encoded) {
        if (encoded == null || encoded.isEmpty()) {
            return null;
        }
        String url;
        if (!encoded.contains("manifest.m3u8")) {
            String base64 = rot13(encoded);
            url = decodeUrlBase64(base64);
        } else {
            url = encoded;
        }
        if (url == null || url.isEmpty()) {
            return null;
        }
        if (url.startsWith("//")) {
            url = "https:" + url;
        }
        return url;
    }

    private String rot13(String input) {
        StringBuilder result = new StringBuilder();
        for (char c : input.toCharArray()) {
            if (Character.isLetter(c)) {
                char base = Character.isUpperCase(c) ? 'A' : 'a';
                result.append((char) (base + (c - base + 18) % 26));
            } else {
                result.append(c);
            }
        }
        return result.toString();
    }

    public static String decodeUrlBase64(String encodedBase64) {
        if (encodedBase64 == null || encodedBase64.isEmpty()) {
            return null;
        }
        try {
            encodedBase64 = encodedBase64.replace('-', '+').replace('_', '/');
            int padding = (4 - encodedBase64.length() % 4) % 4;
            encodedBase64 += "=".repeat(padding);
            return new String(Base64.decode(encodedBase64, Base64.NO_WRAP));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private String decodeBase64(String encodedBase64) {
        if (encodedBase64 == null || encodedBase64.isEmpty()) {
            return null;
        }
        try {
            return new String(Base64.decode(encodedBase64, Base64.NO_WRAP));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private static String safe(String value) {
        return value != null ? value : "";
    }

    private static String extractDomain(String url) {
        int startIndex = url.indexOf("//");
        if (startIndex != -1) {
            startIndex += 2;
        } else {
            startIndex = 0;
        }
        int endIndex = url.indexOf('/', startIndex);
        if (endIndex == -1) {
            endIndex = url.length();
        }
        return url.substring(startIndex, endIndex);
    }
}
