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
import com.mrikso.kodikdownloader.adapter.BookmarksAdapter;
import com.mrikso.kodikdownloader.databinding.FragmentBookmarkListBinding;
import com.mrikso.kodikdownloader.db.AppDatabase;
import com.mrikso.kodikdownloader.db.BookmarkEntity;
import com.mrikso.kodikdownloader.db.KodikDao;
import com.mrikso.kodikdownloader.model.BookmarkStatus;
import com.mrikso.kodikdownloader.utils.UiLabels;

public class BookmarkListFragment extends Fragment implements BookmarksAdapter.OnBookmarkListener {

    private static final String ARG_STATUS = "arg_status";

    private FragmentBookmarkListBinding binding;
    private BookmarksAdapter adapter;
    private KodikDao kodikDao;
    private String status = BookmarkStatus.WATCHING;

    public static BookmarkListFragment newInstance(String status) {
        Bundle args = new Bundle();
        args.putString(ARG_STATUS, status);
        BookmarkListFragment fragment = new BookmarkListFragment();
        fragment.setArguments(args);
        return fragment;
    }

    @Nullable
    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {
        binding = FragmentBookmarkListBinding.inflate(inflater, container, false);
        kodikDao = AppDatabase.getInstance(requireContext()).kodikDao();
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        Bundle args = getArguments();
        if (args != null) {
            status = args.getString(ARG_STATUS, BookmarkStatus.WATCHING);
        }

        adapter = new BookmarksAdapter();
        adapter.setListener(this);
        binding.recyclerView.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.recyclerView.setAdapter(adapter);

        kodikDao.observeBookmarksByStatus(status)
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

    @Override
    public void onBookmarkClicked(BookmarkEntity item) {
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
    public void onBookmarkMenuClicked(BookmarkEntity item) {
        String[] labels = new String[BookmarkStatus.ALL.length];
        int checked = -1;
        for (int i = 0; i < BookmarkStatus.ALL.length; i++) {
            labels[i] = UiLabels.statusLabel(requireContext(), BookmarkStatus.ALL[i]);
            if (BookmarkStatus.ALL[i].equals(item.status)) {
                checked = i;
            }
        }

        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(item.title)
                .setSingleChoiceItems(
                        labels,
                        checked,
                        (d, which) -> {
                            String newStatus = BookmarkStatus.ALL[which];
                            final String key = item.groupKey;
                            AppDatabase.executor()
                                    .execute(
                                            () ->
                                                    kodikDao.updateBookmarkStatus(
                                                            key,
                                                            newStatus,
                                                            System.currentTimeMillis()));
                            d.dismiss();
                        })
                .setNeutralButton(
                        R.string.remove_from_bookmarks,
                        (d, w) -> {
                            final String key = item.groupKey;
                            AppDatabase.executor().execute(() -> kodikDao.deleteBookmark(key));
                            Toast.makeText(
                                            requireContext(),
                                            R.string.bookmark_removed,
                                            Toast.LENGTH_SHORT)
                                    .show();
                        })
                .setNegativeButton(android.R.string.cancel, (d, w) -> d.dismiss())
                .show();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
        adapter = null;
    }
}
