package com.mrikso.kodikdownloader.utils;

import android.text.TextUtils;

import com.mrikso.kodikdownloader.model.GroupedSearchItem;
import com.mrikso.kodikdownloader.model.SearchResultModel;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class SearchResultGrouper {

    public static List<GroupedSearchItem> group(List<SearchResultModel.Results> rawResults) {
        Map<String, List<SearchResultModel.Results>> groupedMap = new LinkedHashMap<>();
        if (rawResults == null) {
            return new ArrayList<>();
        }

        for (SearchResultModel.Results item : rawResults) {
            if (item == null) continue;
            String key = buildGroupKey(item);
            List<SearchResultModel.Results> bucket = groupedMap.get(key);
            if (bucket == null) {
                bucket = new ArrayList<>();
                groupedMap.put(key, bucket);
            }
            bucket.add(item);
        }

        List<GroupedSearchItem> output = new ArrayList<>(groupedMap.size());
        for (Map.Entry<String, List<SearchResultModel.Results>> entry : groupedMap.entrySet()) {
            List<SearchResultModel.Results> variants = entry.getValue();
            Collections.sort(
                    variants,
                    (a, b) -> {
                        int seasonCmp = Integer.compare(b.getLastSeason(), a.getLastSeason());
                        if (seasonCmp != 0) return seasonCmp;
                        int epCmp = Integer.compare(b.getEpisodesCount(), a.getEpisodesCount());
                        if (epCmp != 0) return epCmp;
                        String ta =
                                a.getTranslation() != null && a.getTranslation().getTitle() != null
                                        ? a.getTranslation().getTitle()
                                        : "";
                        String tb =
                                b.getTranslation() != null && b.getTranslation().getTitle() != null
                                        ? b.getTranslation().getTitle()
                                        : "";
                        return ta.compareToIgnoreCase(tb);
                    });
            output.add(new GroupedSearchItem(entry.getKey(), variants.get(0), variants));
        }
        return output;
    }

    private static String buildGroupKey(SearchResultModel.Results r) {
        if (!TextUtils.isEmpty(r.getShikimoriId())) {
            return "shiki:" + r.getShikimoriId().trim();
        }
        if (!TextUtils.isEmpty(r.getKinopoiskId())) {
            return "kp:" + r.getKinopoiskId().trim();
        }
        if (!TextUtils.isEmpty(r.getImdbId())) {
            return "imdb:" + r.getImdbId().trim();
        }
        if (!TextUtils.isEmpty(r.getWorldartLink())) {
            return "wa:" + r.getWorldartLink().trim();
        }
        String title = r.getTitle() != null ? r.getTitle().trim().toLowerCase(Locale.ROOT) : "";
        String orig =
                r.getTitleOrig() != null ? r.getTitleOrig().trim().toLowerCase(Locale.ROOT) : "";
        String type = r.getType() != null ? r.getType().trim().toLowerCase(Locale.ROOT) : "";
        return "meta:" + title + "|" + r.getYear() + "|" + orig + "|" + type;
    }
}
