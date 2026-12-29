package com.mrikso.kodikdownloader.dialogs;

import android.os.Bundle;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.bottomsheet.BottomSheetDialogFragment;
import com.google.android.material.chip.Chip;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.mrikso.kodikdownloader.R;
import com.mrikso.kodikdownloader.adapter.EpisodesAdapter;
import com.mrikso.kodikdownloader.databinding.DialogEpisodeRangeBinding;
import com.mrikso.kodikdownloader.databinding.FragmentEpisodesBinding;
import com.mrikso.kodikdownloader.db.AppDatabase;
import com.mrikso.kodikdownloader.db.EpisodeProgressEntity;
import com.mrikso.kodikdownloader.db.KodikDao;
import com.mrikso.kodikdownloader.db.WatchHistoryEntity;
import com.mrikso.kodikdownloader.model.EpisodeItem;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class EpisodesBottomSheetFragment extends BottomSheetDialogFragment
        implements EpisodesAdapter.OnEpisodeListener {

    private static final String KEY_ITEMS = "KEY_ITEMS";
    private static final String KEY_TITLE = "KEY_TITLE";
    private static final String KEY_GROUP_KEY = "KEY_GROUP_KEY";
    private static final String STATE_SELECTED_IDS = "STATE_SELECTED_IDS";
    private static final String STATE_SEASON_FILTER = "STATE_SEASON_FILTER";
    private static final int SEASON_ALL = -1;

    public static final String TAG = "EpisodesBottomSheetFragment";
    public static final String REQUEST_KEY = "episodes_request";
    public static final String RESULT_IS_MULTI = "result_is_multi";
    public static final String RESULT_EPISODE = "result_episode";
    public static final String RESULT_EPISODES = "result_episodes";

    private FragmentEpisodesBinding binding;
    private EpisodesAdapter adapter;
    private KodikDao kodikDao;
    private String groupKey;
    private List<EpisodeItem> allEpisodes = new ArrayList<>();
    private final Map<String, EpisodeProgressEntity> progressMap = new HashMap<>();
    private final Map<Integer, Integer> chipIdToSeason = new LinkedHashMap<>();
    private int currentSeasonFilter = SEASON_ALL;
    private boolean isUpdatingSelectAll = false;

    public static EpisodesBottomSheetFragment newInstance(
            List<EpisodeItem> items, String title, String groupKey) {
        Bundle args = new Bundle();
        args.putParcelableArrayList(KEY_ITEMS, new ArrayList<>(items));
        args.putString(KEY_TITLE, title);
        args.putString(KEY_GROUP_KEY, groupKey);
        EpisodesBottomSheetFragment fragment = new EpisodesBottomSheetFragment();
        fragment.setArguments(args);
        return fragment;
    }

    @Nullable
    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {
        binding = FragmentEpisodesBinding.inflate(inflater, container, false);
        kodikDao = AppDatabase.getInstance(requireContext()).kodikDao();
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        Bundle args = getArguments();
        if (args != null) {
            ArrayList<EpisodeItem> passed = args.getParcelableArrayList(KEY_ITEMS);
            if (passed != null) {
                allEpisodes = passed;
            }
            groupKey = args.getString(KEY_GROUP_KEY, "");
            String title = args.getString(KEY_TITLE);
            if (!TextUtils.isEmpty(title)) {
                binding.subtitle.setText(title);
                binding.subtitle.setVisibility(View.VISIBLE);
            } else {
                binding.subtitle.setVisibility(View.GONE);
            }
        }

        adapter = new EpisodesAdapter();
        adapter.setShowWatchedEye(!TextUtils.isEmpty(groupKey));
        adapter.setListener(this);
        binding.recyclerView.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.recyclerView.setAdapter(adapter);

        if (savedInstanceState != null) {
            currentSeasonFilter = savedInstanceState.getInt(STATE_SEASON_FILTER, SEASON_ALL);
            ArrayList<String> savedIds =
                    savedInstanceState.getStringArrayList(STATE_SELECTED_IDS);
            if (savedIds != null) {
                adapter.setSelectedIds(savedIds);
            }
        }

        setupSeasonChips();
        applySeasonFilter();

        if (!TextUtils.isEmpty(groupKey)) {
            kodikDao.observeEpisodeProgress(groupKey)
                    .observe(
                            getViewLifecycleOwner(),
                            list -> {
                                progressMap.clear();
                                if (list != null) {
                                    for (EpisodeProgressEntity e : list) {
                                        progressMap.put(e.season + "_" + e.episode, e);
                                    }
                                }
                                if (adapter != null) {
                                    adapter.setProgressMap(progressMap);
                                }
                            });
        }

        binding.checkboxSelectAll.setOnClickListener(
                v -> {
                    if (isUpdatingSelectAll) return;
                    if (binding.checkboxSelectAll.isChecked()) {
                        adapter.selectAllVisible();
                    } else {
                        adapter.deselectAllVisible();
                    }
                });

        binding.buttonRange.setOnClickListener(v -> showRangeDialog());

        binding.downloadSelected.setOnClickListener(
                v -> {
                    ArrayList<EpisodeItem> selected = adapter.getSelectedFrom(allEpisodes);
                    if (selected.isEmpty()) return;
                    Bundle out = new Bundle();
                    out.putBoolean(RESULT_IS_MULTI, true);
                    out.putParcelableArrayList(RESULT_EPISODES, selected);
                    getParentFragmentManager().setFragmentResult(REQUEST_KEY, out);
                    dismiss();
                });
    }

    private void setupSeasonChips() {
        Map<Integer, String> distinctSeasons = new LinkedHashMap<>();
        for (EpisodeItem ep : allEpisodes) {
            if (!distinctSeasons.containsKey(ep.getSeason())) {
                String label =
                        !TextUtils.isEmpty(ep.getTitle())
                                ? ep.getTitle()
                                : getString(R.string.season_hint, ep.getSeason());
                distinctSeasons.put(ep.getSeason(), label);
            }
        }

        if (distinctSeasons.size() <= 1) {
            binding.seasonScrollView.setVisibility(View.GONE);
            currentSeasonFilter = SEASON_ALL;
            return;
        }

        binding.seasonScrollView.setVisibility(View.VISIBLE);
        binding.seasonChipGroup.removeAllViews();
        chipIdToSeason.clear();

        Chip allChip = createSeasonChip(getString(R.string.all_seasons), SEASON_ALL);
        binding.seasonChipGroup.addView(allChip);
        int chipToCheck = allChip.getId();

        for (Map.Entry<Integer, String> entry : distinctSeasons.entrySet()) {
            Chip chip = createSeasonChip(entry.getValue(), entry.getKey());
            binding.seasonChipGroup.addView(chip);
            if (entry.getKey() == currentSeasonFilter) {
                chipToCheck = chip.getId();
            }
        }

        binding.seasonChipGroup.check(chipToCheck);
        binding.seasonChipGroup.setOnCheckedStateChangeListener(
                (group, checkedIds) -> {
                    if (checkedIds.isEmpty()) return;
                    Integer season = chipIdToSeason.get(checkedIds.get(0));
                    if (season != null) {
                        currentSeasonFilter = season;
                        applySeasonFilter();
                    }
                });
    }

    private Chip createSeasonChip(String label, int seasonValue) {
        Chip chip = new Chip(requireContext());
        chip.setId(View.generateViewId());
        chip.setText(label);
        chip.setCheckable(true);
        chip.setClickable(true);
        chipIdToSeason.put(chip.getId(), seasonValue);
        return chip;
    }

    private List<EpisodeItem> getVisibleEpisodes() {
        if (currentSeasonFilter == SEASON_ALL) {
            return allEpisodes;
        }
        List<EpisodeItem> filtered = new ArrayList<>();
        for (EpisodeItem ep : allEpisodes) {
            if (ep.getSeason() == currentSeasonFilter) {
                filtered.add(ep);
            }
        }
        return filtered;
    }

    private void applySeasonFilter() {
        adapter.submitItems(getVisibleEpisodes());
    }

    private void showRangeDialog() {
        List<EpisodeItem> visible = getVisibleEpisodes();
        if (visible.isEmpty()) return;

        int minEp = Integer.MAX_VALUE;
        int maxEp = Integer.MIN_VALUE;
        for (EpisodeItem ep : visible) {
            if (ep.getEpisode() < minEp) minEp = ep.getEpisode();
            if (ep.getEpisode() > maxEp) maxEp = ep.getEpisode();
        }

        DialogEpisodeRangeBinding dialogBinding =
                DialogEpisodeRangeBinding.inflate(getLayoutInflater());
        dialogBinding.inputFrom.setText(String.valueOf(minEp));
        dialogBinding.inputTo.setText(String.valueOf(maxEp));

        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.range_dialog_title)
                .setView(dialogBinding.getRoot())
                .setNegativeButton(android.R.string.cancel, (d, w) -> d.dismiss())
                .setPositiveButton(
                        android.R.string.ok,
                        (d, w) -> {
                            String fromText =
                                    dialogBinding.inputFrom.getText() != null
                                            ? dialogBinding.inputFrom.getText().toString().trim()
                                            : "";
                            String toText =
                                    dialogBinding.inputTo.getText() != null
                                            ? dialogBinding.inputTo.getText().toString().trim()
                                            : "";
                            try {
                                int from = Integer.parseInt(fromText);
                                int to = Integer.parseInt(toText);
                                int count = adapter.selectRangeVisible(from, to);
                                Toast.makeText(
                                                requireContext(),
                                                getString(R.string.range_selected_count, count),
                                                Toast.LENGTH_SHORT)
                                        .show();
                            } catch (NumberFormatException e) {
                                Toast.makeText(
                                                requireContext(),
                                                R.string.range_invalid,
                                                Toast.LENGTH_SHORT)
                                        .show();
                            }
                        })
                .show();
    }

    @Override
    public void onEpisodeItemSelected(EpisodeItem item) {
        Bundle out = new Bundle();
        out.putBoolean(RESULT_IS_MULTI, false);
        out.putParcelable(RESULT_EPISODE, item);
        getParentFragmentManager().setFragmentResult(REQUEST_KEY, out);
        dismiss();
    }

    @Override
    public void onEpisodeEyeClicked(EpisodeItem item) {
        if (TextUtils.isEmpty(groupKey)) return;
        EpisodeProgressEntity existing = progressMap.get(item.getEpisodeId());
        boolean isWatched = existing != null && existing.watched;
        if (isWatched) {
            unmarkWatchedFrom(item);
        } else {
            markWatchedUpTo(item);
        }
    }

    @Override
    public void onEpisodeLongClicked(EpisodeItem item) {
        if (TextUtils.isEmpty(groupKey)) {
            adapter.toggleSelectionById(item);
            return;
        }
        EpisodeProgressEntity existing = progressMap.get(item.getEpisodeId());
        boolean isWatched = existing != null && existing.watched;

        String epTitle = getString(R.string.episode_hint, item.getEpisode());
        String[] options =
                new String[] {
                    getString(
                            isWatched
                                    ? R.string.episode_action_unmark_watched
                                    : R.string.episode_action_mark_watched),
                    getString(
                            isWatched
                                    ? R.string.episode_action_unmark_from
                                    : R.string.episode_action_mark_up_to,
                            item.getEpisode()),
                    getString(R.string.episode_action_toggle_batch)
                };

        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(epTitle)
                .setItems(
                        options,
                        (d, which) -> {
                            if (which == 0) {
                                toggleWatched(item, !isWatched);
                            } else if (which == 1) {
                                if (isWatched) {
                                    unmarkWatchedFrom(item);
                                } else {
                                    markWatchedUpTo(item);
                                }
                            } else if (which == 2 && adapter != null) {
                                adapter.toggleSelectionById(item);
                            }
                        })
                .show();
    }

    private void toggleWatched(EpisodeItem item, boolean watched) {
        final String key = groupKey;
        final int season = item.getSeason();
        final int ep = item.getEpisode();
        AppDatabase.executor()
                .execute(
                        () -> {
                            EpisodeProgressEntity cur =
                                    kodikDao.getEpisodeProgressSync(key, season, ep);
                            long now = System.currentTimeMillis();
                            if (cur == null) {
                                cur =
                                        new EpisodeProgressEntity(
                                                key, season, ep, false, watched, null, now);
                            } else {
                                cur.watched = watched;
                                cur.updatedAt = now;
                            }
                            kodikDao.upsertEpisodeProgress(cur);
                            kodikDao.updateHistoryWatchedFlag(key, season, ep, watched);
                        });
    }

    private void markWatchedUpTo(EpisodeItem target) {
        final String key = groupKey;
        final List<EpisodeItem> targets = new ArrayList<>();
        for (EpisodeItem ep : allEpisodes) {
            if (ep.getSeason() < target.getSeason()
                    || (ep.getSeason() == target.getSeason()
                            && ep.getEpisode() <= target.getEpisode())) {
                targets.add(ep);
            }
        }
        AppDatabase.executor()
                .execute(
                        () -> {
                            long now = System.currentTimeMillis();
                            List<EpisodeProgressEntity> batch = new ArrayList<>(targets.size());
                            for (EpisodeItem ep : targets) {
                                EpisodeProgressEntity cur =
                                        kodikDao.getEpisodeProgressSync(
                                                key, ep.getSeason(), ep.getEpisode());
                                if (cur == null) {
                                    batch.add(
                                            new EpisodeProgressEntity(
                                                    key,
                                                    ep.getSeason(),
                                                    ep.getEpisode(),
                                                    false,
                                                    true,
                                                    null,
                                                    now));
                                } else {
                                    cur.watched = true;
                                    cur.updatedAt = now;
                                    batch.add(cur);
                                }
                            }
                            kodikDao.upsertEpisodeProgressList(batch);
                            WatchHistoryEntity h = kodikDao.getHistoryItemSync(key);
                            if (h != null
                                    && (target.getSeason() > h.season
                                            || (target.getSeason() == h.season
                                                    && target.getEpisode() >= h.episode))) {
                                h.season = target.getSeason();
                                h.episode = target.getEpisode();
                                h.watched = true;
                                kodikDao.upsertHistory(h);
                            } else {
                                kodikDao.updateHistoryWatchedFlag(
                                        key, target.getSeason(), target.getEpisode(), true);
                            }
                        });
    }

    private void unmarkWatchedFrom(EpisodeItem target) {
        final String key = groupKey;
        final List<EpisodeItem> targets = new ArrayList<>();
        for (EpisodeItem ep : allEpisodes) {
            if (ep.getSeason() > target.getSeason()
                    || (ep.getSeason() == target.getSeason()
                            && ep.getEpisode() >= target.getEpisode())) {
                targets.add(ep);
            }
        }
        AppDatabase.executor()
                .execute(
                        () -> {
                            long now = System.currentTimeMillis();
                            List<EpisodeProgressEntity> batch = new ArrayList<>();
                            for (EpisodeItem ep : targets) {
                                EpisodeProgressEntity cur =
                                        kodikDao.getEpisodeProgressSync(
                                                key, ep.getSeason(), ep.getEpisode());
                                if (cur != null && cur.watched) {
                                    cur.watched = false;
                                    cur.updatedAt = now;
                                    batch.add(cur);
                                }
                            }
                            if (!batch.isEmpty()) {
                                kodikDao.upsertEpisodeProgressList(batch);
                            }
                            WatchHistoryEntity h = kodikDao.getHistoryItemSync(key);
                            if (h != null
                                    && (h.season > target.getSeason()
                                            || (h.season == target.getSeason()
                                                    && h.episode >= target.getEpisode()))) {
                                h.season = target.getSeason();
                                h.episode = target.getEpisode();
                                h.watched = false;
                                kodikDao.upsertHistory(h);
                            }
                        });
    }

    @Override
    public void onSelectionChanged(int totalSelected, boolean allVisibleSelected) {
        if (binding == null) return;
        isUpdatingSelectAll = true;
        binding.checkboxSelectAll.setChecked(allVisibleSelected);
        isUpdatingSelectAll = false;

        if (totalSelected > 0) {
            binding.downloadSelected.setVisibility(View.VISIBLE);
            binding.downloadSelected.setText(
                    getString(R.string.download_selected_count, totalSelected));
            if (getDialog() instanceof BottomSheetDialog) {
                BottomSheetBehavior<?> behavior = ((BottomSheetDialog) getDialog()).getBehavior();
                if (behavior.getState() != BottomSheetBehavior.STATE_EXPANDED) {
                    behavior.setState(BottomSheetBehavior.STATE_EXPANDED);
                }
            }
        } else {
            binding.downloadSelected.setVisibility(View.GONE);
        }
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt(STATE_SEASON_FILTER, currentSeasonFilter);
        if (adapter != null) {
            outState.putStringArrayList(STATE_SELECTED_IDS, adapter.getSelectedIds());
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
        adapter = null;
    }
}
