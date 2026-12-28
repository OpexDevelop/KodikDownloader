package com.mrikso.kodikdownloader.model;

import java.util.List;

public class GroupedSearchItem {
    private final String key;
    private final SearchResultModel.Results primaryResult;
    private final List<SearchResultModel.Results> variants;

    public GroupedSearchItem(
            String key,
            SearchResultModel.Results primaryResult,
            List<SearchResultModel.Results> variants) {
        this.key = key;
        this.primaryResult = primaryResult;
        this.variants = variants;
    }

    public String getKey() {
        return key;
    }

    public SearchResultModel.Results getPrimaryResult() {
        return primaryResult;
    }

    public List<SearchResultModel.Results> getVariants() {
        return variants;
    }

    public SearchResultModel.Results.MaterialData getBestMaterialData() {
        if (primaryResult != null && primaryResult.getMaterialData() != null) {
            return primaryResult.getMaterialData();
        }
        if (variants != null) {
            for (SearchResultModel.Results r : variants) {
                if (r != null && r.getMaterialData() != null) {
                    return r.getMaterialData();
                }
            }
        }
        return null;
    }

    public String getPosterUrl() {
        if (primaryResult != null) {
            String url = primaryResult.getBestPosterUrl();
            if (url != null) return url;
        }
        if (variants != null) {
            for (SearchResultModel.Results r : variants) {
                if (r == null) continue;
                String url = r.getBestPosterUrl();
                if (url != null) return url;
            }
        }
        return null;
    }
}
