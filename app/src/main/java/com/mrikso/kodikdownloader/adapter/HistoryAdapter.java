package com.mrikso.kodikdownloader.adapter;

import android.content.Context;
import android.text.TextUtils;
import android.text.format.DateUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.mrikso.kodikdownloader.R;
import com.mrikso.kodikdownloader.databinding.ListHistoryItemBinding;
import com.mrikso.kodikdownloader.db.WatchHistoryEntity;
import com.mrikso.kodikdownloader.utils.UiLabels;

import java.util.ArrayList;
import java.util.List;

public class HistoryAdapter extends RecyclerView.Adapter<HistoryAdapter.ViewHolder> {

    public interface OnHistoryListener {
        void onHistoryClicked(WatchHistoryEntity item);
        void onHistoryLongClicked(WatchHistoryEntity item);
        void onHistoryDeleteClicked(WatchHistoryEntity item);
    }

    private List<WatchHistoryEntity> items = new ArrayList<>();
    private OnHistoryListener listener;

    public void setItems(List<WatchHistoryEntity> items) {
        this.items = items != null ? items : new ArrayList<>();
        notifyDataSetChanged();
    }

    public void setListener(OnHistoryListener listener) {
        this.listener = listener;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        LayoutInflater inflater = LayoutInflater.from(parent.getContext());
        ListHistoryItemBinding binding = ListHistoryItemBinding.inflate(inflater, parent, false);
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
        private final ListHistoryItemBinding binding;

        public ViewHolder(@NonNull ListHistoryItemBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        public void bind(WatchHistoryEntity item) {
            Context context = binding.getRoot().getContext();

            if (!TextUtils.isEmpty(item.posterUrl)) {
                Glide.with(binding.poster)
                        .load(item.posterUrl)
                        .placeholder(R.drawable.bg_poster_placeholder)
                        .error(R.drawable.bg_poster_placeholder)
                        .centerCrop()
                        .into(binding.poster);
            } else {
                Glide.with(binding.poster).clear(binding.poster);
                binding.poster.setImageResource(R.drawable.bg_poster_placeholder);
            }

            binding.titleName.setText(item.title);

            List<String> progressParts = new ArrayList<>();
            if (item.isSerial && item.episode > 0) {
                if (item.season > 1) {
                    progressParts.add(
                            context.getString(
                                    R.string.history_season_episode_label,
                                    item.season,
                                    item.episode));
                } else {
                    progressParts.add(
                            context.getString(R.string.history_episode_label, item.episode));
                }
            } else {
                progressParts.add(context.getString(R.string.history_movie_label));
            }
            if (!TextUtils.isEmpty(item.translationTitle)) {
                progressParts.add(item.translationTitle);
            }
            binding.historyProgress.setText(TextUtils.join(" • ", progressParts));

            List<String> metaParts = new ArrayList<>();
            if (item.watched) {
                metaParts.add(context.getString(R.string.history_watched_badge));
            }
            String modeLabel = UiLabels.modeShortLabelFromName(context, item.actionMode);
            if (!TextUtils.isEmpty(modeLabel)) {
                metaParts.add(modeLabel);
            }
            if (item.watchedAt > 0) {
                CharSequence rel =
                        DateUtils.getRelativeTimeSpanString(
                                item.watchedAt,
                                System.currentTimeMillis(),
                                DateUtils.MINUTE_IN_MILLIS,
                                DateUtils.FORMAT_ABBREV_RELATIVE);
                metaParts.add(rel.toString());
            }
            if (metaParts.isEmpty()) {
                binding.historyMeta.setVisibility(View.GONE);
            } else {
                binding.historyMeta.setVisibility(View.VISIBLE);
                binding.historyMeta.setText(TextUtils.join(" • ", metaParts));
            }

            if (listener != null) {
                binding.getRoot().setOnClickListener(v -> listener.onHistoryClicked(item));
                binding.getRoot()
                        .setOnLongClickListener(
                                v -> {
                                    listener.onHistoryLongClicked(item);
                                    return true;
                                });
                binding.deleteBtn.setOnClickListener(v -> listener.onHistoryDeleteClicked(item));
            }
        }
    }
}
