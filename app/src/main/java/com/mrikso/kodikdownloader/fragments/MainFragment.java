package com.mrikso.kodikdownloader.fragments;

import android.content.Context;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.AdapterView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.mrikso.kodikdownloader.MainActivity;
import com.mrikso.kodikdownloader.R;
import com.mrikso.kodikdownloader.adapter.SearchHistoryAdapter;
import com.mrikso.kodikdownloader.adapter.SearchItemClickListener;
import com.mrikso.kodikdownloader.adapter.SearchResultAdapter;
import com.mrikso.kodikdownloader.databinding.FragmentMainBinding;
import com.mrikso.kodikdownloader.db.AppDatabase;
import com.mrikso.kodikdownloader.db.KodikDao;
import com.mrikso.kodikdownloader.db.SearchHistoryEntity;
import com.mrikso.kodikdownloader.dialogs.DelayedProgressDialog;
import com.mrikso.kodikdownloader.model.GroupedSearchItem;
import com.mrikso.kodikdownloader.model.SearchResultModel;
import com.mrikso.kodikdownloader.utils.KeyboardUtils;
import com.mrikso.kodikdownloader.utils.UrlUtils;
import com.mrikso.kodikdownloader.viewmodel.MainFragmentViewModel;

import java.util.Collections;
import java.util.List;

public class MainFragment extends Fragment
        implements SearchItemClickListener, SearchHistoryAdapter.OnSearchHistoryListener {

    private FragmentMainBinding binding;
    private MainFragmentViewModel viewModel;
    private SearchResultAdapter resultAdapter;
    private SearchHistoryAdapter historyAdapter;
    private DelayedProgressDialog progressDialog;
    private KodikDao kodikDao;

    private boolean showingHistory = true;
    private boolean hasHistory = false;

    public static final String TAG = "MainFragment";

    @Nullable
    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {
        binding = FragmentMainBinding.inflate(inflater, container, false);
        viewModel = new ViewModelProvider(requireActivity()).get(MainFragmentViewModel.class);
        kodikDao = AppDatabase.getInstance(requireContext()).kodikDao();
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle bundle) {
        super.onViewCreated(view, bundle);

        binding.toolbar.setOnMenuItemClickListener(
                item -> {
                    int id = item.getItemId();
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

        initRecyclerViews();
        initObserveValues();
        searchTypeSpinnerListener();

        boolean hasText = !TextUtils.isEmpty(binding.editTextUrl.getText());
        showingHistory = !hasText && viewModel.getCurrentGroups().isEmpty();
        binding.buttonClearSearch.setVisibility(hasText ? View.VISIBLE : View.GONE);

        if (!viewModel.getCurrentGroups().isEmpty()) {
            resultAdapter.setResults(viewModel.getCurrentGroups());
        }

        final FloatingActionButton buttonSend = binding.buttonSend;
        buttonSend.setEnabled(hasText);

        binding.editTextUrl.addTextChangedListener(
                new TextWatcher() {
                    @Override
                    public void beforeTextChanged(
                            CharSequence s, int start, int count, int after) {}

                    @Override
                    public void onTextChanged(CharSequence s, int start, int before, int count) {}

                    @Override
                    public void afterTextChanged(Editable s) {
                        boolean empty = TextUtils.isEmpty(s);
                        buttonSend.setEnabled(!empty);
                        if (binding != null) {
                            binding.buttonClearSearch.setVisibility(
                                    empty ? View.GONE : View.VISIBLE);
                            if (empty) {
                                showingHistory = true;
                                binding.fallbackBanner.setVisibility(View.GONE);
                                updateContentVisibility();
                            }
                        }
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

        binding.buttonClearSearch.setOnClickListener(
                v -> {
                    binding.editTextUrl.setText("");
                    binding.editTextUrl.requestFocus();
                    showingHistory = true;
                    binding.fallbackBanner.setVisibility(View.GONE);
                    updateContentVisibility();
                });

        binding.buttonClearHistory.setOnClickListener(
                v -> AppDatabase.executor().execute(() -> kodikDao.clearSearchHistory()));

        buttonSend.setOnClickListener(v -> performSearch());
        progressDialog = new DelayedProgressDialog();
        updateContentVisibility();
    }

    private void initRecyclerViews() {
        resultAdapter = new SearchResultAdapter();
        resultAdapter.setSearchItemClickListener(this);
        binding.recyclerView.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.recyclerView.setAdapter(resultAdapter);

        historyAdapter = new SearchHistoryAdapter();
        historyAdapter.setListener(this);
        binding.historyRecyclerView.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.historyRecyclerView.setAdapter(historyAdapter);
    }

    private void performSearch() {
        if (binding == null || binding.editTextUrl.getText() == null) return;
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

        final String finalQuery = query;
        final int finalMode = mode;
        final Context appContext = requireContext().getApplicationContext();
        AppDatabase.executor()
                .execute(
                        () ->
                                AppDatabase.getInstance(appContext)
                                        .kodikDao()
                                        .upsertSearchQuery(
                                                new SearchHistoryEntity(
                                                        finalQuery,
                                                        finalMode,
                                                        System.currentTimeMillis())));

        showingHistory = false;
        updateContentVisibility();
        KeyboardUtils.hideKeyboard(this);
        showProgressDialog();
        viewModel.startSearch(finalQuery, finalMode);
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
        kodikDao.observeSearchHistory()
                .observe(
                        getViewLifecycleOwner(),
                        history -> {
                            hasHistory = history != null && !history.isEmpty();
                            historyAdapter.setItems(history);
                            updateContentVisibility();
                        });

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
                                if (!showingHistory && !TextUtils.isEmpty(fallbackSource)) {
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
                            updateContentVisibility();
                        });
    }

    private void updateContentVisibility() {
        if (binding == null) return;
        if (showingHistory && hasHistory) {
            binding.historyContainer.setVisibility(View.VISIBLE);
            binding.recyclerView.setVisibility(View.GONE);
            binding.fallbackBanner.setVisibility(View.GONE);
        } else {
            binding.historyContainer.setVisibility(View.GONE);
            binding.recyclerView.setVisibility(View.VISIBLE);
        }
    }

    @Override
    public void onHistoryItemClicked(SearchHistoryEntity item) {
        if (binding == null) return;
        if (item.mode >= 0 && item.mode < binding.spinnerMethods.getCount()) {
            binding.spinnerMethods.setSelection(item.mode);
        }
        binding.editTextUrl.setText(item.query);
        binding.editTextUrl.setSelection(item.query.length());
        performSearch();
    }

    @Override
    public void onHistoryItemDeleted(SearchHistoryEntity item) {
        final String q = item.query;
        AppDatabase.executor().execute(() -> kodikDao.deleteSearchQuery(q));
    }

    @Override
    public void onTitleClicked(GroupedSearchItem item) {
        SearchResultModel.Results primary = item.getPrimaryResult();
        TitleDetailsFragment details =
                TitleDetailsFragment.newInstanceFromSearch(
                        item.getKey(),
                        primary.getTitle(),
                        primary.getTitleOrig(),
                        primary.getYear(),
                        primary.getType(),
                        item.getPosterUrl(),
                        primary.getShikimoriId(),
                        primary.getKinopoiskId(),
                        primary.getImdbId());
        if (requireActivity() instanceof MainActivity) {
            ((MainActivity) requireActivity()).openTitleDetails(details);
        }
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
        binding = null;
        resultAdapter = null;
        historyAdapter = null;
        progressDialog = null;
    }
}
