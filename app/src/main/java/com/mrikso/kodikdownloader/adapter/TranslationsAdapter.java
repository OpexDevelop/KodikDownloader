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

import java.util.ArrayList;
import java.util.List;

public class TranslationsAdapter
        extends RecyclerView.Adapter<TranslationsAdapter.ViewHolder> {

    public interface OnTranslationItemListener {
        void onTranslationSelected(SearchResultModel.Results result);
        void onFavoriteToggled(SearchResultModel.Results result);
    }

    private List<SearchResultModel.Results> items = new ArrayList<>();
    private String groupTitle = "";
    private FavoriteTranslationsPrefs favoritePrefs;
    private OnTranslationItemListener listener;

    public void setFavoritePrefs(FavoriteTranslationsPrefs favoritePrefs) {
        this.favoritePrefs = favoritePrefs;
    }

    public void setItems(List<SearchResultModel.Results> items, String groupTitle) {
        this.items = items != null ? items : new ArrayList<>();
        this.groupTitle = groupTitle != null ? groupTitle : "";
        notifyDataSetChanged();
    }

    public void setListener(OnTranslationItemListener listener) {
        this.listener = listener;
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
