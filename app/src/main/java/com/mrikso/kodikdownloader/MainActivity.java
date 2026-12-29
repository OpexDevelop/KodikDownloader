package com.mrikso.kodikdownloader;

import android.content.ActivityNotFoundException;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;
import androidx.fragment.app.FragmentTransaction;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.mrikso.kodikdownloader.databinding.ActivityMainBinding;
import com.mrikso.kodikdownloader.db.AppDatabase;
import com.mrikso.kodikdownloader.downloader.DownloadFile;
import com.mrikso.kodikdownloader.fragments.BookmarksFragment;
import com.mrikso.kodikdownloader.fragments.HistoryFragment;
import com.mrikso.kodikdownloader.fragments.MainFragment;
import com.mrikso.kodikdownloader.fragments.TitleDetailsFragment;
import com.mrikso.kodikdownloader.model.BackupData;
import com.mrikso.kodikdownloader.utils.BackupManager;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class MainActivity extends AppCompatActivity {

    public static final String TAB_SEARCH = "tab_search";
    public static final String TAB_BOOKMARKS = "tab_bookmarks";
    public static final String TAB_HISTORY = "tab_history";
    private static final String STATE_ACTIVE_TAB = "state_active_tab";

    private ActivityMainBinding binding;
    private String activeTabTag = TAB_SEARCH;
    private OnBackPressedCallback tabBackCallback;

    private final ActivityResultLauncher<String> exportBackupLauncher =
            registerForActivityResult(
                    new ActivityResultContracts.CreateDocument("application/json"),
                    this::handleExportUri);

    private final ActivityResultLauncher<String[]> importBackupLauncher =
            registerForActivityResult(
                    new ActivityResultContracts.OpenDocument(), this::handleImportUri);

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

    public void startExportBackup() {
        String date = new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date());
        try {
            exportBackupLauncher.launch("kodik_backup_" + date + ".json");
        } catch (ActivityNotFoundException e) {
            Toast.makeText(
                            this,
                            getString(R.string.backup_export_error, e.getMessage()),
                            Toast.LENGTH_LONG)
                    .show();
        }
    }

    public void startImportBackup() {
        try {
            importBackupLauncher.launch(new String[] {"application/json", "*/*"});
        } catch (ActivityNotFoundException e) {
            Toast.makeText(this, R.string.backup_import_error, Toast.LENGTH_LONG).show();
        }
    }

    private void handleExportUri(Uri uri) {
        if (uri == null) return;
        AppDatabase.executor()
                .execute(
                        () -> {
                            try {
                                BackupData data = BackupManager.exportToUri(this, uri);
                                String msg =
                                        getString(
                                                R.string.backup_export_success,
                                                data.countBookmarks(),
                                                data.countHistory(),
                                                data.countEpisodeProgress(),
                                                data.countSearchHistory());
                                runOnUiThread(
                                        () ->
                                                Toast.makeText(
                                                                MainActivity.this,
                                                                msg,
                                                                Toast.LENGTH_LONG)
                                                        .show());
                            } catch (Exception e) {
                                String err =
                                        e.getMessage() != null
                                                ? e.getMessage()
                                                : e.getClass().getSimpleName();
                                runOnUiThread(
                                        () ->
                                                Toast.makeText(
                                                                MainActivity.this,
                                                                getString(
                                                                        R.string
                                                                                .backup_export_error,
                                                                        err),
                                                                Toast.LENGTH_LONG)
                                                        .show());
                            }
                        });
    }

    private void handleImportUri(Uri uri) {
        if (uri == null) return;
        AppDatabase.executor()
                .execute(
                        () -> {
                            try {
                                BackupData data = BackupManager.readFromUri(this, uri);
                                runOnUiThread(
                                        () -> {
                                            if (isFinishing() || isDestroyed()) return;
                                            showImportConfirmDialog(data);
                                        });
                            } catch (Exception e) {
                                runOnUiThread(
                                        () ->
                                                Toast.makeText(
                                                                MainActivity.this,
                                                                R.string.backup_import_error,
                                                                Toast.LENGTH_LONG)
                                                        .show());
                            }
                        });
    }

    private void showImportConfirmDialog(BackupData data) {
        String message =
                getString(
                        R.string.backup_import_summary,
                        data.countBookmarks(),
                        data.countHistory(),
                        data.countEpisodeProgress(),
                        data.countSearchHistory(),
                        data.countFavorites());

        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.backup_import_title)
                .setMessage(message)
                .setPositiveButton(
                        R.string.backup_import_merge, (d, w) -> performRestore(data, false))
                .setNeutralButton(
                        R.string.backup_import_replace, (d, w) -> performRestore(data, true))
                .setNegativeButton(android.R.string.cancel, (d, w) -> d.dismiss())
                .show();
    }

    private void performRestore(BackupData data, boolean replaceAll) {
        AppDatabase.executor()
                .execute(
                        () -> {
                            try {
                                BackupManager.restore(this, data, replaceAll);
                                runOnUiThread(
                                        () ->
                                                Toast.makeText(
                                                                MainActivity.this,
                                                                R.string.backup_import_success,
                                                                Toast.LENGTH_SHORT)
                                                        .show());
                            } catch (Exception e) {
                                runOnUiThread(
                                        () ->
                                                Toast.makeText(
                                                                MainActivity.this,
                                                                R.string.backup_import_error,
                                                                Toast.LENGTH_LONG)
                                                        .show());
                            }
                        });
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
