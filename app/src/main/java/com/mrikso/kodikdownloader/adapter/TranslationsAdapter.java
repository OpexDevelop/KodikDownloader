package com.mrikso.kodikdownloader.adapter;

import android.content.Context;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.mrikso.kodikdownloader.R;
import com.mrikso.kodikdownloader.databinding.ListTranslationItemBinding;
import com.mrikso.kodikdownloader.model.SearchResultModel;
import com.mrikso.kodikdownloader.utils.FavoriteTranslationsPrefs;
import com.mrikso.kodikdownloader.utils.VoiceMatcher;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class TranslationsAdapter
        extends RecyclerView.Adapter<TranslationsAdapter.ViewHolder> {

    public interface OnTranslationItemListener {
        void onTranslationSelected(SearchResultModel.Results result);
        void onFavoriteToggled(SearchResultModel.Results result);
    }

    private List<SearchResultModel.Results> items = new ArrayList<>();
    private final Map<String, Long> viewCounts = new HashMap<>();
    private String groupTitle = "";
    private FavoriteTranslationsPrefs favoritePrefs;
    private OnTranslationItemListener listener;

    private String lastVariantId;
    private int lastTranslationId;
    private String lastTranslationTitle;

    public void setFavoritePrefs(FavoriteTranslationsPrefs favoritePrefs) {
        this.favoritePrefs = favoritePrefs;
    }

    public void setLastUsed(int translationId, String translationTitle, String variantId) {
        this.lastTranslationId = translationId;
        this.lastTranslationTitle = translationTitle;
        this.lastVariantId = variantId;
    }

    public void setViewCounts(Map<String, Long> counts) {
        viewCounts.clear();
        if (counts != null) {
            viewCounts.putAll(counts);
        }
    }

    public void setItems(List<SearchResultModel.Results> items, String groupTitle) {
        this.items = items != null ? items : new ArrayList<>();
        this.groupTitle = groupTitle != null ? groupTitle : "";
        notifyDataSetChanged();
    }

    public void setListener(OnTranslationItemListener listener) {
        this.listener = listener;
    }

    private boolean isLastUsed(SearchResultModel.Results result) {
        if (result == null) return false;
        if (!TextUtils.isEmpty(lastVariantId) && lastVariantId.equals(result.getId())) {
            return true;
        }
        SearchResultModel.Results.Translation tr = result.getTranslation();
        if (tr == null) return false;
        if (lastTranslationId > 0 && lastTranslationId == tr.getId()) {
            return true;
        }
        return !TextUtils.isEmpty(lastTranslationTitle)
                && lastTranslationTitle.equalsIgnoreCase(tr.getTitle());
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        LayoutInflater inflater = LayoutInflater.from(parent.getContext());
        ListTranslationItemBinding binding =
                ListTranslationItemBinding.inflate(inflater, parent, false);
        return new ViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        holder.bind(items.get(position));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    protected class ViewHolder extends RecyclerView.ViewHolder {
        private final ListTranslationItemBinding binding;

        public ViewHolder(@NonNull ListTranslationItemBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        public void bind(SearchResultModel.Results result) {
            Context context = binding.getRoot().getContext();
            SearchResultModel.Results.Translation tr = result.getTranslation();

            String trName =
                    tr != null && !TextUtils.isEmpty(tr.getTitle())
                            ? tr.getTitle()
                            : context.getString(R.string.unknown_translation);
            binding.translationName.setText(trName);
            binding.lastUsedBadge.setVisibility(isLastUsed(result) ? View.VISIBLE : View.GONE);

            List<String> infoParts = new ArrayList<>();
            boolean isSerial = result.getType() != null && result.getType().contains("serial");

            if (isSerial) {
                String ep =
                        context.getResources()
                                .getQuantityString(
                                        R.plurals.episode_hint,
                                        result.getEpisodesCount(),
                                        result.getEpisodesCount());
                String season = context.getString(R.string.season_hint, result.getLastSeason());
                infoParts.add(String.format("%s (%s)", ep, season));
            }

            if (!TextUtils.isEmpty(result.getTitle()) && !result.getTitle().equals(groupTitle)) {
                infoParts.add(result.getTitle());
            }

            if (tr != null && !TextUtils.isEmpty(tr.getType())) {
                if ("voice".equalsIgnoreCase(tr.getType())) {
                    infoParts.add(context.getString(R.string.translation_type_voice));
                } else if ("subtitles".equalsIgnoreCase(tr.getType())) {
                    infoParts.add(context.getString(R.string.translation_type_subtitles));
                } else {
                    infoParts.add(tr.getType());
                }
            }

            if (!TextUtils.isEmpty(result.getQuality())) {
                infoParts.add(result.getQuality());
            }
            if (result.isCamrip()) {
                infoParts.add("CamRip");
            }

            if (infoParts.isEmpty()) {
                binding.translationInfo.setVisibility(View.GONE);
            } else {
                binding.translationInfo.setVisibility(View.VISIBLE);
                binding.translationInfo.setText(TextUtils.join(" • ", infoParts));
            }

            Long views = viewCounts.get(VoiceMatcher.getVariantMapKey(result));
            if (views != null && views > 0L) {
                binding.viewsContainer.setVisibility(View.VISIBLE);
                binding.viewsText.setText(VoiceMatcher.formatViews(views));
            } else {
                binding.viewsContainer.setVisibility(View.GONE);
            }

            boolean isFav = favoritePrefs != null && favoritePrefs.isFavorite(tr);
            binding.favoriteIcon.setImageResource(
                    isFav ? R.drawable.ic_star_filled : R.drawable.ic_star_border);

            if (listener != null) {
                binding.getRoot().setOnClickListener(v -> listener.onTranslationSelected(result));
                binding.favoriteBtn.setOnClickListener(v -> listener.onFavoriteToggled(result));
            }
        }
    }
}
