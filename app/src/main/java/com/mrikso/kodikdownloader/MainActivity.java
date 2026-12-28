package com.mrikso.kodikdownloader;

import android.os.Bundle;
import android.view.View;

import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;
import androidx.fragment.app.FragmentTransaction;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.mrikso.kodikdownloader.databinding.ActivityMainBinding;
import com.mrikso.kodikdownloader.downloader.DownloadFile;
import com.mrikso.kodikdownloader.fragments.BookmarksFragment;
import com.mrikso.kodikdownloader.fragments.HistoryFragment;
import com.mrikso.kodikdownloader.fragments.MainFragment;
import com.mrikso.kodikdownloader.fragments.TitleDetailsFragment;

public class MainActivity extends AppCompatActivity {

    public static final String TAB_SEARCH = "tab_search";
    public static final String TAB_BOOKMARKS = "tab_bookmarks";
    public static final String TAB_HISTORY = "tab_history";
    private static final String STATE_ACTIVE_TAB = "state_active_tab";

    private ActivityMainBinding binding;
    private String activeTabTag = TAB_SEARCH;
    private OnBackPressedCallback tabBackCallback;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityMainBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        FragmentManager fm = getSupportFragmentManager();

        if (savedInstanceState == null) {
            activeTabTag = TAB_SEARCH;
            fm.beginTransaction()
                    .add(R.id.main_container, new MainFragment(), TAB_SEARCH)
                    .commit();
        } else {
            activeTabTag = savedInstanceState.getString(STATE_ACTIVE_TAB, TAB_SEARCH);
        }

        tabBackCallback =
                new OnBackPressedCallback(false) {
                    @Override
                    public void handleOnBackPressed() {
                        binding.bottomNavigation.setSelectedItemId(R.id.nav_search);
                    }
                };
        getOnBackPressedDispatcher().addCallback(this, tabBackCallback);

        binding.bottomNavigation.setOnItemSelectedListener(
                item -> {
                    int id = item.getItemId();
                    if (id == R.id.nav_search) {
                        switchTab(TAB_SEARCH);
                        return true;
                    } else if (id == R.id.nav_bookmarks) {
                        switchTab(TAB_BOOKMARKS);
                        return true;
                    } else if (id == R.id.nav_history) {
                        switchTab(TAB_HISTORY);
                        return true;
                    }
                    return false;
                });

        fm.addOnBackStackChangedListener(this::updateNavigationState);
        updateNavigationState();
    }

    private void switchTab(@NonNull String targetTag) {
        if (targetTag.equals(activeTabTag)) {
            return;
        }
        FragmentManager fm = getSupportFragmentManager();
        FragmentTransaction ft = fm.beginTransaction();

        Fragment current = fm.findFragmentByTag(activeTabTag);
        if (current != null) {
            ft.hide(current);
        }

        Fragment target = fm.findFragmentByTag(targetTag);
        if (target == null) {
            target = createTabFragment(targetTag);
            ft.add(R.id.main_container, target, targetTag);
        } else {
            ft.show(target);
        }

        ft.commit();
        activeTabTag = targetTag;
        updateNavigationState();
    }

    private Fragment createTabFragment(@NonNull String tag) {
        if (TAB_BOOKMARKS.equals(tag)) {
            return new BookmarksFragment();
        }
        if (TAB_HISTORY.equals(tag)) {
            return new HistoryFragment();
        }
        return new MainFragment();
    }

    public void openTitleDetails(@NonNull TitleDetailsFragment detailsFragment) {
        FragmentManager fm = getSupportFragmentManager();
        FragmentTransaction ft = fm.beginTransaction();

        for (Fragment f : fm.getFragments()) {
            if (f != null
                    && f.isAdded()
                    && !f.isHidden()
                    && f.getId() == R.id.main_container) {
                ft.hide(f);
            }
        }

        ft.add(R.id.main_container, detailsFragment, TitleDetailsFragment.TAG);
        ft.addToBackStack(TitleDetailsFragment.TAG);
        ft.commit();
    }

    private void updateNavigationState() {
        if (binding == null) {
            return;
        }
        boolean hasBackStack = getSupportFragmentManager().getBackStackEntryCount() > 0;
        binding.bottomNavigation.setVisibility(hasBackStack ? View.GONE : View.VISIBLE);
        if (tabBackCallback != null) {
            tabBackCallback.setEnabled(!hasBackStack && !TAB_SEARCH.equals(activeTabTag));
        }
    }

    public void showAboutDialog() {
        String versionCode = String.valueOf(BuildConfig.VERSION_CODE);
        String versionName = BuildConfig.VERSION_NAME;

        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.about)
                .setMessage(getString(R.string.about_text, versionName, versionCode))
                .setNeutralButton(android.R.string.ok, (dialog, which) -> dialog.dismiss())
                .setPositiveButton(
                        "GitHub",
                        (dialog, which) -> {
                            DownloadFile.openInBrowser(
                                    this, "https://github.com/OpexDevelop/KodikDownloader/");
                            dialog.dismiss();
                        })
                .show();
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putString(STATE_ACTIVE_TAB, activeTabTag);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        binding = null;
    }
}
