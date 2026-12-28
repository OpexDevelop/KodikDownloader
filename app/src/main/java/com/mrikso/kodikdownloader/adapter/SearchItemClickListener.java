package com.mrikso.kodikdownloader.adapter;

import com.mrikso.kodikdownloader.model.GroupedSearchItem;

public interface SearchItemClickListener {
    void onTitleClicked(GroupedSearchItem item);
    void onTitleBatchDownloadClicked(GroupedSearchItem item);
}
