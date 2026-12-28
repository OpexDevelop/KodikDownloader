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
}
