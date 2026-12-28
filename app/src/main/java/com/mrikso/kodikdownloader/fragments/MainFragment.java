package com.mrikso.kodikdownloader.fragments;

import android.content.SharedPreferences;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuInflater;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.AdapterView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.preference.PreferenceManager;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.mrikso.kodikdownloader.BuildConfig;
import com.mrikso.kodikdownloader.R;
import com.mrikso.kodikdownloader.adapter.SearchItemClickListener;
import com.mrikso.kodikdownloader.adapter.SearchResultAdapter;
import com.mrikso.kodikdownloader.databinding.DialogBatchProgressBinding;
import com.mrikso.kodikdownloader.databinding.FragmentMainBinding;
import com.mrikso.kodikdownloader.dialogs.DelayedProgressDialog;
import com.mrikso.kodikdownloader.dialogs.EpisodesBottomSheetFragment;
import com.mrikso.kodikdownloader.dialogs.TranslationsBottomSheetFragment;
import com.mrikso.kodikdownloader.downloader.DownloadFile;
import com.mrikso.kodikdownloader.downloader.DownloaderMode;
import com.mrikso.kodikdownloader.model.BatchProgress;
import com.mrikso.kodikdownloader.model.EpisodeItem;
import com.mrikso.kodikdownloader.model.GroupedSearchItem;
import com.mrikso.kodikdownloader.model.SearchItem;
import com.mrikso.kodikdownloader.model.SearchResultModel;
import com.mrikso.kodikdownloader.service.KodikVideosService;
import com.mrikso.kodikdownloader.utils.FileNameUtils;
import com.mrikso.kodikdownloader.utils.IDMUtil;
import com.mrikso.kodikdownloader.utils.KeyboardUtils;
import com.mrikso.kodikdownloader.utils.UrlUtils;
import com.mrikso.kodikdownloader.viewmodel.MainFragmentViewModel;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class MainFragment extends Fragment implements SearchItemClickListener {

    private FragmentMainBinding binding;
    private MainFragmentViewModel viewModel;
    private SearchResultAdapter resultAdapter;
    private DownloaderMode downloaderMode;
    private SharedPreferences sharedPrefs;
    private DelayedProgressDialog progressDialog;

    private AlertDialog batchProgressDialog;
    private DialogBatchProgressBinding batchProgressBinding;

    public static final String TAG = "MainFragment";

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setHasOptionsMenu(true);
    }

    @Nullable
    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {
        binding = FragmentMainBinding.inflate(inflater, container, false);
        viewModel = new ViewModelProvider(requireActivity()).get(MainFragmentViewModel.class);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle bundle) {
        super.onViewCreated(view, bundle);
        AppCompatActivity activity = (AppCompatActivity) requireActivity();
        activity.setSupportActionBar(binding.toolbar);
        initPreferences();
        initRecyclerView();
        initFragmentResultListeners();
        initObserveValues();
        searchTypeSpinnerListener();

        if (!viewModel.getCurrentGroups().isEmpty()) {
            resultAdapter.setResults(viewModel.getCurrentGroups());
        }

        final FloatingActionButton buttonSend = binding.buttonSend;
        buttonSend.setEnabled(!TextUtils.isEmpty(binding.editTextUrl.getText()));

        binding.editTextUrl.addTextChangedListener(
                new TextWatcher() {
                    @Override
                    public void beforeTextChanged(
                            CharSequence s, int start, int count, int after) {}

                    @Override
                    public void onTextChanged(CharSequence s, int start, int before, int count) {}

                    @Override
                    public void afterTextChanged(Editable s) {
                        buttonSend.setEnabled(!TextUtils.isEmpty(s));
                    }
                });

        binding.editTextUrl.setOnEditorActionListener(
                (v, actionId, event) -> {
                    if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                        performSearch();
                        return true;
                    }
                    return false;
                });

        buttonSend.setOnClickListener(v -> performSearch());
        progressDialog = new DelayedProgressDialog();
    }

    private void initRecyclerView() {
        resultAdapter = new SearchResultAdapter();
        resultAdapter.setSearchItemClickListener(this);
        binding.recyclerView.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.recyclerView.setAdapter(resultAdapter);
    }

    private void initFragmentResultListeners() {
        getParentFragmentManager()
                .setFragmentResultListener(
                        TranslationsBottomSheetFragment.REQUEST_KEY,
                        getViewLifecycleOwner(),
                        (requestKey, bundle) -> {
                            String groupKey =
                                    bundle.getString(
                                            TranslationsBottomSheetFragment.RESULT_GROUP_KEY);
                            String variantId =
                                    bundle.getString(
                                            TranslationsBottomSheetFragment.RESULT_VARIANT_ID);
                            String variantLink =
                                    bundle.getString(
                                            TranslationsBottomSheetFragment.RESULT_VARIANT_LINK);

                            GroupedSearchItem group = viewModel.getGroupedItem(groupKey);
                            if (group == null) return;
                            SearchResultModel.Results matched =
                                    findVariant(group, variantId, variantLink);
                            if (matched != null) {
                                handleTranslationSelected(matched);
                            }
                        });

        getParentFragmentManager()
                .setFragmentResultListener(
                        EpisodesBottomSheetFragment.REQUEST_KEY,
                        getViewLifecycleOwner(),
                        (requestKey, bundle) -> {
                            boolean isMulti =
                                    bundle.getBoolean(
                                            EpisodesBottomSheetFragment.RESULT_IS_MULTI, false);
                            if (isMulti) {
                                ArrayList<EpisodeItem> selected =
                                        bundle.getParcelableArrayList(
                                                EpisodesBottomSheetFragment.RESULT_EPISODES);
                                if (selected != null && !selected.isEmpty()) {
                                    onDownloadMultiSelected(selected);
                                }
                            } else {
                                EpisodeItem episode =
                                        bundle.getParcelable(
                                                EpisodesBottomSheetFragment.RESULT_EPISODE);
                                if (episode != null) {
                                    onEpisodeItemSelected(episode);
                                }
                            }
                        });
    }

    private SearchResultModel.Results findVariant(
            GroupedSearchItem group, String id, String link) {
        for (SearchResultModel.Results r : group.getVariants()) {
            if (!TextUtils.isEmpty(id) && id.equals(r.getId())) {
                return r;
            }
        }
        for (SearchResultModel.Results r : group.getVariants()) {
            if (!TextUtils.isEmpty(link) && link.equals(r.getLink())) {
                return r;
            }
        }
        return null;
    }

    private void performSearch() {
        if (binding.editTextUrl.getText() == null) return;
        String rawQuery = binding.editTextUrl.getText().toString().trim();
        if (TextUtils.isEmpty(rawQuery)) return;

        int mode = binding.spinnerMethods.getSelectedItemPosition();
        String query = rawQuery;

        UrlUtils.ParsedQuery parsed = UrlUtils.parse(rawQuery);
        if (parsed != null) {
            mode = parsed.mode;
            query = parsed.id;
            binding.spinnerMethods.setSelection(mode);
            binding.editTextUrl.setText(query);
            binding.editTextUrl.setSelection(query.length());
        }

        KeyboardUtils.hideKeyboard(this);
        showProgressDialog();
        viewModel.startSearch(query, mode);
    }

    private void searchTypeSpinnerListener() {
        binding.spinnerMethods.setOnItemSelectedListener(
                new AdapterView.OnItemSelectedListener() {
                    @Override
                    public void onItemSelected(
                            AdapterView<?> adapterView, View view, int i, long l) {
                        if (binding == null) return;
                        if (i == 0) {
                            binding.editTextUrl.setHint(R.string.put_name_hint);
                        } else {
                            binding.editTextUrl.setHint(
                                    getString(
                                            R.string.put_id_hint,
                                            binding.spinnerMethods.getSelectedItem().toString()));
                        }
                    }

                    @Override
                    public void onNothingSelected(AdapterView<?> adapterView) {}
                });
    }

    private void initObserveValues() {
        viewModel
                .getSearchResults()
                .observe(
                        getViewLifecycleOwner(),
                        results -> {
                            hideProgressDialog();
                            boolean showToast = viewModel.consumeSearchToast();
                            if (results != null
                                    && results.getResults() != null
                                    && !results.getResults().isEmpty()) {
                                List<GroupedSearchItem> grouped =
                                        viewModel.groupSearchResults(results);
                                resultAdapter.setResults(grouped);

                                String fallbackSource = results.getFallbackSource();
                                if (!TextUtils.isEmpty(fallbackSource)) {
                                    binding.fallbackBanner.setVisibility(View.VISIBLE);
                                    binding.fallbackBanner.setText(
                                            getString(
                                                    R.string.fallback_found_by_id,
                                                    fallbackSource));
                                } else {
                                    binding.fallbackBanner.setVisibility(View.GONE);
                                }

                                if (showToast) {
                                    int loadedCount = results.getResults().size();
                                    boolean hasMore = !TextUtils.isEmpty(results.getNextPage());
                                    String toastText =
                                            hasMore
                                                    ? getString(
                                                            R.string.found_grouped_partial_hint,
                                                            grouped.size(),
                                                            loadedCount)
                                                    : getString(
                                                            R.string.found_grouped_hint,
                                                            grouped.size(),
                                                            loadedCount);
                                    if (!TextUtils.isEmpty(fallbackSource)) {
                                        toastText =
                                                getString(
                                                                R.string.fallback_found_by_id,
                                                                fallbackSource)
                                                        + "\n"
                                                        + toastText;
                                    }
                                    Toast.makeText(requireContext(), toastText, Toast.LENGTH_LONG)
                                            .show();
                                }
                            } else {
                                binding.fallbackBanner.setVisibility(View.GONE);
                                viewModel.groupSearchResults(null);
                                resultAdapter.setResults(Collections.emptyList());
                                if (showToast) {
                                    Toast.makeText(
                                                    requireContext(),
                                                    R.string.not_found_hint,
                                                    Toast.LENGTH_LONG)
                                            .show();
                                }
                            }
                        });

        viewModel
                .getVideosMap()
                .observe(
                        getViewLifecycleOwner(),
                        result -> {
                            if (result == null) return;
                            hideProgressDialog();
                            viewModel.clearVideosMap();
                            if (!result.isEmpty()) {
                                showQualityChooserDialog(result);
                            } else {
                                Toast.makeText(
                                                requireContext(),
                                                R.string.batch_no_links,
                                                Toast.LENGTH_LONG)
                                        .show();
                            }
                        });

        viewModel
                .getBatchProgress()
                .observe(
                        getViewLifecycleOwner(),
                        progress -> {
                            if (progress == null) return;
                            if (progress.active) {
                                updateBatchProgressDialog(progress);
                            } else {
                                dismissBatchProgressDialog();
                                if (progress.cancelled) {
                                    Toast.makeText(
                                                    requireContext(),
                                                    R.string.batch_cancelled,
                                                    Toast.LENGTH_SHORT)
                                            .show();
                                }
                                viewModel.clearBatchProgress();
                            }
                        });

        viewModel
                .getAllVideosMap()
                .observe(
                        getViewLifecycleOwner(),
                        result -> {
                            if (result == null) return;
                            dismissBatchProgressDialog();
                            viewModel.clearAllVideosMap();
                            if (!result.isEmpty()) {
                                showBatchQualityChooserDialog(result);
                            } else {
                                Toast.makeText(
                                                requireContext(),
                                                R.string.batch_no_links,
                                                Toast.LENGTH_LONG)
                                        .show();
                            }
                        });
    }

    @Override
    public void onTitleClicked(GroupedSearchItem item) {
        if (item.getVariants() != null && item.getVariants().size() == 1) {
            handleTranslationSelected(item.getPrimaryResult());
        } else {
            TranslationsBottomSheetFragment dialog =
                    TranslationsBottomSheetFragment.newInstance(
                            item.getKey(), item.getPrimaryResult().getTitle());
            dialog.show(getParentFragmentManager(), TranslationsBottomSheetFragment.TAG);
        }
    }

    private void handleTranslationSelected(SearchResultModel.Results result) {
        SearchItem item = SearchItem.fromResult(result);
        viewModel.setCurrentSearchItem(item);

        if (item.getIsSerial()) {
            if (item.getEpisodes() == null || item.getEpisodes().isEmpty()) {
                Toast.makeText(requireContext(), R.string.not_found_hint, Toast.LENGTH_LONG).show();
                return;
            }
            EpisodesBottomSheetFragment dialog =
                    EpisodesBottomSheetFragment.newInstance(item.getEpisodes(), item.getTitle());
            dialog.show(getParentFragmentManager(), EpisodesBottomSheetFragment.TAG);
        } else {
            viewModel.setCurrentEpisodeItem(null);
            showProgressDialog();
            viewModel.loadVideos(item.getUrl());
        }
    }

    private void onEpisodeItemSelected(EpisodeItem item) {
        viewModel.setCurrentEpisodeItem(item);
        showProgressDialog();
        viewModel.loadVideos(item.getEpisodeUrl());
    }

    private void onDownloadMultiSelected(List<EpisodeItem> items) {
        if (downloaderMode != DownloaderMode.IDM
                && downloaderMode != DownloaderMode.COPY
                && downloaderMode != DownloaderMode.SHARE) {
            Toast.makeText(
                            requireContext(),
                            R.string.batch_download_unsupported_mode,
                            Toast.LENGTH_LONG)
                    .show();
            return;
        }
        viewModel.loadVideos(items);
    }

    private void showQualityChooserDialog(Map<String, String> videoMap) {
        String[] qualities = videoMap.keySet().toArray(new String[0]);

        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.quality_choser_title)
                .setNegativeButton(android.R.string.cancel, (d, which) -> d.dismiss())
                .setSingleChoiceItems(
                        qualities,
                        0,
                        (d, index) -> {
                            String selectedQuality = qualities[index];
                            String url = videoMap.get(selectedQuality);
                            if (!TextUtils.isEmpty(url)) {
                                downloadVideo(url);
                            }
                            d.dismiss();
                        })
                .show();
    }

    private void showBatchQualityChooserDialog(
            Map<EpisodeItem, Map<String, String>> episodesVideo) {
        Map<String, String> union = KodikVideosService.createDescendingQualityMap();
        for (Map<String, String> videoMap : episodesVideo.values()) {
            if (videoMap != null) {
                for (Map.Entry<String, String> entry : videoMap.entrySet()) {
                    if (!TextUtils.isEmpty(entry.getValue())) {
                        union.put(entry.getKey(), entry.getValue());
                    }
                }
            }
        }

        if (union.isEmpty()) {
            Toast.makeText(requireContext(), R.string.batch_no_links, Toast.LENGTH_LONG).show();
            return;
        }

        String[] qualities = union.keySet().toArray(new String[0]);
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.quality_choser_title)
                .setNegativeButton(android.R.string.cancel, (d, which) -> d.dismiss())
                .setSingleChoiceItems(
                        qualities,
                        0,
                        (d, index) -> {
                            dispatchBatchDownload(episodesVideo, qualities[index]);
                            d.dismiss();
                        })
                .show();
    }

    private void dispatchBatchDownload(
            Map<EpisodeItem, Map<String, String>> allVideos, String selectedQuality) {
        SearchItem item = viewModel.getCurrentSearchItem();
        String title = item != null ? item.getTitle() : "video";
        String translationTitle = item != null ? item.getTranslationTitle() : null;
        boolean isSerial = item != null && item.getIsSerial();

        Map<String, String> urlAndFileNames = new LinkedHashMap<>();
        List<String> allUrls = new ArrayList<>();
        int fallbackCount = 0;
        int skippedCount = 0;

        for (Map.Entry<EpisodeItem, Map<String, String>> entry : allVideos.entrySet()) {
            EpisodeItem ep = entry.getKey();
            Map<String, String> videoMap = entry.getValue();
            if (videoMap == null || videoMap.isEmpty()) {
                skippedCount++;
                continue;
            }

            String url = videoMap.get(selectedQuality);
            if (TextUtils.isEmpty(url)) {
                Map.Entry<String, String> best = videoMap.entrySet().iterator().next();
                url = best.getValue();
                if (!TextUtils.isEmpty(url)) {
                    fallbackCount++;
                }
            }
            if (TextUtils.isEmpty(url)) {
                skippedCount++;
                continue;
            }

            String fileName =
                    FileNameUtils.buildEpisodeFileName(
                            requireContext(), title, translationTitle, isSerial, ep);
            urlAndFileNames.put(url, fileName);
            allUrls.add(url);
        }

        if (allUrls.isEmpty()) {
            Toast.makeText(requireContext(), R.string.batch_no_links, Toast.LENGTH_LONG).show();
            return;
        }

        if (fallbackCount > 0 || skippedCount > 0) {
            Toast.makeText(
                            requireContext(),
                            getString(
                                    R.string.batch_result_fallback_skipped,
                                    fallbackCount,
                                    skippedCount),
                            Toast.LENGTH_LONG)
                    .show();
        }

        if (downloaderMode == DownloaderMode.IDM) {
            IDMUtil.downloadFiles(requireActivity(), urlAndFileNames, true, true);
        } else if (downloaderMode == DownloaderMode.COPY) {
            String joined = TextUtils.join("\n", allUrls);
            String msg =
                    getResources()
                            .getQuantityString(
                                    R.plurals.links_copied, allUrls.size(), allUrls.size());
            DownloadFile.copyToClipboard(requireContext(), joined, msg);
        } else if (downloaderMode == DownloaderMode.SHARE) {
            String joined = TextUtils.join("\n", allUrls);
            DownloadFile.shareText(requireContext(), title, joined);
        }
    }

    private void downloadVideo(String url) {
        SearchItem item = viewModel.getCurrentSearchItem();
        String title = item != null ? item.getTitle() : "video";
        String translationTitle = item != null ? item.getTranslationTitle() : null;
        boolean isSerial = item != null && item.getIsSerial();
        String fileName =
                FileNameUtils.buildEpisodeFileName(
                        requireContext(),
                        title,
                        translationTitle,
                        isSerial,
                        viewModel.getCurrentEpisodeItem());
        DownloadFile.download(requireContext(), downloaderMode, url, fileName, false);
    }

    private void updateBatchProgressDialog(BatchProgress progress) {
        if (batchProgressDialog == null) {
            batchProgressBinding = DialogBatchProgressBinding.inflate(getLayoutInflater());
            batchProgressDialog =
                    new MaterialAlertDialogBuilder(requireContext())
                            .setTitle(R.string.batch_progress_title)
                            .setView(batchProgressBinding.getRoot())
                            .setCancelable(false)
                            .setNegativeButton(
                                    android.R.string.cancel,
                                    (d, w) -> {
                                        viewModel.cancelBatchLoad();
                                        d.dismiss();
                                    })
                            .create();
            batchProgressDialog.show();
        } else if (!batchProgressDialog.isShowing()) {
            batchProgressDialog.show();
        }

        batchProgressBinding.progressBar.setMax(Math.max(1, progress.total));
        batchProgressBinding.progressBar.setProgress(progress.done);
        batchProgressBinding.progressText.setText(
                getString(R.string.batch_progress_text, progress.done, progress.total));
    }

    private void dismissBatchProgressDialog() {
        if (batchProgressDialog != null) {
            if (batchProgressDialog.isShowing()) {
                batchProgressDialog.dismiss();
            }
            batchProgressDialog = null;
            batchProgressBinding = null;
        }
    }

    @Override
    public void onCreateOptionsMenu(@NonNull Menu menu, @NonNull MenuInflater inflater) {
        super.onCreateOptionsMenu(menu, inflater);
        inflater.inflate(R.menu.menu_options, menu);
        switch (downloaderMode) {
            case PLAYER:
                menu.findItem(R.id.menu_downloder_player).setChecked(true);
                break;
            case IDM:
                menu.findItem(R.id.menu_downloder_idm).setChecked(true);
                break;
            case COPY:
                menu.findItem(R.id.menu_downloder_copy).setChecked(true);
                break;
            case SHARE:
                menu.findItem(R.id.menu_downloder_share).setChecked(true);
                break;
            case BROWSER:
            default:
                menu.findItem(R.id.menu_downloder_browser).setChecked(true);
                break;
        }
    }

    @Override
    public boolean onOptionsItemSelected(@NonNull MenuItem item) {
        int id = item.getItemId();
        if (id == R.id.menu_downloder_player) {
            item.setChecked(true);
            downloaderMode = DownloaderMode.PLAYER;
            savePreferences();
            return true;
        }
        if (id == R.id.menu_downloder_idm) {
            item.setChecked(true);
            downloaderMode = DownloaderMode.IDM;
            savePreferences();
            return true;
        }
        if (id == R.id.menu_downloder_browser) {
            item.setChecked(true);
            downloaderMode = DownloaderMode.BROWSER;
            savePreferences();
            return true;
        }
        if (id == R.id.menu_downloder_copy) {
            item.setChecked(true);
            downloaderMode = DownloaderMode.COPY;
            savePreferences();
            return true;
        }
        if (id == R.id.menu_downloder_share) {
            item.setChecked(true);
            downloaderMode = DownloaderMode.SHARE;
            savePreferences();
            return true;
        }
        if (id == R.id.about) {
            showAboutDialog();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    private void initPreferences() {
        sharedPrefs = PreferenceManager.getDefaultSharedPreferences(requireContext());
        int mode = sharedPrefs.getInt("downloader_mode", DownloaderMode.BROWSER.getMode());
        downloaderMode = DownloaderMode.fromInt(mode);
    }

    private void savePreferences() {
        sharedPrefs.edit().putInt("downloader_mode", downloaderMode.getMode()).apply();
    }

    private void showAboutDialog() {
        String versionCode = String.valueOf(BuildConfig.VERSION_CODE);
        String versionName = BuildConfig.VERSION_NAME;

        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.about)
                .setMessage(getString(R.string.about_text, versionName, versionCode))
                .setNeutralButton(android.R.string.ok, (dialog, which) -> dialog.dismiss())
                .setPositiveButton(
                        "GitHub",
                        (dialog, which) -> {
                            DownloadFile.openInBrowser(
                                    requireContext(),
                                    "https://github.com/OpexDevelop/KodikDownloader/");
                            dialog.dismiss();
                        })
                .show();
    }

    private void showProgressDialog() {
        if (progressDialog != null) {
            progressDialog.show(getParentFragmentManager(), DelayedProgressDialog.TAG);
        }
    }

    private void hideProgressDialog() {
        if (progressDialog != null) {
            progressDialog.cancel();
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        hideProgressDialog();
        dismissBatchProgressDialog();
        binding = null;
        resultAdapter = null;
        progressDialog = null;
    }
}
