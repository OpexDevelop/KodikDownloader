package com.mrikso.kodikdownloader.fragments;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.viewpager2.adapter.FragmentStateAdapter;

import com.google.android.material.tabs.TabLayoutMediator;
import com.mrikso.kodikdownloader.MainActivity;
import com.mrikso.kodikdownloader.R;
import com.mrikso.kodikdownloader.databinding.FragmentBookmarksBinding;
import com.mrikso.kodikdownloader.model.BookmarkStatus;
import com.mrikso.kodikdownloader.utils.UiLabels;

public class BookmarksFragment extends Fragment {

    private FragmentBookmarksBinding binding;
    private TabLayoutMediator tabLayoutMediator;

    @Nullable
    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {
        binding = FragmentBookmarksBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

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

        binding.viewPager.setAdapter(
                new FragmentStateAdapter(this) {
                    @NonNull
                    @Override
                    public Fragment createFragment(int position) {
                        return BookmarkListFragment.newInstance(BookmarkStatus.ALL[position]);
                    }

                    @Override
                    public int getItemCount() {
                        return BookmarkStatus.ALL.length;
                    }
                });

        tabLayoutMediator =
                new TabLayoutMediator(
                        binding.tabLayout,
                        binding.viewPager,
                        (tab, position) ->
                                tab.setText(
                                        UiLabels.statusLabel(
                                                requireContext(), BookmarkStatus.ALL[position])));
        tabLayoutMediator.attach();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        if (tabLayoutMediator != null) {
            tabLayoutMediator.detach();
            tabLayoutMediator = null;
        }
        binding = null;
    }
}
