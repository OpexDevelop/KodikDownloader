package com.mrikso.kodikdownloader.adapter;

import android.content.Context;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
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
        ListSearchItemBinding binding = ListSearchItemBinding.inflate(inflater, parent, false);
        return new SearchResultViewHolder(binding);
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
        private final ListSearchItemBinding binding;

        public SearchResultViewHolder(@NonNull ListSearchItemBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        public void bind(GroupedSearchItem group) {
            Context context = binding.getRoot().getContext();
            SearchResultModel.Results primary = group.getPrimaryResult();

            String posterUrl = group.getPosterUrl();
            if (!TextUtils.isEmpty(posterUrl)) {
                Glide.with(binding.poster)
                        .load(posterUrl)
                        .placeholder(R.drawable.bg_poster_placeholder)
                        .error(R.drawable.bg_poster_placeholder)
                        .centerCrop()
                        .into(binding.poster);
            } else {
                Glide.with(binding.poster).clear(binding.poster);
                binding.poster.setImageResource(R.drawable.bg_poster_placeholder);
            }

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
                binding.titleStatus.setText(
                        String.format("%s (%s) – %s", episode, season, translationSummary));
            } else {
                binding.titleStatus.setText(translationSummary);
            }

            binding.titleName.setText(title);
            binding.titleNameOrig.setText(subtitleFormatted);

            if (TextUtils.isEmpty(primary.getOtherTitle())) {
                binding.titleNameOther.setVisibility(View.GONE);
            } else {
                binding.titleNameOther.setVisibility(View.VISIBLE);
                binding.titleNameOther.setText(primary.getOtherTitle());
            }

            if (listener != null) {
                binding.getRoot().setOnClickListener(v -> listener.onTitleClicked(group));
            }
        }
    }

    public void setSearchItemClickListener(SearchItemClickListener listener) {
        this.listener = listener;
    }
}
