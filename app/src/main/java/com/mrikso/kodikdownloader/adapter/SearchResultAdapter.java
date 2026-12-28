package com.mrikso.kodikdownloader.adapter;

import android.content.Context;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.mrikso.kodikdownloader.R;
import com.mrikso.kodikdownloader.databinding.ListSearchItemBinding;
import com.mrikso.kodikdownloader.model.GroupedSearchItem;
import com.mrikso.kodikdownloader.model.SearchResultModel;

import java.util.ArrayList;
import java.util.List;

public class SearchResultAdapter
        extends RecyclerView.Adapter<SearchResultAdapter.SearchResultViewHolder> {
    private List<GroupedSearchItem> results = new ArrayList<>();
    private SearchItemClickListener listener;

    public void setResults(List<GroupedSearchItem> results) {
        this.results = results != null ? results : new ArrayList<>();
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public SearchResultViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        LayoutInflater inflater = LayoutInflater.from(parent.getContext());
        ListSearchItemBinding searchItemBinding =
                ListSearchItemBinding.inflate(inflater, parent, false);
        return new SearchResultViewHolder(searchItemBinding);
    }

    @Override
    public void onBindViewHolder(@NonNull SearchResultViewHolder holder, int position) {
        holder.bind(results.get(position));
    }

    @Override
    public int getItemCount() {
        return results.size();
    }

    protected class SearchResultViewHolder extends RecyclerView.ViewHolder {
        private final ListSearchItemBinding searchItemBinding;

        public SearchResultViewHolder(@NonNull ListSearchItemBinding searchItemBinding) {
            super(searchItemBinding.getRoot());
            this.searchItemBinding = searchItemBinding;
        }

        public void bind(GroupedSearchItem group) {
            Context context = searchItemBinding.getRoot().getContext();
            SearchResultModel.Results primary = group.getPrimaryResult();

            String title = primary.getTitle();
            String subtitleFormatted =
                    TextUtils.isEmpty(primary.getTitleOrig())
                            ? String.valueOf(primary.getYear())
                            : String.format("%d / %s", primary.getYear(), primary.getTitleOrig());

            int translationsCount = group.getVariants().size();
            String translationSummary;
            if (translationsCount == 1) {
                translationSummary =
                        primary.getTranslation() != null
                                        && !TextUtils.isEmpty(primary.getTranslation().getTitle())
                                ? primary.getTranslation().getTitle()
                                : context.getString(R.string.unknown_translation);
            } else {
                translationSummary =
                        context.getResources()
                                .getQuantityString(
                                        R.plurals.translation_count,
                                        translationsCount,
                                        translationsCount);
            }

            boolean isSerial =
                    primary.getType() != null && primary.getType().contains("serial");
            if (isSerial) {
                String episode =
                        context.getResources()
                                .getQuantityString(
                                        R.plurals.episode_hint,
                                        primary.getEpisodesCount(),
                                        primary.getEpisodesCount());
                String season = context.getString(R.string.season_hint, primary.getLastSeason());
                String statusExt =
                        String.format("%s (%s) – %s", episode, season, translationSummary);
                searchItemBinding.titleStatus.setText(statusExt);
                searchItemBinding.download.setVisibility(View.VISIBLE);
            } else {
                searchItemBinding.titleStatus.setText(translationSummary);
                searchItemBinding.download.setVisibility(View.GONE);
            }

            searchItemBinding.titleName.setText(title);
            searchItemBinding.titleNameOrig.setText(subtitleFormatted);

            if (TextUtils.isEmpty(primary.getOtherTitle())) {
                searchItemBinding.titleNameOther.setVisibility(View.GONE);
            } else {
                searchItemBinding.titleNameOther.setVisibility(View.VISIBLE);
                searchItemBinding.titleNameOther.setText(primary.getOtherTitle());
            }

            if (listener != null) {
                searchItemBinding
                        .getRoot()
                        .setOnClickListener(v -> listener.onTitleClicked(group));
                searchItemBinding
                        .download
                        .setOnClickListener(v -> listener.onTitleBatchDownloadClicked(group));
            }
        }
    }

    public void setSearchItemClickListener(SearchItemClickListener listener) {
        this.listener = listener;
    }
}
