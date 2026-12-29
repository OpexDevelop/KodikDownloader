package com.mrikso.kodikdownloader.adapter;

import android.content.Context;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.mrikso.kodikdownloader.R;
import com.mrikso.kodikdownloader.databinding.ListEpisodeItemBinding;
import com.mrikso.kodikdownloader.db.EpisodeProgressEntity;
import com.mrikso.kodikdownloader.model.EpisodeItem;
import com.mrikso.kodikdownloader.utils.UiLabels;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class EpisodesAdapter extends RecyclerView.Adapter<EpisodesAdapter.ViewHolder> {

    public interface OnEpisodeListener {
        void onEpisodeItemSelected(EpisodeItem item);
        void onEpisodeLongClicked(EpisodeItem item);
        void onEpisodeEyeClicked(EpisodeItem item);
        void onSelectionChanged(int totalSelected, boolean allVisibleSelected);
    }

    private List<EpisodeItem> items = new ArrayList<>();
    private final Set<String> selectedIds = new LinkedHashSet<>();
    private final Map<String, EpisodeProgressEntity> progressMap = new HashMap<>();
    private boolean showWatchedEye = true;
    private OnEpisodeListener listener;

    public void setListener(OnEpisodeListener listener) {
        this.listener = listener;
    }

    public void setShowWatchedEye(boolean showWatchedEye) {
        this.showWatchedEye = showWatchedEye;
    }

    public void submitItems(List<EpisodeItem> newItems) {
        this.items = newItems != null ? new ArrayList<>(newItems) : new ArrayList<>();
        notifyDataSetChanged();
        notifySelectionChanged();
    }

    public void setProgressMap(Map<String, EpisodeProgressEntity> map) {
        progressMap.clear();
        if (map != null) {
            progressMap.putAll(map);
        }
        notifyDataSetChanged();
    }

    public void setSelectedIds(Collection<String> ids) {
        selectedIds.clear();
        if (ids != null) {
            selectedIds.addAll(ids);
        }
        notifyDataSetChanged();
        notifySelectionChanged();
    }

    public ArrayList<String> getSelectedIds() {
        return new ArrayList<>(selectedIds);
    }

    public void toggleSelectionById(EpisodeItem episode) {
        toggleEpisode(episode);
        notifyDataSetChanged();
    }

    public ArrayList<EpisodeItem> getSelectedFrom(List<EpisodeItem> allEpisodes) {
        ArrayList<EpisodeItem> result = new ArrayList<>();
        if (allEpisodes == null) return result;
        for (EpisodeItem ep : allEpisodes) {
            if (selectedIds.contains(ep.getEpisodeId())) {
                result.add(ep);
            }
        }
        return result;
    }

    public boolean areAllVisibleSelected() {
        if (items.isEmpty()) return false;
        for (EpisodeItem ep : items) {
            if (!selectedIds.contains(ep.getEpisodeId())) {
                return false;
            }
        }
        return true;
    }

    public void selectAllVisible() {
        for (EpisodeItem ep : items) {
            selectedIds.add(ep.getEpisodeId());
        }
        notifyDataSetChanged();
        notifySelectionChanged();
    }

    public void deselectAllVisible() {
        for (EpisodeItem ep : items) {
            selectedIds.remove(ep.getEpisodeId());
        }
        notifyDataSetChanged();
        notifySelectionChanged();
    }

    public int selectRangeVisible(int fromEpisode, int toEpisode) {
        int min = Math.min(fromEpisode, toEpisode);
        int max = Math.max(fromEpisode, toEpisode);
        int matched = 0;
        for (EpisodeItem ep : items) {
            if (ep.getEpisode() >= min && ep.getEpisode() <= max) {
                selectedIds.add(ep.getEpisodeId());
                matched++;
            }
        }
        notifyDataSetChanged();
        notifySelectionChanged();
        return matched;
    }

    private void toggleEpisode(EpisodeItem episode) {
        String id = episode.getEpisodeId();
        if (selectedIds.contains(id)) {
            selectedIds.remove(id);
        } else {
            selectedIds.add(id);
        }
        notifySelectionChanged();
    }

    private void notifySelectionChanged() {
        if (listener != null) {
            listener.onSelectionChanged(selectedIds.size(), areAllVisibleSelected());
        }
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        LayoutInflater inflater = LayoutInflater.from(parent.getContext());
        ListEpisodeItemBinding binding = ListEpisodeItemBinding.inflate(inflater, parent, false);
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
        private final ListEpisodeItemBinding binding;

        public ViewHolder(@NonNull ListEpisodeItemBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        public void bind(EpisodeItem episode) {
            Context context = binding.getRoot().getContext();
            String title = context.getString(R.string.episode_hint, episode.getEpisode());
            if (!TextUtils.isEmpty(episode.getTitle())) {
                title = String.format("%s %s", episode.getTitle(), title);
            }
            binding.name.setText(title);

            EpisodeProgressEntity progress = progressMap.get(episode.getEpisodeId());
            boolean isWatched = progress != null && progress.watched;
            if (isWatched) {
                binding.statusText.setVisibility(View.VISIBLE);
                binding.statusText.setText(R.string.episode_status_watched);
            } else if (progress != null && progress.launched) {
                binding.statusText.setVisibility(View.VISIBLE);
                String modeLabel = UiLabels.modeShortLabelFromName(context, progress.actionMode);
                if (!TextUtils.isEmpty(modeLabel)) {
                    binding.statusText.setText(
                            context.getString(R.string.episode_status_launched_mode, modeLabel));
                } else {
                    binding.statusText.setText(R.string.episode_status_launched);
                }
            } else {
                binding.statusText.setVisibility(View.GONE);
            }

            if (showWatchedEye) {
                binding.watchedEyeBtn.setVisibility(View.VISIBLE);
                binding.watchedEyeBtn.setImageResource(
                        isWatched ? R.drawable.ic_eye_watched : R.drawable.ic_eye);
                binding.watchedEyeBtn.setAlpha(isWatched ? 1.0f : 0.45f);
                binding.watchedEyeBtn.setOnClickListener(
                        v -> {
                            if (listener != null) {
                                listener.onEpisodeEyeClicked(episode);
                            }
                        });
            } else {
                binding.watchedEyeBtn.setVisibility(View.GONE);
                binding.watchedEyeBtn.setOnClickListener(null);
            }

            binding.checkbox.setChecked(selectedIds.contains(episode.getEpisodeId()));

            binding.checkbox.setOnClickListener(
                    v -> {
                        toggleEpisode(episode);
                        binding.checkbox.setChecked(selectedIds.contains(episode.getEpisodeId()));
                    });

            binding.getRoot()
                    .setOnClickListener(
                            v -> {
                                if (!selectedIds.isEmpty()) {
                                    toggleEpisode(episode);
                                    binding.checkbox.setChecked(
                                            selectedIds.contains(episode.getEpisodeId()));
                                } else if (listener != null) {
                                    listener.onEpisodeItemSelected(episode);
                                }
                            });

            binding.getRoot()
                    .setOnLongClickListener(
                            v -> {
                                if (listener != null) {
                                    listener.onEpisodeLongClicked(episode);
                                    return true;
                                }
                                return false;
                            });
        }
    }
}
