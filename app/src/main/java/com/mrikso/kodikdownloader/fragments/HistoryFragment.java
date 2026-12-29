package com.mrikso.kodikdownloader.fragments;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.mrikso.kodikdownloader.MainActivity;
import com.mrikso.kodikdownloader.R;
import com.mrikso.kodikdownloader.adapter.HistoryAdapter;
import com.mrikso.kodikdownloader.databinding.FragmentHistoryBinding;
import com.mrikso.kodikdownloader.db.AppDatabase;
import com.mrikso.kodikdownloader.db.EpisodeProgressEntity;
import com.mrikso.kodikdownloader.db.KodikDao;
import com.mrikso.kodikdownloader.db.WatchHistoryEntity;

public class HistoryFragment extends Fragment implements HistoryAdapter.OnHistoryListener {

    private FragmentHistoryBinding binding;
    private HistoryAdapter adapter;
    private KodikDao kodikDao;

    @Nullable
    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {
        binding = FragmentHistoryBinding.inflate(inflater, container, false);
        kodikDao = AppDatabase.getInstance(requireContext()).kodikDao();
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        binding.toolbar.setOnMenuItemClickListener(
                item -> {
                    int id = item.getItemId();
                    if (id == R.id.action_clear_history) {
                        confirmClearHistory();
                        return true;
                    }
                    if (id == R.id.action_export_data) {
                        if (requireActivity() instanceof MainActivity) {
                            ((MainActivity) requireActivity()).startExportBackup();
                        }
                        return true;
                    }
                    if (id == R.id.action_import_data) {
                        if (requireActivity() instanceof MainActivity) {
                            ((MainActivity) requireActivity()).startImportBackup();
                        }
                        return true;
                    }
                    if (id == R.id.about) {
                        if (requireActivity() instanceof MainActivity) {
                            ((MainActivity) requireActivity()).showAboutDialog();
                        }
                        return true;
                    }
                    return false;
                });

        adapter = new HistoryAdapter();
        adapter.setListener(this);
        binding.recyclerView.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.recyclerView.setAdapter(adapter);

        kodikDao.observeAllHistory()
                .observe(
                        getViewLifecycleOwner(),
                        items -> {
                            boolean empty = items == null || items.isEmpty();
                            adapter.setItems(items);
                            if (binding != null) {
                                binding.emptyView.setVisibility(empty ? View.VISIBLE : View.GONE);
                                binding.recyclerView.setVisibility(
                                        empty ? View.GONE : View.VISIBLE);
                            }
                        });
    }

    private void confirmClearHistory() {
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.history_clear_title)
                .setMessage(R.string.history_clear_message)
                .setNegativeButton(android.R.string.cancel, (d, w) -> d.dismiss())
                .setPositiveButton(
                        R.string.history_clear_action,
                        (d, w) -> {
                            AppDatabase.executor().execute(() -> kodikDao.clearHistory());
                            Toast.makeText(
                                            requireContext(),
                                            R.string.history_cleared,
                                            Toast.LENGTH_SHORT)
                                    .show();
                        })
                .show();
    }

    @Override
    public void onHistoryClicked(WatchHistoryEntity item) {
        TitleDetailsFragment details =
                TitleDetailsFragment.newInstanceFromSearch(
                        item.groupKey,
                        item.title,
                        item.titleOrig,
                        item.year,
                        item.type,
                        item.posterUrl,
                        item.shikimoriId,
                        item.kinopoiskId,
                        item.imdbId);
        if (requireActivity() instanceof MainActivity) {
            ((MainActivity) requireActivity()).openTitleDetails(details);
        }
    }

    @Override
    public void onHistoryLongClicked(WatchHistoryEntity item) {
        if (!item.isSerial || item.episode <= 0) {
            onHistoryDeleteClicked(item);
            return;
        }
        boolean isWatched = item.watched;
        String[] options =
                new String[] {
                    getString(
                            isWatched
                                    ? R.string.episode_action_unmark_watched
                                    : R.string.episode_action_mark_watched),
                    getString(R.string.delete_item)
                };

        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(item.title)
                .setItems(
                        options,
                        (d, which) -> {
                            if (which == 0) {
                                final boolean newWatched = !isWatched;
                                AppDatabase.executor()
                                        .execute(
                                                () -> {
                                                    long now = System.currentTimeMillis();
                                                    EpisodeProgressEntity cur =
                                                            kodikDao.getEpisodeProgressSync(
                                                                    item.groupKey,
                                                                    item.season,
                                                                    item.episode);
                                                    if (cur == null) {
                                                        cur =
                                                                new EpisodeProgressEntity(
                                                                        item.groupKey,
                                                                        item.season,
                                                                        item.episode,
                                                                        true,
                                                                        newWatched,
                                                                        item.actionMode,
                                                                        now);
                                                    } else {
                                                        cur.watched = newWatched;
                                                        cur.updatedAt = now;
                                                    }
                                                    kodikDao.upsertEpisodeProgress(cur);
                                                    kodikDao.updateHistoryWatchedFlag(
                                                            item.groupKey,
                                                            item.season,
                                                            item.episode,
                                                            newWatched);
                                                });
                            } else if (which == 1) {
                                onHistoryDeleteClicked(item);
                            }
                        })
                .show();
    }

    @Override
    public void onHistoryDeleteClicked(WatchHistoryEntity item) {
        final String key = item.groupKey;
        AppDatabase.executor().execute(() -> kodikDao.deleteHistoryItem(key));
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
        adapter = null;
    }
}
