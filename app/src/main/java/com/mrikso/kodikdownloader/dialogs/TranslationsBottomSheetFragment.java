package com.mrikso.kodikdownloader.dialogs;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.google.android.material.bottomsheet.BottomSheetDialogFragment;
import com.mrikso.kodikdownloader.adapter.TranslationsAdapter;
import com.mrikso.kodikdownloader.databinding.FragmentTranslationsBinding;
import com.mrikso.kodikdownloader.model.GroupedSearchItem;
import com.mrikso.kodikdownloader.model.SearchResultModel;
import com.mrikso.kodikdownloader.utils.FavoriteTranslationsPrefs;
import com.mrikso.kodikdownloader.viewmodel.MainFragmentViewModel;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class TranslationsBottomSheetFragment extends BottomSheetDialogFragment
        implements TranslationsAdapter.OnTranslationItemListener {

    private static final String KEY_GROUP_KEY = "KEY_GROUP_KEY";
    private static final String KEY_TITLE = "KEY_TITLE";

    public static final String TAG = "TranslationsBottomSheetFragment";
    public static final String REQUEST_KEY = "translations_request";
    public static final String RESULT_GROUP_KEY = "result_group_key";
    public static final String RESULT_VARIANT_ID = "result_variant_id";
    public static final String RESULT_VARIANT_LINK = "result_variant_link";

    private FragmentTranslationsBinding binding;
    private TranslationsAdapter adapter;
    private FavoriteTranslationsPrefs favoritePrefs;
    private GroupedSearchItem group;
    private String groupKey;
    private String title;

    public static TranslationsBottomSheetFragment newInstance(String groupKey, String title) {
        Bundle args = new Bundle();
        args.putString(KEY_GROUP_KEY, groupKey);
        args.putString(KEY_TITLE, title);
        TranslationsBottomSheetFragment fragment = new TranslationsBottomSheetFragment();
        fragment.setArguments(args);
        return fragment;
    }

    @Nullable
    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {
        binding = FragmentTranslationsBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        Bundle args = getArguments();
        if (args == null) {
            dismiss();
            return;
        }

        groupKey = args.getString(KEY_GROUP_KEY);
        title = args.getString(KEY_TITLE, "");

        MainFragmentViewModel viewModel =
                new ViewModelProvider(requireActivity()).get(MainFragmentViewModel.class);
        group = viewModel.getGroupedItem(groupKey);
        if (group == null) {
            dismiss();
            return;
        }

        favoritePrefs = new FavoriteTranslationsPrefs(requireContext());
        binding.subtitle.setText(title);

        adapter = new TranslationsAdapter();
        adapter.setFavoritePrefs(favoritePrefs);
        adapter.setListener(this);
        binding.recyclerView.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.recyclerView.setAdapter(adapter);

        binding.chipVoiceOnly.setOnCheckedChangeListener((b, checked) -> applyFilters());
        binding.chipNoCamrip.setOnCheckedChangeListener((b, checked) -> applyFilters());
        binding.chipFavoritesOnly.setOnCheckedChangeListener((b, checked) -> applyFilters());

        applyFilters();
    }

    private void applyFilters() {
        if (binding == null || group == null) return;

        boolean voiceOnly = binding.chipVoiceOnly.isChecked();
        boolean noCamrip = binding.chipNoCamrip.isChecked();
        boolean favOnly = binding.chipFavoritesOnly.isChecked();

        List<SearchResultModel.Results> filtered = new ArrayList<>();
        for (SearchResultModel.Results item : group.getVariants()) {
            SearchResultModel.Results.Translation tr = item.getTranslation();
            if (voiceOnly && tr != null && "subtitles".equalsIgnoreCase(tr.getType())) {
                continue;
            }
            if (noCamrip && item.isCamrip()) {
                continue;
            }
            if (favOnly && !favoritePrefs.isFavorite(tr)) {
                continue;
            }
            filtered.add(item);
        }

        Collections.sort(
                filtered,
                (a, b) -> {
                    boolean favA = favoritePrefs.isFavorite(a.getTranslation());
                    boolean favB = favoritePrefs.isFavorite(b.getTranslation());
                    if (favA != favB) return favA ? -1 : 1;

                    int seasonCmp = Integer.compare(b.getLastSeason(), a.getLastSeason());
                    if (seasonCmp != 0) return seasonCmp;
                    int epCmp = Integer.compare(b.getEpisodesCount(), a.getEpisodesCount());
                    if (epCmp != 0) return epCmp;
                    String ta =
                            a.getTranslation() != null && a.getTranslation().getTitle() != null
                                    ? a.getTranslation().getTitle()
                                    : "";
                    String tb =
                            b.getTranslation() != null && b.getTranslation().getTitle() != null
                                    ? b.getTranslation().getTitle()
                                    : "";
                    return ta.compareToIgnoreCase(tb);
                });

        adapter.setItems(filtered, title);
        binding.emptyView.setVisibility(filtered.isEmpty() ? View.VISIBLE : View.GONE);
        binding.recyclerView.setVisibility(filtered.isEmpty() ? View.GONE : View.VISIBLE);
    }

    @Override
    public void onTranslationSelected(SearchResultModel.Results result) {
        Bundle out = new Bundle();
        out.putString(RESULT_GROUP_KEY, groupKey);
        out.putString(RESULT_VARIANT_ID, result.getId());
        out.putString(RESULT_VARIANT_LINK, result.getLink());
        getParentFragmentManager().setFragmentResult(REQUEST_KEY, out);
        dismiss();
    }

    @Override
    public void onFavoriteToggled(SearchResultModel.Results result) {
        favoritePrefs.toggle(result.getTranslation());
        applyFilters();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
        adapter = null;
    }
}
