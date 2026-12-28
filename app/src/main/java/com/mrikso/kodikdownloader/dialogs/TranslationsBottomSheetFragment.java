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
import com.mrikso.kodikdownloader.R;
import com.mrikso.kodikdownloader.adapter.TranslationsAdapter;
import com.mrikso.kodikdownloader.databinding.FragmentTranslationsBinding;
import com.mrikso.kodikdownloader.model.GroupedSearchItem;
import com.mrikso.kodikdownloader.model.SearchResultModel;
import com.mrikso.kodikdownloader.viewmodel.MainFragmentViewModel;

public class TranslationsBottomSheetFragment extends BottomSheetDialogFragment
        implements TranslationsAdapter.OnTranslationItemListener {

    private static final String KEY_GROUP_KEY = "KEY_GROUP_KEY";
    private static final String KEY_TITLE = "KEY_TITLE";
    private static final String KEY_BATCH_MODE = "KEY_BATCH_MODE";
    public static final String TAG = "TranslationsBottomSheetFragment";

    private OnTranslationClickListener listener;
    private FragmentTranslationsBinding binding;
    private TranslationsAdapter adapter;
    private boolean batchMode;

    public interface OnTranslationClickListener {
        void onTranslationSelected(SearchResultModel.Results result, boolean batchMode);
    }

    public static TranslationsBottomSheetFragment newInstance(
            String groupKey, String title, boolean batchMode) {
        Bundle args = new Bundle();
        args.putString(KEY_GROUP_KEY, groupKey);
        args.putString(KEY_TITLE, title);
        args.putBoolean(KEY_BATCH_MODE, batchMode);
        TranslationsBottomSheetFragment fragment = new TranslationsBottomSheetFragment();
        fragment.setArguments(args);
        return fragment;
    }

    public void setOnTranslationClickListener(OnTranslationClickListener listener) {
        this.listener = listener;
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

        String groupKey = args.getString(KEY_GROUP_KEY);
        String title = args.getString(KEY_TITLE, "");
        batchMode = args.getBoolean(KEY_BATCH_MODE, false);

        MainFragmentViewModel viewModel =
                new ViewModelProvider(requireActivity()).get(MainFragmentViewModel.class);
        GroupedSearchItem group = viewModel.getGroupedItem(groupKey);
        if (group == null) {
            dismiss();
            return;
        }

        binding.title.setText(
                batchMode ? R.string.select_translation_batch : R.string.select_translation);
        binding.subtitle.setText(title);

        adapter = new TranslationsAdapter();
        adapter.setListener(this);
        binding.recyclerView.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.recyclerView.setAdapter(adapter);
        adapter.setItems(group.getVariants(), title);
    }

    @Override
    public void onTranslationSelected(SearchResultModel.Results result) {
        OnTranslationClickListener currentListener = this.listener;
        dismiss();
        if (currentListener != null) {
            currentListener.onTranslationSelected(result, batchMode);
        }
    }

    @Override
    public void onTranslationBatchDownload(SearchResultModel.Results result) {
        OnTranslationClickListener currentListener = this.listener;
        dismiss();
        if (currentListener != null) {
            currentListener.onTranslationSelected(result, true);
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
        adapter = null;
        listener = null;
    }
}
