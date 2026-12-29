package com.mrikso.kodikdownloader.fragments;

import android.content.Context;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.bumptech.glide.Glide;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.mrikso.kodikdownloader.R;
import com.mrikso.kodikdownloader.adapter.TranslationsAdapter;
import com.mrikso.kodikdownloader.api.ApiClient;
import com.mrikso.kodikdownloader.databinding.DialogBatchProgressBinding;
import com.mrikso.kodikdownloader.databinding.DialogQualityChooserBinding;
import com.mrikso.kodikdownloader.databinding.FragmentTitleDetailsBinding;
import com.mrikso.kodikdownloader.db.AppDatabase;
import com.mrikso.kodikdownloader.db.BookmarkEntity;
import com.mrikso.kodikdownloader.db.EpisodeProgressEntity;
import com.mrikso.kodikdownloader.db.KodikDao;
import com.mrikso.kodikdownloader.db.WatchHistoryEntity;
import com.mrikso.kodikdownloader.dialogs.DelayedProgressDialog;
import com.mrikso.kodikdownloader.dialogs.EpisodesBottomSheetFragment;
import com.mrikso.kodikdownloader.dialogs.PosterDialogFragment;
import com.mrikso.kodikdownloader.downloader.DownloadFile;
import com.mrikso.kodikdownloader.downloader.DownloaderMode;
import com.mrikso.kodikdownloader.model.BatchProgress;
import com.mrikso.kodikdownloader.model.BookmarkStatus;
import com.mrikso.kodikdownloader.model.EpisodeItem;
import com.mrikso.kodikdownloader.model.GroupedSearchItem;
import com.mrikso.kodikdownloader.model.SearchItem;
import com.mrikso.kodikdownloader.model.SearchResultModel;
import com.mrikso.kodikdownloader.service.AnixartService;
import com.mrikso.kodikdownloader.service.KodikService;
import com.mrikso.kodikdownloader.service.KodikVideosService;
import com.mrikso.kodikdownloader.utils.FavoriteTranslationsPrefs;
import com.mrikso.kodikdownloader.utils.FileNameUtils;
import com.mrikso.kodikdownloader.utils.IDMUtil;
import com.mrikso.kodikdownloader.utils.PlaybackPrefs;
import com.mrikso.kodikdownloader.utils.QualitySelector;
import com.mrikso.kodikdownloader.utils.SearchResultGrouper;
import com.mrikso.kodikdownloader.utils.UiLabels;
import com.mrikso.kodikdownloader.utils.VoiceMatcher;
import com.mrikso.kodikdownloader.viewmodel.MainFragmentViewModel;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class TitleDetailsFragment extends Fragment
        implements TranslationsAdapter.OnTranslationItemListener {

    public static final String TAG = "TitleDetailsFragment";
    private static final String KODIK_TOKEN = "4492ae176f94d3103750b9443139fdc5";
    private static final int REFRESH_LIMIT = 100;

    private static final String ARG_GROUP_KEY = "arg_group_key";
    private static final String ARG_TITLE = "arg_title";
    private static final String ARG_TITLE_ORIG = "arg_title_orig";
    private static final String ARG_YEAR = "arg_year";
    private static final String ARG_TYPE = "arg_type";
    private static final String ARG_POSTER = "arg_poster";
    private static final String ARG_SHIKI_ID = "arg_shiki_id";
    private static final String ARG_KP_ID = "arg_kp_id";
    private static final String ARG_IMDB_ID = "arg_imdb_id";

    private static final String STATE_DESC_EXPANDED = "state_desc_expanded";
    private static final String STATE_BATCH_MODE = "state_batch_mode";
    private static final String STATE_VARIANT_ID = "state_variant_id";
    private static final String STATE_VARIANT_LINK = "state_variant_link";
    private static final String STATE_TR_ID = "state_tr_id";
    private static final String STATE_TR_TITLE = "state_tr_title";

    private FragmentTitleDetailsBinding binding;
    private MainFragmentViewModel viewModel;
    private KodikDao kodikDao;
    private PlaybackPrefs playbackPrefs;
    private FavoriteTranslationsPrefs favoritePrefs;
    private TranslationsAdapter translationsAdapter;
    private DelayedProgressDialog progressDialog;

    private AlertDialog batchProgressDialog;
    private DialogBatchProgressBinding batchProgressBinding;
    private Call<SearchResultModel> refreshCall;

    private String groupKey;
    private String argTitle;
    private String argTitleOrig;
    private int argYear;
    private String argType;
    private String argPoster;
    private String argShikiId;
    private String argKpId;
    private String argImdbId;

    private GroupedSearchItem currentGroup;
    private BookmarkEntity currentBookmark;
    private WatchHistoryEntity currentHistory;
    private final Map<String, EpisodeProgressEntity> episodeProgressMap = new HashMap<>();
    private final Map<String, Long> anixartViewsByVariantKey = new HashMap<>();
    private boolean anixartFetchStarted = false;
    private String anixartFetchedForKey;

    private boolean descriptionExpanded = false;
    private String activeBatchModeName;
    private String activeVariantId;
    private String activeVariantLink;
    private int activeTranslationId;
    private String activeTranslationTitle;

    public static TitleDetailsFragment newInstanceFromSearch(
            String groupKey,
            String title,
            String titleOrig,
            int year,
            String type,
            String posterUrl,
            String shikiId,
            String kpId,
            String imdbId) {
        Bundle args = new Bundle();
        args.putString(ARG_GROUP_KEY, groupKey);
        args.putString(ARG_TITLE, title);
        args.putString(ARG_TITLE_ORIG, titleOrig);
        args.putInt(ARG_YEAR, year);
        args.putString(ARG_TYPE, type);
        args.putString(ARG_POSTER, posterUrl);
        args.putString(ARG_SHIKI_ID, shikiId);
        args.putString(ARG_KP_ID, kpId);
        args.putString(ARG_IMDB_ID, imdbId);
        TitleDetailsFragment fragment = new TitleDetailsFragment();
        fragment.setArguments(args);
        return fragment;
    }

    @Nullable
    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {
        binding = FragmentTitleDetailsBinding.inflate(inflater, container, false);
        viewModel = new ViewModelProvider(requireActivity()).get(MainFragmentViewModel.class);
        kodikDao = AppDatabase.getInstance(requireContext()).kodikDao();
        playbackPrefs = new PlaybackPrefs(requireContext());
        favoritePrefs = new FavoriteTranslationsPrefs(requireContext());
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        Bundle args = getArguments();
        if (args == null) {
            getParentFragmentManager().popBackStack();
            return;
        }

        groupKey = args.getString(ARG_GROUP_KEY, "");
        argTitle = args.getString(ARG_TITLE, "");
        argTitleOrig = args.getString(ARG_TITLE_ORIG, "");
        argYear = args.getInt(ARG_YEAR, 0);
        argType = args.getString(ARG_TYPE, "");
        argPoster = args.getString(ARG_POSTER);
        argShikiId = args.getString(ARG_SHIKI_ID);
        argKpId = args.getString(ARG_KP_ID);
        argImdbId = args.getString(ARG_IMDB_ID);

        if (savedInstanceState != null) {
            descriptionExpanded = savedInstanceState.getBoolean(STATE_DESC_EXPANDED, false);
            activeBatchModeName = savedInstanceState.getString(STATE_BATCH_MODE);
            activeVariantId = savedInstanceState.getString(STATE_VARIANT_ID);
            activeVariantLink = savedInstanceState.getString(STATE_VARIANT_LINK);
            activeTranslationId = savedInstanceState.getInt(STATE_TR_ID, 0);
            activeTranslationTitle = savedInstanceState.getString(STATE_TR_TITLE);
        }

        progressDialog = new DelayedProgressDialog();
        binding.toolbar.setNavigationOnClickListener(
                v -> getParentFragmentManager().popBackStack());

        translationsAdapter = new TranslationsAdapter();
        translationsAdapter.setFavoritePrefs(favoritePrefs);
        translationsAdapter.setListener(this);
        binding.translationsRecyclerView.setLayoutManager(
                new LinearLayoutManager(requireContext()));
        binding.translationsRecyclerView.setAdapter(translationsAdapter);

        binding.buttonMode.setOnClickListener(v -> showModeChooserDialog());
        binding.buttonQuality.setOnClickListener(v -> showPreferredQualityDialog());
        binding.buttonStatus.setOnClickListener(v -> showBookmarkStatusDialog());
        binding.poster.setOnClickListener(v -> openPosterFullscreen());
        binding.descriptionContainer.setOnClickListener(v -> toggleDescription());
        binding.descriptionToggle.setOnClickListener(v -> toggleDescription());

        updateModeQualityButtons();
        bindBasicInfo();

        currentGroup = viewModel.getGroupedItem(groupKey);
        if (currentGroup != null) {
            bindGroupMetadata(currentGroup);
            applyTranslationFilters();
            fetchAnixartViewsIfNeeded(currentGroup);
        } else {
            refreshFromApi();
        }

        initFragmentResultListener();
        initObservers();
    }

    private void initFragmentResultListener() {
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
                                    handleMultiEpisodesSelected(selected);
                                }
                            } else {
                                EpisodeItem episode =
                                        bundle.getParcelable(
                                                EpisodesBottomSheetFragment.RESULT_EPISODE);
                                if (episode != null) {
                                    viewModel.setCurrentEpisodeItem(episode);
                                    showProgressDialog();
                                    viewModel.loadVideos(episode.getEpisodeUrl());
                                }
                            }
                        });
    }

    private void initObservers() {
        kodikDao.observeBookmark(groupKey)
                .observe(
                        getViewLifecycleOwner(),
                        bookmark -> {
                            currentBookmark = bookmark;
                            updateStatusButton();
                            if (currentGroup == null && bookmark != null) {
                                bindBookmarkMetadata(bookmark);
                            }
                            applyTranslationFilters();
                            updateContinueButton();
                        });

        kodikDao.observeHistoryItem(groupKey)
                .observe(
                        getViewLifecycleOwner(),
                        history -> {
                            currentHistory = history;
                            applyTranslationFilters();
                            updateContinueButton();
                        });

        kodikDao.observeEpisodeProgress(groupKey)
                .observe(
                        getViewLifecycleOwner(),
                        list -> {
                            episodeProgressMap.clear();
                            if (list != null) {
                                for (EpisodeProgressEntity e : list) {
                                    episodeProgressMap.put(e.season + "_" + e.episode, e);
                                }
                            }
                            updateContinueButton();
                        });

        viewModel
                .getVideosMap()
                .observe(
                        getViewLifecycleOwner(),
                        result -> {
                            if (result == null) return;
                            hideProgressDialog();
                            viewModel.clearVideosMap();
                            if (result.isEmpty()) {
                                Toast.makeText(
                                                requireContext(),
                                                R.string.batch_no_links,
                                                Toast.LENGTH_LONG)
                                        .show();
                                return;
                            }
                            String pref = playbackPrefs.getPreferredQuality();
                            QualitySelector.Selection resolved =
                                    QualitySelector.resolve(result, pref);
                            if (resolved != null) {
                                launchSingleVideo(resolved.url);
                            } else {
                                showSingleQualityChooser(result);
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
                            if (result.isEmpty()) {
                                Toast.makeText(
                                                requireContext(),
                                                R.string.batch_no_links,
                                                Toast.LENGTH_LONG)
                                        .show();
                                return;
                            }
                            handleBatchVideosLoaded(result);
                        });
    }

    private void fetchAnixartViewsIfNeeded(GroupedSearchItem group) {
        if (group == null || group.getPrimaryResult() == null) return;
        if (anixartFetchStarted && groupKey.equals(anixartFetchedForKey)) return;

        anixartFetchStarted = true;
        anixartFetchedForKey = groupKey;

        SearchResultModel.Results p = group.getPrimaryResult();
        String titleRu = !TextUtils.isEmpty(p.getTitle()) ? p.getTitle() : argTitle;
        String titleOrig = !TextUtils.isEmpty(p.getTitleOrig()) ? p.getTitleOrig() : argTitleOrig;
        int year = p.getYear() > 0 ? p.getYear() : argYear;
        int episodes = p.getEpisodesCount();
        boolean isSerial = p.getType() != null && p.getType().contains("serial");
        final String requestedKey = groupKey;

        AnixartService.getInstance()
                .fetchVoicesForTitle(
                        requestedKey,
                        titleRu,
                        titleOrig,
                        year,
                        episodes,
                        isSerial,
                        voices -> {
                            if (binding == null
                                    || !isAdded()
                                    || !requestedKey.equals(groupKey)
                                    || currentGroup == null) {
                                return;
                            }
                            anixartViewsByVariantKey.clear();
                            if (voices != null && !voices.isEmpty()) {
                                anixartViewsByVariantKey.putAll(
                                        VoiceMatcher.matchViews(
                                                currentGroup.getVariants(), voices));
                            }
                            applyTranslationFilters();
                        });
    }

    private long getVariantViews(SearchResultModel.Results variant) {
        Long value = anixartViewsByVariantKey.get(VoiceMatcher.getVariantMapKey(variant));
        return value != null ? value : 0L;
    }

    private void bindBasicInfo() {
        binding.toolbar.setTitle(argTitle);
        binding.titleText.setText(argTitle);
        if (!TextUtils.isEmpty(argTitleOrig)) {
            binding.origTitleText.setVisibility(View.VISIBLE);
            binding.origTitleText.setText(argTitleOrig);
        } else {
            binding.origTitleText.setVisibility(View.GONE);
        }
        if (argYear > 0) {
            binding.metaText.setText(String.valueOf(argYear));
        }
        loadPoster(argPoster);
    }

    private void loadPoster(String url) {
        if (binding == null) return;
        if (!TextUtils.isEmpty(url)) {
            Glide.with(binding.poster)
                    .load(url)
                    .placeholder(R.drawable.bg_poster_placeholder)
                    .error(R.drawable.bg_poster_placeholder)
                    .centerCrop()
                    .into(binding.poster);
        } else {
            Glide.with(binding.poster).clear(binding.poster);
            binding.poster.setImageResource(R.drawable.bg_poster_placeholder);
        }
    }

    private void bindGroupMetadata(GroupedSearchItem group) {
        if (binding == null || group == null) return;
        SearchResultModel.Results primary = group.getPrimaryResult();
        SearchResultModel.Results.MaterialData md = group.getBestMaterialData();

        String title = !TextUtils.isEmpty(primary.getTitle()) ? primary.getTitle() : argTitle;
        binding.toolbar.setTitle(title);
        binding.titleText.setText(title);

        if (!TextUtils.isEmpty(primary.getTitleOrig())) {
            binding.origTitleText.setVisibility(View.VISIBLE);
            binding.origTitleText.setText(primary.getTitleOrig());
        } else {
            binding.origTitleText.setVisibility(View.GONE);
        }

        String poster = group.getPosterUrl();
        if (!TextUtils.isEmpty(poster)) {
            argPoster = poster;
            loadPoster(poster);
        }

        int year = primary.getYear() > 0 ? primary.getYear() : argYear;
        String kind = md != null ? md.getAnimeKind() : null;
        String statusStr =
                md != null
                        ? (!TextUtils.isEmpty(md.getAnimeStatus())
                                ? md.getAnimeStatus()
                                : md.getAllStatus())
                        : null;
        Integer epAired = md != null ? md.getEpisodesAired() : null;
        Integer epTotal = md != null ? md.getEpisodesTotal() : null;
        Integer duration = md != null ? md.getDuration() : null;
        Integer minAge = md != null ? md.getMinimalAge() : null;
        String mpaa = md != null ? md.getRatingMpaa() : null;

        List<String> metaParts = new ArrayList<>();
        if (year > 0) metaParts.add(String.valueOf(year));
        if (!TextUtils.isEmpty(kind)) metaParts.add(kind.toUpperCase(Locale.ROOT));
        if (!TextUtils.isEmpty(statusStr)) metaParts.add(statusStr);
        if (epAired != null
                && epAired > 0
                && epTotal != null
                && epTotal > 0
                && !"released".equalsIgnoreCase(statusStr)) {
            metaParts.add(getString(R.string.episodes_aired_total, epAired, epTotal));
        } else if (primary.getType() != null
                && primary.getType().contains("serial")
                && primary.getEpisodesCount() > 0) {
            metaParts.add(
                    getResources()
                            .getQuantityString(
                                    R.plurals.episode_hint,
                                    primary.getEpisodesCount(),
                                    primary.getEpisodesCount()));
        } else if (epTotal != null && epTotal > 0) {
            metaParts.add(
                    getResources()
                            .getQuantityString(R.plurals.episode_hint, epTotal, epTotal));
        }
        if (duration != null && duration > 0) {
            metaParts.add(getString(R.string.duration_min, duration));
        }
        if (minAge != null && minAge > 0) {
            metaParts.add(minAge + "+");
        } else if (!TextUtils.isEmpty(mpaa)) {
            metaParts.add(mpaa.toUpperCase(Locale.ROOT));
        }
        binding.metaText.setText(TextUtils.join(" • ", metaParts));

        bindRatings(
                md != null ? md.getShikimoriRating() : null,
                md != null ? md.getKinopoiskRating() : null,
                md != null ? md.getImdbRating() : null);

        String genres = extractJoinedGenres(md);
        String studios =
                md != null && md.getAnimeStudios() != null && !md.getAnimeStudios().isEmpty()
                        ? TextUtils.join(", ", md.getAnimeStudios())
                        : null;
        String desc =
                md != null
                        ? (!TextUtils.isEmpty(md.getAnimeDescription())
                                ? md.getAnimeDescription()
                                : md.getDescription())
                        : null;

        bindInfoBlock(genres, studios, desc);
    }

    private void bindBookmarkMetadata(BookmarkEntity b) {
        if (binding == null) return;
        binding.toolbar.setTitle(b.title);
        binding.titleText.setText(b.title);
        if (!TextUtils.isEmpty(b.titleOrig)) {
            binding.origTitleText.setVisibility(View.VISIBLE);
            binding.origTitleText.setText(b.titleOrig);
        }
        if (!TextUtils.isEmpty(b.posterUrl)) {
            argPoster = b.posterUrl;
            loadPoster(b.posterUrl);
        }
        List<String> metaParts = new ArrayList<>();
        if (b.year > 0) metaParts.add(String.valueOf(b.year));
        if (!TextUtils.isEmpty(b.animeKind)) metaParts.add(b.animeKind.toUpperCase(Locale.ROOT));
        if (!TextUtils.isEmpty(b.statusText)) metaParts.add(b.statusText);
        if (b.duration != null && b.duration > 0) {
            metaParts.add(getString(R.string.duration_min, b.duration));
        }
        if (b.minimalAge != null && b.minimalAge > 0) {
            metaParts.add(b.minimalAge + "+");
        } else if (!TextUtils.isEmpty(b.ratingMpaa)) {
            metaParts.add(b.ratingMpaa.toUpperCase(Locale.ROOT));
        }
        binding.metaText.setText(TextUtils.join(" • ", metaParts));

        bindRatings(b.shikimoriRating, b.kinopoiskRating, b.imdbRating);
        bindInfoBlock(b.genres, b.studios, b.description);
    }

    private void bindRatings(Double shiki, Double kp, Double imdb) {
        binding.ratingsContainer.removeAllViews();
        boolean any = false;
        if (shiki != null && shiki > 0) {
            addRatingBadge(getString(R.string.rating_shiki, formatRating(shiki)));
            any = true;
        }
        if (kp != null && kp > 0) {
            addRatingBadge(getString(R.string.rating_kp, formatRating(kp)));
            any = true;
        }
        if (imdb != null && imdb > 0) {
            addRatingBadge(getString(R.string.rating_imdb, formatRating(imdb)));
            any = true;
        }
        binding.ratingsScroll.setVisibility(any ? View.VISIBLE : View.GONE);
    }

    private String formatRating(Double value) {
        return String.format(Locale.US, "%.1f", value);
    }

    private void addRatingBadge(String text) {
        TextView badge = new TextView(requireContext());
        badge.setText(text);
        badge.setTextSize(12f);
        badge.setBackgroundResource(R.drawable.bg_poster_placeholder);
        int padH = dpToPx(8);
        int padV = dpToPx(4);
        badge.setPadding(padH, padV, padH, padV);
        LinearLayout.LayoutParams lp =
                new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMarginEnd(dpToPx(6));
        badge.setLayoutParams(lp);
        binding.ratingsContainer.addView(badge);
    }

    private int dpToPx(int dp) {
        return Math.round(dp * getResources().getDisplayMetrics().density);
    }

    private void bindInfoBlock(String genres, String studios, String desc) {
        boolean hasAny = false;
        if (!TextUtils.isEmpty(genres)) {
            binding.genresText.setVisibility(View.VISIBLE);
            binding.genresText.setText(getString(R.string.genres_label, genres));
            hasAny = true;
        } else {
            binding.genresText.setVisibility(View.GONE);
        }

        if (!TextUtils.isEmpty(studios)) {
            binding.studiosText.setVisibility(View.VISIBLE);
            binding.studiosText.setText(getString(R.string.studios_label, studios));
            hasAny = true;
        } else {
            binding.studiosText.setVisibility(View.GONE);
        }

        if (!TextUtils.isEmpty(desc)) {
            String trimmed = desc.trim();
            boolean expandable = trimmed.length() > 180 || trimmed.split("\n").length > 4;
            binding.descriptionContainer.setVisibility(View.VISIBLE);
            binding.descriptionText.setText(trimmed);
            binding.descriptionText.setMaxLines(descriptionExpanded ? Integer.MAX_VALUE : 4);
            binding.descriptionToggle.setVisibility(expandable ? View.VISIBLE : View.GONE);
            binding.descriptionToggle.setText(
                    descriptionExpanded
                            ? R.string.collapse_description
                            : R.string.expand_description);
            hasAny = true;
        } else {
            binding.descriptionContainer.setVisibility(View.GONE);
            binding.descriptionToggle.setVisibility(View.GONE);
        }

        binding.infoContainer.setVisibility(hasAny ? View.VISIBLE : View.GONE);
    }

    private void openPosterFullscreen() {
        if (TextUtils.isEmpty(argPoster)) return;
        String title =
                binding != null && binding.titleText.getText() != null
                        ? binding.titleText.getText().toString()
                        : argTitle;
        PosterDialogFragment.newInstance(argPoster, title)
                .show(getParentFragmentManager(), PosterDialogFragment.TAG);
    }

    private void toggleDescription() {
        if (binding == null || binding.descriptionToggle.getVisibility() != View.VISIBLE) {
            return;
        }
        descriptionExpanded = !descriptionExpanded;
        binding.descriptionText.setMaxLines(descriptionExpanded ? Integer.MAX_VALUE : 4);
        binding.descriptionToggle.setText(
                descriptionExpanded ? R.string.collapse_description : R.string.expand_description);
    }

    private String extractJoinedGenres(SearchResultModel.Results.MaterialData md) {
        if (md == null) return null;
        if (md.getAnimeGenres() != null && !md.getAnimeGenres().isEmpty()) {
            return TextUtils.join(", ", md.getAnimeGenres());
        }
        if (md.getAllGenres() != null && !md.getAllGenres().isEmpty()) {
            return TextUtils.join(", ", md.getAllGenres());
        }
        if (md.getGenres() != null && !md.getGenres().isEmpty()) {
            return TextUtils.join(", ", md.getGenres());
        }
        return null;
    }

    private void refreshFromApi() {
        if (binding != null) {
            binding.refreshProgress.setVisibility(View.VISIBLE);
        }
        KodikService service = ApiClient.getInstance().getKodikService();
        if (!TextUtils.isEmpty(argShikiId)) {
            refreshCall = service.searchByShikimoriId(KODIK_TOKEN, argShikiId, REFRESH_LIMIT);
        } else if (!TextUtils.isEmpty(argKpId)) {
            refreshCall = service.searchByKinopoiskId(KODIK_TOKEN, argKpId, REFRESH_LIMIT);
        } else if (!TextUtils.isEmpty(argImdbId)) {
            refreshCall = service.searchByIMDbId(KODIK_TOKEN, argImdbId, REFRESH_LIMIT);
        } else if (!TextUtils.isEmpty(argTitle)) {
            refreshCall = service.searchByTitle(KODIK_TOKEN, argTitle, REFRESH_LIMIT);
        } else {
            if (binding != null) {
                binding.refreshProgress.setVisibility(View.GONE);
            }
            return;
        }

        refreshCall.enqueue(
                new Callback<SearchResultModel>() {
                    @Override
                    public void onResponse(
                            @NonNull Call<SearchResultModel> call,
                            @NonNull Response<SearchResultModel> response) {
                        if (binding == null) return;
                        binding.refreshProgress.setVisibility(View.GONE);
                        SearchResultModel body = response.body();
                        if (!response.isSuccessful()
                                || body == null
                                || body.getResults() == null
                                || body.getResults().isEmpty()) {
                            return;
                        }
                        List<GroupedSearchItem> groups =
                                SearchResultGrouper.group(body.getResults());
                        GroupedSearchItem matched = null;
                        for (GroupedSearchItem g : groups) {
                            if (groupKey.equals(g.getKey())) {
                                matched = g;
                                break;
                            }
                        }
                        if (matched == null && !groups.isEmpty()) {
                            matched = groups.get(0);
                        }
                        if (matched != null) {
                            currentGroup = matched;
                            bindGroupMetadata(matched);
                            applyTranslationFilters();
                            updateContinueButton();
                            syncBookmarkMetadataIfExists(matched);
                            fetchAnixartViewsIfNeeded(matched);
                        }
                    }

                    @Override
                    public void onFailure(
                            @NonNull Call<SearchResultModel> call, @NonNull Throwable t) {
                        if (call.isCanceled() || binding == null) return;
                        binding.refreshProgress.setVisibility(View.GONE);
                        Toast.makeText(
                                        requireContext(),
                                        R.string.refreshing_error,
                                        Toast.LENGTH_SHORT)
                                .show();
                    }
                });
    }

    private void syncBookmarkMetadataIfExists(GroupedSearchItem group) {
        final String key = groupKey;
        final BookmarkEntity fresh = buildBookmarkEntity(group, BookmarkStatus.PLANNED);
        AppDatabase.executor()
                .execute(
                        () -> {
                            BookmarkEntity existing = kodikDao.getBookmarkSync(key);
                            if (existing != null) {
                                fresh.status = existing.status;
                                fresh.preferredTranslationId = existing.preferredTranslationId;
                                fresh.preferredTranslationTitle =
                                        existing.preferredTranslationTitle;
                                fresh.preferredVariantId = existing.preferredVariantId;
                                fresh.preferredVariantLink = existing.preferredVariantLink;
                                fresh.updatedAt = existing.updatedAt;
                                kodikDao.upsertBookmark(fresh);
                            }
                        });
    }

    private void applyTranslationFilters() {
        if (binding == null || translationsAdapter == null) return;
        if (currentGroup == null || currentGroup.getVariants() == null) {
            translationsAdapter.setViewCounts(Collections.emptyMap());
            translationsAdapter.setItems(Collections.emptyList(), argTitle);
            binding.emptyTranslationsView.setVisibility(
                    binding.refreshProgress.getVisibility() == View.VISIBLE
                            ? View.GONE
                            : View.VISIBLE);
            return;
        }

        final int lastTrId = getPreferredTranslationId();
        final String lastTrTitle = getPreferredTranslationTitle();
        final String lastVarId = getPreferredVariantId();
        final boolean hasAnixartViews = !anixartViewsByVariantKey.isEmpty();

        translationsAdapter.setLastUsed(lastTrId, lastTrTitle, lastVarId);
        translationsAdapter.setViewCounts(anixartViewsByVariantKey);

        List<SearchResultModel.Results> filtered = new ArrayList<>();
        for (SearchResultModel.Results item : currentGroup.getVariants()) {
            if (item != null) {
                filtered.add(item);
            }
        }

        Collections.sort(
                filtered,
                (a, b) -> {
                    boolean favA = favoritePrefs.isFavorite(a.getTranslation());
                    boolean favB = favoritePrefs.isFavorite(b.getTranslation());
                    if (favA != favB) return favA ? -1 : 1;

                    if (hasAnixartViews) {
                        long viewsA = getVariantViews(a);
                        long viewsB = getVariantViews(b);
                        if (viewsA != viewsB) {
                            return Long.compare(viewsB, viewsA);
                        }
                    }

                    boolean lastA = matchesPreferred(a, lastTrId, lastTrTitle, lastVarId);
                    boolean lastB = matchesPreferred(b, lastTrId, lastTrTitle, lastVarId);
                    if (lastA != lastB) return lastA ? -1 : 1;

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

        String headerTitle =
                currentGroup.getPrimaryResult() != null
                        ? currentGroup.getPrimaryResult().getTitle()
                        : argTitle;
        translationsAdapter.setItems(filtered, headerTitle);
        binding.emptyTranslationsView.setVisibility(filtered.isEmpty() ? View.VISIBLE : View.GONE);
        binding.translationsRecyclerView.setVisibility(
                filtered.isEmpty() ? View.GONE : View.VISIBLE);
    }

    private int getPreferredTranslationId() {
        if (currentHistory != null && currentHistory.translationId > 0) {
            return currentHistory.translationId;
        }
        return currentBookmark != null ? currentBookmark.preferredTranslationId : 0;
    }

    private String getPreferredTranslationTitle() {
        if (currentHistory != null && !TextUtils.isEmpty(currentHistory.translationTitle)) {
            return currentHistory.translationTitle;
        }
        return currentBookmark != null ? currentBookmark.preferredTranslationTitle : null;
    }

    private String getPreferredVariantId() {
        if (currentHistory != null && !TextUtils.isEmpty(currentHistory.variantId)) {
            return currentHistory.variantId;
        }
        return currentBookmark != null ? currentBookmark.preferredVariantId : null;
    }

    private String getPreferredVariantLink() {
        if (currentHistory != null && !TextUtils.isEmpty(currentHistory.variantLink)) {
            return currentHistory.variantLink;
        }
        return currentBookmark != null ? currentBookmark.preferredVariantLink : null;
    }

    private boolean matchesPreferred(
            SearchResultModel.Results r, int trId, String trTitle, String varId) {
        if (r == null) return false;
        if (!TextUtils.isEmpty(varId) && varId.equals(r.getId())) {
            return true;
        }
        SearchResultModel.Results.Translation tr = r.getTranslation();
        if (tr == null) return false;
        if (trId > 0 && trId == tr.getId()) {
            return true;
        }
        return !TextUtils.isEmpty(trTitle) && trTitle.equalsIgnoreCase(tr.getTitle());
    }

    private void updateModeQualityButtons() {
        if (binding == null) return;
        binding.buttonMode.setText(
                UiLabels.modeShortLabel(requireContext(), playbackPrefs.getDownloaderMode()));
        binding.buttonQuality.setText(
                UiLabels.qualityLabel(requireContext(), playbackPrefs.getPreferredQuality()));
    }

    private void showModeChooserDialog() {
        DownloaderMode[] modes =
                new DownloaderMode[] {
                    DownloaderMode.PLAYER,
                    DownloaderMode.IDM,
                    DownloaderMode.BROWSER,
                    DownloaderMode.COPY,
                    DownloaderMode.SHARE
                };
        DownloaderMode current = playbackPrefs.getDownloaderMode();
        int checked = 0;
        String[] labels = new String[modes.length];
        for (int i = 0; i < modes.length; i++) {
            labels[i] = UiLabels.modeFullLabel(requireContext(), modes[i]);
            if (modes[i] == current) checked = i;
        }

        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.choose_mode_title)
                .setSingleChoiceItems(
                        labels,
                        checked,
                        (d, index) -> {
                            playbackPrefs.setDownloaderMode(modes[index]);
                            updateModeQualityButtons();
                            d.dismiss();
                        })
                .setNegativeButton(android.R.string.cancel, (d, w) -> d.dismiss())
                .show();
    }

    private void showPreferredQualityDialog() {
        String[] options = PlaybackPrefs.QUALITY_OPTIONS;
        String current = playbackPrefs.getPreferredQuality();
        int checked = 0;
        String[] labels = new String[options.length];
        for (int i = 0; i < options.length; i++) {
            labels[i] = UiLabels.qualityLabel(requireContext(), options[i]);
            if (options[i].equals(current)) checked = i;
        }

        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.choose_quality_pref_title)
                .setSingleChoiceItems(
                        labels,
                        checked,
                        (d, index) -> {
                            playbackPrefs.setPreferredQuality(options[index]);
                            updateModeQualityButtons();
                            d.dismiss();
                        })
                .setNegativeButton(android.R.string.cancel, (d, w) -> d.dismiss())
                .show();
    }

    private void updateStatusButton() {
        if (binding == null) return;
        if (currentBookmark == null) {
            binding.buttonStatus.setText(R.string.add_to_bookmarks);
            binding.buttonStatus.setIconResource(R.drawable.ic_bookmark_border);
        } else {
            binding.buttonStatus.setText(
                    UiLabels.statusLabel(requireContext(), currentBookmark.status));
            binding.buttonStatus.setIconResource(R.drawable.ic_nav_bookmarks);
        }
    }

    private void showBookmarkStatusDialog() {
        List<String> labels = new ArrayList<>();
        int checked = -1;
        for (int i = 0; i < BookmarkStatus.ALL.length; i++) {
            String s = BookmarkStatus.ALL[i];
            labels.add(UiLabels.statusLabel(requireContext(), s));
            if (currentBookmark != null && s.equals(currentBookmark.status)) {
                checked = i;
            }
        }

        MaterialAlertDialogBuilder builder =
                new MaterialAlertDialogBuilder(requireContext())
                        .setTitle(R.string.select_bookmark_status)
                        .setSingleChoiceItems(
                                labels.toArray(new String[0]),
                                checked,
                                (d, index) -> {
                                    saveBookmarkStatus(BookmarkStatus.ALL[index]);
                                    d.dismiss();
                                })
                        .setNegativeButton(android.R.string.cancel, (d, w) -> d.dismiss());

        if (currentBookmark != null) {
            builder.setNeutralButton(
                    R.string.remove_from_bookmarks,
                    (d, w) -> {
                        final String key = groupKey;
                        AppDatabase.executor().execute(() -> kodikDao.deleteBookmark(key));
                        Toast.makeText(
                                        requireContext(),
                                        R.string.bookmark_removed,
                                        Toast.LENGTH_SHORT)
                                .show();
                    });
        }
        builder.show();
    }

    private void saveBookmarkStatus(String status) {
        final BookmarkEntity entity = buildBookmarkEntity(currentGroup, status);
        if (currentBookmark != null) {
            entity.preferredTranslationId = currentBookmark.preferredTranslationId;
            entity.preferredTranslationTitle = currentBookmark.preferredTranslationTitle;
            entity.preferredVariantId = currentBookmark.preferredVariantId;
            entity.preferredVariantLink = currentBookmark.preferredVariantLink;
        } else if (currentHistory != null) {
            entity.preferredTranslationId = currentHistory.translationId;
            entity.preferredTranslationTitle = currentHistory.translationTitle;
            entity.preferredVariantId = currentHistory.variantId;
            entity.preferredVariantLink = currentHistory.variantLink;
        }
        AppDatabase.executor().execute(() -> kodikDao.upsertBookmark(entity));
        Toast.makeText(requireContext(), R.string.bookmark_added, Toast.LENGTH_SHORT).show();
    }

    private BookmarkEntity buildBookmarkEntity(GroupedSearchItem group, String status) {
        BookmarkEntity b = new BookmarkEntity();
        b.groupKey = groupKey;
        b.status = status;
        b.updatedAt = System.currentTimeMillis();

        if (group != null && group.getPrimaryResult() != null) {
            SearchResultModel.Results p = group.getPrimaryResult();
            SearchResultModel.Results.MaterialData md = group.getBestMaterialData();
            b.title = !TextUtils.isEmpty(p.getTitle()) ? p.getTitle() : argTitle;
            b.titleOrig = !TextUtils.isEmpty(p.getTitleOrig()) ? p.getTitleOrig() : argTitleOrig;
            b.otherTitle = p.getOtherTitle();
            b.year = p.getYear() > 0 ? p.getYear() : argYear;
            b.type = !TextUtils.isEmpty(p.getType()) ? p.getType() : argType;
            b.posterUrl = !TextUtils.isEmpty(group.getPosterUrl()) ? group.getPosterUrl() : argPoster;
            b.episodesCount = p.getEpisodesCount();
            b.lastSeason = p.getLastSeason();
            b.shikimoriId = !TextUtils.isEmpty(p.getShikimoriId()) ? p.getShikimoriId() : argShikiId;
            b.kinopoiskId = !TextUtils.isEmpty(p.getKinopoiskId()) ? p.getKinopoiskId() : argKpId;
            b.imdbId = !TextUtils.isEmpty(p.getImdbId()) ? p.getImdbId() : argImdbId;

            if (md != null) {
                b.description =
                        !TextUtils.isEmpty(md.getAnimeDescription())
                                ? md.getAnimeDescription()
                                : md.getDescription();
                b.genres = extractJoinedGenres(md);
                b.studios =
                        md.getAnimeStudios() != null && !md.getAnimeStudios().isEmpty()
                                ? TextUtils.join(", ", md.getAnimeStudios())
                                : null;
                b.animeKind = md.getAnimeKind();
                b.statusText =
                        !TextUtils.isEmpty(md.getAnimeStatus())
                                ? md.getAnimeStatus()
                                : md.getAllStatus();
                b.duration = md.getDuration();
                b.minimalAge = md.getMinimalAge();
                b.ratingMpaa = md.getRatingMpaa();
                b.shikimoriRating = md.getShikimoriRating();
                b.kinopoiskRating = md.getKinopoiskRating();
                b.imdbRating = md.getImdbRating();
            }
        } else if (currentBookmark != null) {
            b.title = currentBookmark.title;
            b.titleOrig = currentBookmark.titleOrig;
            b.otherTitle = currentBookmark.otherTitle;
            b.year = currentBookmark.year;
            b.type = currentBookmark.type;
            b.posterUrl = currentBookmark.posterUrl;
            b.episodesCount = currentBookmark.episodesCount;
            b.lastSeason = currentBookmark.lastSeason;
            b.shikimoriId = currentBookmark.shikimoriId;
            b.kinopoiskId = currentBookmark.kinopoiskId;
            b.imdbId = currentBookmark.imdbId;
            b.description = currentBookmark.description;
            b.genres = currentBookmark.genres;
            b.studios = currentBookmark.studios;
            b.animeKind = currentBookmark.animeKind;
            b.statusText = currentBookmark.statusText;
            b.duration = currentBookmark.duration;
            b.minimalAge = currentBookmark.minimalAge;
            b.ratingMpaa = currentBookmark.ratingMpaa;
            b.shikimoriRating = currentBookmark.shikimoriRating;
            b.kinopoiskRating = currentBookmark.kinopoiskRating;
            b.imdbRating = currentBookmark.imdbRating;
        } else {
            b.title = argTitle;
            b.titleOrig = argTitleOrig;
            b.year = argYear;
            b.type = argType;
            b.posterUrl = argPoster;
            b.shikimoriId = argShikiId;
            b.kinopoiskId = argKpId;
            b.imdbId = argImdbId;
        }
        return b;
    }

    private void updateContinueButton() {
        if (binding == null) return;
        if (currentHistory == null || currentGroup == null) {
            binding.buttonContinue.setVisibility(View.GONE);
            return;
        }

        SearchResultModel.Results variant = findBestVariantForHistory();
        if (variant == null) {
            binding.buttonContinue.setVisibility(View.GONE);
            return;
        }

        String trName =
                variant.getTranslation() != null
                                && !TextUtils.isEmpty(variant.getTranslation().getTitle())
                        ? variant.getTranslation().getTitle()
                        : getString(R.string.unknown_translation);

        SearchItem item = SearchItem.fromResult(variant);
        if (!item.getIsSerial() || item.getEpisodes() == null || item.getEpisodes().isEmpty()) {
            binding.buttonContinue.setVisibility(View.VISIBLE);
            binding.buttonContinue.setText(getString(R.string.continue_movie_btn, trName));
            binding.buttonContinue.setOnClickListener(
                    v -> {
                        rememberActiveVariant(variant);
                        viewModel.setCurrentSearchItem(item);
                        viewModel.setCurrentEpisodeItem(null);
                        showProgressDialog();
                        viewModel.loadVideos(item.getUrl());
                    });
            return;
        }

        List<EpisodeItem> episodes = item.getEpisodes();
        int lastSeason = currentHistory.season;
        int lastEpisode = currentHistory.episode;
        EpisodeProgressEntity prog = episodeProgressMap.get(lastSeason + "_" + lastEpisode);
        boolean lastWatched = (prog != null && prog.watched) || currentHistory.watched;

        int matchedIdx = -1;
        for (int i = 0; i < episodes.size(); i++) {
            EpisodeItem ep = episodes.get(i);
            if (ep.getSeason() == lastSeason && ep.getEpisode() == lastEpisode) {
                matchedIdx = i;
                break;
            }
        }

        EpisodeItem targetEpisode;
        boolean isRewatch = false;
        if (matchedIdx == -1) {
            targetEpisode = episodes.get(0);
        } else if (lastWatched) {
            if (matchedIdx + 1 < episodes.size()) {
                targetEpisode = episodes.get(matchedIdx + 1);
            } else {
                targetEpisode = episodes.get(matchedIdx);
                isRewatch = true;
            }
        } else {
            targetEpisode = episodes.get(matchedIdx);
        }

        boolean multiSeason = hasMultipleSeasons(episodes);
        String btnText;
        if (isRewatch) {
            btnText = getString(R.string.rewatch_episode_btn, targetEpisode.getEpisode(), trName);
        } else if (multiSeason) {
            btnText =
                    getString(
                            R.string.continue_season_episode_btn,
                            targetEpisode.getSeason(),
                            targetEpisode.getEpisode(),
                            trName);
        } else {
            btnText = getString(R.string.continue_episode_btn, targetEpisode.getEpisode(), trName);
        }

        binding.buttonContinue.setVisibility(View.VISIBLE);
        binding.buttonContinue.setText(btnText);
        binding.buttonContinue.setOnClickListener(
                v -> {
                    rememberActiveVariant(variant);
                    viewModel.setCurrentSearchItem(item);
                    viewModel.setCurrentEpisodeItem(targetEpisode);
                    showProgressDialog();
                    viewModel.loadVideos(targetEpisode.getEpisodeUrl());
                });
    }

    private boolean hasMultipleSeasons(List<EpisodeItem> episodes) {
        if (episodes.size() <= 1) return false;
        int first = episodes.get(0).getSeason();
        for (EpisodeItem ep : episodes) {
            if (ep.getSeason() != first) return true;
        }
        return false;
    }

    private SearchResultModel.Results findBestVariantForHistory() {
        if (currentGroup == null || currentGroup.getVariants() == null) return null;
        int trId = getPreferredTranslationId();
        String trTitle = getPreferredTranslationTitle();
        String varId = getPreferredVariantId();
        String varLink = getPreferredVariantLink();

        for (SearchResultModel.Results r : currentGroup.getVariants()) {
            if (!TextUtils.isEmpty(varId) && varId.equals(r.getId())) return r;
        }
        for (SearchResultModel.Results r : currentGroup.getVariants()) {
            if (!TextUtils.isEmpty(varLink) && varLink.equals(r.getLink())) return r;
        }
        for (SearchResultModel.Results r : currentGroup.getVariants()) {
            if (trId > 0 && r.getTranslation() != null && r.getTranslation().getId() == trId) {
                return r;
            }
        }
        for (SearchResultModel.Results r : currentGroup.getVariants()) {
            if (!TextUtils.isEmpty(trTitle)
                    && r.getTranslation() != null
                    && trTitle.equalsIgnoreCase(r.getTranslation().getTitle())) {
                return r;
            }
        }
        return currentGroup.getPrimaryResult();
    }

    private void rememberActiveVariant(SearchResultModel.Results result) {
        activeVariantId = result.getId();
        activeVariantLink = result.getLink();
        if (result.getTranslation() != null) {
            activeTranslationId = result.getTranslation().getId();
            activeTranslationTitle = result.getTranslation().getTitle();
        } else {
            activeTranslationId = 0;
            activeTranslationTitle = null;
        }
        if (currentBookmark != null) {
            final String key = groupKey;
            final int tId = activeTranslationId;
            final String tTitle = activeTranslationTitle;
            final String vId = activeVariantId;
            final String vLink = activeVariantLink;
            AppDatabase.executor()
                    .execute(
                            () ->
                                    kodikDao.updatePreferredTranslation(
                                            key,
                                            tId,
                                            tTitle,
                                            vId,
                                            vLink,
                                            System.currentTimeMillis()));
        }
    }

    @Override
    public void onTranslationSelected(SearchResultModel.Results result) {
        rememberActiveVariant(result);
        SearchItem item = SearchItem.fromResult(result);
        viewModel.setCurrentSearchItem(item);

        if (item.getIsSerial()) {
            if (item.getEpisodes() == null || item.getEpisodes().isEmpty()) {
                Toast.makeText(requireContext(), R.string.not_found_hint, Toast.LENGTH_LONG).show();
                return;
            }
            EpisodesBottomSheetFragment dialog =
                    EpisodesBottomSheetFragment.newInstance(
                            item.getEpisodes(), item.getTitle(), groupKey);
            dialog.show(getParentFragmentManager(), EpisodesBottomSheetFragment.TAG);
        } else {
            viewModel.setCurrentEpisodeItem(null);
            showProgressDialog();
            viewModel.loadVideos(item.getUrl());
        }
    }

    @Override
    public void onFavoriteToggled(SearchResultModel.Results result) {
        favoritePrefs.toggle(result.getTranslation());
        applyTranslationFilters();
    }

    private void handleMultiEpisodesSelected(List<EpisodeItem> selected) {
        DownloaderMode current = playbackPrefs.getDownloaderMode();
        if (current == DownloaderMode.IDM
                || current == DownloaderMode.COPY
                || current == DownloaderMode.SHARE) {
            activeBatchModeName = current.name();
            viewModel.loadVideos(selected);
            return;
        }

        DownloaderMode[] batchModes =
                new DownloaderMode[] {DownloaderMode.IDM, DownloaderMode.COPY, DownloaderMode.SHARE};
        String[] labels =
                new String[] {
                    UiLabels.modeFullLabel(requireContext(), DownloaderMode.IDM),
                    UiLabels.modeFullLabel(requireContext(), DownloaderMode.COPY),
                    UiLabels.modeFullLabel(requireContext(), DownloaderMode.SHARE)
                };
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.choose_batch_mode_title)
                .setItems(
                        labels,
                        (d, which) -> {
                            activeBatchModeName = batchModes[which].name();
                            viewModel.loadVideos(selected);
                        })
                .setNegativeButton(android.R.string.cancel, (d, w) -> d.dismiss())
                .show();
    }

    private void showSingleQualityChooser(Map<String, String> videoMap) {
        String[] qualities = videoMap.keySet().toArray(new String[0]);
        DialogQualityChooserBinding dBinding =
                DialogQualityChooserBinding.inflate(getLayoutInflater());

        int[] radioIds = new int[qualities.length];
        for (int i = 0; i < qualities.length; i++) {
            RadioButton rb = new RadioButton(requireContext());
            int id = View.generateViewId();
            rb.setId(id);
            radioIds[i] = id;
            rb.setText(getString(R.string.quality_label_p, qualities[i]));
            dBinding.qualityRadioGroup.addView(rb);
        }
        dBinding.qualityRadioGroup.check(radioIds[0]);

        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.quality_choser_title)
                .setView(dBinding.getRoot())
                .setNegativeButton(android.R.string.cancel, (d, w) -> d.dismiss())
                .setPositiveButton(
                        android.R.string.ok,
                        (d, w) -> {
                            int checkedId = dBinding.qualityRadioGroup.getCheckedRadioButtonId();
                            String picked = qualities[0];
                            for (int i = 0; i < radioIds.length; i++) {
                                if (radioIds[i] == checkedId) {
                                    picked = qualities[i];
                                    break;
                                }
                            }
                            if (dBinding.checkboxRemember.isChecked()) {
                                playbackPrefs.setPreferredQuality(picked);
                                updateModeQualityButtons();
                            }
                            String url = videoMap.get(picked);
                            if (!TextUtils.isEmpty(url)) {
                                launchSingleVideo(url);
                            }
                        })
                .show();
    }

    private void handleBatchVideosLoaded(Map<EpisodeItem, Map<String, String>> episodesVideo) {
        Map<String, String> union = KodikVideosService.createDescendingQualityMap();
        for (Map<String, String> vm : episodesVideo.values()) {
            if (vm != null) {
                for (Map.Entry<String, String> entry : vm.entrySet()) {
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

        String pref = playbackPrefs.getPreferredQuality();
        QualitySelector.Selection resolved = QualitySelector.resolve(union, pref);
        if (resolved != null) {
            dispatchBatchDownload(episodesVideo, resolved.quality);
            return;
        }

        String[] qualities = union.keySet().toArray(new String[0]);
        DialogQualityChooserBinding dBinding =
                DialogQualityChooserBinding.inflate(getLayoutInflater());
        int[] radioIds = new int[qualities.length];
        for (int i = 0; i < qualities.length; i++) {
            RadioButton rb = new RadioButton(requireContext());
            int id = View.generateViewId();
            rb.setId(id);
            radioIds[i] = id;
            rb.setText(getString(R.string.quality_label_p, qualities[i]));
            dBinding.qualityRadioGroup.addView(rb);
        }
        dBinding.qualityRadioGroup.check(radioIds[0]);

        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.quality_choser_title)
                .setView(dBinding.getRoot())
                .setNegativeButton(android.R.string.cancel, (d, w) -> d.dismiss())
                .setPositiveButton(
                        android.R.string.ok,
                        (d, w) -> {
                            int checkedId = dBinding.qualityRadioGroup.getCheckedRadioButtonId();
                            String picked = qualities[0];
                            for (int i = 0; i < radioIds.length; i++) {
                                if (radioIds[i] == checkedId) {
                                    picked = qualities[i];
                                    break;
                                }
                            }
                            if (dBinding.checkboxRemember.isChecked()) {
                                playbackPrefs.setPreferredQuality(picked);
                                updateModeQualityButtons();
                            }
                            dispatchBatchDownload(episodesVideo, picked);
                        })
                .show();
    }

    private void launchSingleVideo(String url) {
        SearchItem item = viewModel.getCurrentSearchItem();
        EpisodeItem ep = viewModel.getCurrentEpisodeItem();
        String title = item != null ? item.getTitle() : argTitle;
        String trTitle = item != null ? item.getTranslationTitle() : activeTranslationTitle;
        boolean isSerial = item != null && item.getIsSerial();
        DownloaderMode mode = playbackPrefs.getDownloaderMode();

        String fileName =
                FileNameUtils.buildEpisodeFileName(
                        requireContext(), title, trTitle, isSerial, ep);
        recordLaunchHistory(isSerial, ep, mode);
        DownloadFile.download(requireContext(), mode, url, fileName, false);
    }

    private void dispatchBatchDownload(
            Map<EpisodeItem, Map<String, String>> allVideos, String selectedQuality) {
        SearchItem item = viewModel.getCurrentSearchItem();
        String title = item != null ? item.getTitle() : argTitle;
        String trTitle = item != null ? item.getTranslationTitle() : activeTranslationTitle;
        boolean isSerial = item != null && item.getIsSerial();

        DownloaderMode mode = playbackPrefs.getDownloaderMode();
        if (!TextUtils.isEmpty(activeBatchModeName)) {
            try {
                mode = DownloaderMode.valueOf(activeBatchModeName);
            } catch (IllegalArgumentException ignored) {
            }
        }

        Map<String, String> urlAndFileNames = new LinkedHashMap<>();
        List<String> allUrls = new ArrayList<>();
        List<EpisodeItem> launchedEpisodes = new ArrayList<>();
        int fallbackCount = 0;
        int skippedCount = 0;

        for (Map.Entry<EpisodeItem, Map<String, String>> entry : allVideos.entrySet()) {
            EpisodeItem ep = entry.getKey();
            Map<String, String> videoMap = entry.getValue();
            if (videoMap == null || videoMap.isEmpty()) {
                skippedCount++;
                continue;
            }
            QualitySelector.Selection sel = QualitySelector.resolve(videoMap, selectedQuality);
            if (sel == null || TextUtils.isEmpty(sel.url)) {
                skippedCount++;
                continue;
            }
            if (!selectedQuality.equals(sel.quality)) {
                fallbackCount++;
            }

            String fileName =
                    FileNameUtils.buildEpisodeFileName(
                            requireContext(), title, trTitle, isSerial, ep);
            urlAndFileNames.put(sel.url, fileName);
            allUrls.add(sel.url);
            launchedEpisodes.add(ep);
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

        recordBatchHistory(launchedEpisodes, mode);

        if (mode == DownloaderMode.IDM) {
            IDMUtil.downloadFiles(requireActivity(), urlAndFileNames, true, true);
        } else if (mode == DownloaderMode.COPY) {
            String joined = TextUtils.join("\n", allUrls);
            String msg =
                    getResources()
                            .getQuantityString(
                                    R.plurals.links_copied, allUrls.size(), allUrls.size());
            DownloadFile.copyToClipboard(requireContext(), joined, msg);
        } else if (mode == DownloaderMode.SHARE) {
            String joined = TextUtils.join("\n", allUrls);
            DownloadFile.shareText(requireContext(), title, joined);
        }
    }

    private void recordLaunchHistory(boolean isSerial, EpisodeItem ep, DownloaderMode mode) {
        final WatchHistoryEntity history = buildBaseHistory(isSerial, mode);
        if (isSerial && ep != null) {
            history.season = ep.getSeason();
            history.episode = ep.getEpisode();
        }
        final Context appCtx = requireContext().getApplicationContext();
        final String key = groupKey;
        AppDatabase.executor()
                .execute(
                        () -> {
                            KodikDao dao = AppDatabase.getInstance(appCtx).kodikDao();
                            long now = System.currentTimeMillis();
                            if (isSerial && ep != null) {
                                EpisodeProgressEntity cur =
                                        dao.getEpisodeProgressSync(
                                                key, ep.getSeason(), ep.getEpisode());
                                if (cur == null) {
                                    cur =
                                            new EpisodeProgressEntity(
                                                    key,
                                                    ep.getSeason(),
                                                    ep.getEpisode(),
                                                    true,
                                                    false,
                                                    mode.name(),
                                                    now);
                                } else {
                                    cur.launched = true;
                                    cur.actionMode = mode.name();
                                    cur.updatedAt = now;
                                }
                                dao.upsertEpisodeProgress(cur);
                                history.watched = cur.watched;
                            }
                            dao.upsertHistory(history);
                        });
    }

    private void recordBatchHistory(List<EpisodeItem> episodes, DownloaderMode mode) {
        if (episodes.isEmpty()) return;
        final EpisodeItem last = episodes.get(episodes.size() - 1);
        final WatchHistoryEntity history = buildBaseHistory(true, mode);
        history.season = last.getSeason();
        history.episode = last.getEpisode();

        final Context appCtx = requireContext().getApplicationContext();
        final String key = groupKey;
        final List<EpisodeItem> snapshot = new ArrayList<>(episodes);
        AppDatabase.executor()
                .execute(
                        () -> {
                            KodikDao dao = AppDatabase.getInstance(appCtx).kodikDao();
                            long now = System.currentTimeMillis();
                            List<EpisodeProgressEntity> batch = new ArrayList<>(snapshot.size());
                            for (EpisodeItem ep : snapshot) {
                                EpisodeProgressEntity cur =
                                        dao.getEpisodeProgressSync(
                                                key, ep.getSeason(), ep.getEpisode());
                                if (cur == null) {
                                    batch.add(
                                            new EpisodeProgressEntity(
                                                    key,
                                                    ep.getSeason(),
                                                    ep.getEpisode(),
                                                    true,
                                                    false,
                                                    mode.name(),
                                                    now));
                                } else {
                                    cur.launched = true;
                                    cur.actionMode = mode.name();
                                    cur.updatedAt = now;
                                    batch.add(cur);
                                }
                            }
                            dao.upsertEpisodeProgressList(batch);
                            dao.upsertHistory(history);
                        });
    }

    private WatchHistoryEntity buildBaseHistory(boolean isSerial, DownloaderMode mode) {
        WatchHistoryEntity h = new WatchHistoryEntity();
        h.groupKey = groupKey;
        h.isSerial = isSerial;
        h.actionMode = mode.name();
        h.watchedAt = System.currentTimeMillis();
        h.translationId = activeTranslationId;
        h.translationTitle = activeTranslationTitle;
        h.variantId = activeVariantId;
        h.variantLink = activeVariantLink;

        if (currentGroup != null && currentGroup.getPrimaryResult() != null) {
            SearchResultModel.Results p = currentGroup.getPrimaryResult();
            h.title = !TextUtils.isEmpty(p.getTitle()) ? p.getTitle() : argTitle;
            h.titleOrig = !TextUtils.isEmpty(p.getTitleOrig()) ? p.getTitleOrig() : argTitleOrig;
            h.year = p.getYear() > 0 ? p.getYear() : argYear;
            h.type = !TextUtils.isEmpty(p.getType()) ? p.getType() : argType;
            h.posterUrl =
                    !TextUtils.isEmpty(currentGroup.getPosterUrl())
                            ? currentGroup.getPosterUrl()
                            : argPoster;
            h.episodesCount = p.getEpisodesCount();
            h.shikimoriId =
                    !TextUtils.isEmpty(p.getShikimoriId()) ? p.getShikimoriId() : argShikiId;
            h.kinopoiskId =
                    !TextUtils.isEmpty(p.getKinopoiskId()) ? p.getKinopoiskId() : argKpId;
            h.imdbId = !TextUtils.isEmpty(p.getImdbId()) ? p.getImdbId() : argImdbId;
        } else {
            h.title = argTitle;
            h.titleOrig = argTitleOrig;
            h.year = argYear;
            h.type = argType;
            h.posterUrl = argPoster;
            h.shikimoriId = argShikiId;
            h.kinopoiskId = argKpId;
            h.imdbId = argImdbId;
        }
        return h;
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
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putBoolean(STATE_DESC_EXPANDED, descriptionExpanded);
        outState.putString(STATE_BATCH_MODE, activeBatchModeName);
        outState.putString(STATE_VARIANT_ID, activeVariantId);
        outState.putString(STATE_VARIANT_LINK, activeVariantLink);
        outState.putInt(STATE_TR_ID, activeTranslationId);
        outState.putString(STATE_TR_TITLE, activeTranslationTitle);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        if (refreshCall != null) {
            refreshCall.cancel();
            refreshCall = null;
        }
        hideProgressDialog();
        dismissBatchProgressDialog();
        binding = null;
        translationsAdapter = null;
        progressDialog = null;
    }
}
