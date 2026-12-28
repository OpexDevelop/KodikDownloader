package com.mrikso.kodikdownloader.viewmodel;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.mrikso.kodikdownloader.model.BatchProgress;
import com.mrikso.kodikdownloader.model.EpisodeItem;
import com.mrikso.kodikdownloader.model.GroupedSearchItem;
import com.mrikso.kodikdownloader.model.SearchItem;
import com.mrikso.kodikdownloader.model.SearchResultModel;
import com.mrikso.kodikdownloader.repository.KodikRepository;
import com.mrikso.kodikdownloader.service.KodikVideosService;
import com.mrikso.kodikdownloader.utils.SearchResultGrouper;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

public class MainFragmentViewModel extends ViewModel {
    private final KodikRepository kodikRepository;
    private final KodikVideosService kodikVideosService;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final LiveData<SearchResultModel> searchResults;
    private final Map<String, GroupedSearchItem> groupedItemsByKey = new LinkedHashMap<>();
    private List<GroupedSearchItem> currentGroups = Collections.emptyList();

    private final MutableLiveData<Map<String, String>> mapOfVideoLinks = new MutableLiveData<>();
    private final MutableLiveData<Map<EpisodeItem, Map<String, String>>> mapOfAllVideoLinks =
            new MutableLiveData<>();
    private final MutableLiveData<BatchProgress> batchProgress = new MutableLiveData<>();

    private volatile AtomicBoolean currentBatchCancel;
    private SearchItem currentSearchItem;
    private EpisodeItem currentEpisodeItem;
    private int searchSeq = 0;
    private int lastShownSearchSeq = 0;

    public MainFragmentViewModel() {
        kodikRepository = new KodikRepository();
        kodikVideosService = KodikVideosService.getInstance();
        searchResults = kodikRepository.getResults();
    }

    public void startSearch(String name, int mode) {
        searchSeq++;
        switch (mode) {
            case 0:
                kodikRepository.getSearchByTitle(name);
                break;
            case 1:
                kodikRepository.getSearchByShikimoriId(name);
                break;
            case 2:
                kodikRepository.getSearchByKinopoiskId(name);
                break;
            case 3:
                kodikRepository.getSearchByIMDbId(name);
                break;
        }
    }

    public boolean consumeSearchToast() {
        if (lastShownSearchSeq != searchSeq) {
            lastShownSearchSeq = searchSeq;
            return true;
        }
        return false;
    }

    public LiveData<SearchResultModel> getSearchResults() {
        return searchResults;
    }

    public List<GroupedSearchItem> groupSearchResults(SearchResultModel model) {
        groupedItemsByKey.clear();
        if (model == null || model.getResults() == null) {
            currentGroups = Collections.emptyList();
            return currentGroups;
        }
        List<GroupedSearchItem> groups = SearchResultGrouper.group(model.getResults());
        for (GroupedSearchItem group : groups) {
            groupedItemsByKey.put(group.getKey(), group);
        }
        currentGroups = new ArrayList<>(groups);
        return groups;
    }

    public List<GroupedSearchItem> getCurrentGroups() {
        return currentGroups;
    }

    public GroupedSearchItem getGroupedItem(String key) {
        return key != null ? groupedItemsByKey.get(key) : null;
    }

    public SearchItem getCurrentSearchItem() {
        return currentSearchItem;
    }

    public void setCurrentSearchItem(SearchItem item) {
        this.currentSearchItem = item;
    }

    public EpisodeItem getCurrentEpisodeItem() {
        return currentEpisodeItem;
    }

    public void setCurrentEpisodeItem(EpisodeItem item) {
        this.currentEpisodeItem = item;
    }

    public void loadVideos(String url) {
        executor.execute(() -> mapOfVideoLinks.postValue(kodikVideosService.getVideosMap(url)));
    }

    public void loadVideos(List<EpisodeItem> episodes) {
        if (episodes == null || episodes.isEmpty()) {
            return;
        }
        cancelBatchLoad();
        final AtomicBoolean cancelToken = new AtomicBoolean(false);
        currentBatchCancel = cancelToken;
        final List<EpisodeItem> snapshot = new ArrayList<>(episodes);
        final int total = snapshot.size();

        batchProgress.postValue(new BatchProgress(0, total, true, false));
        executor.execute(
                () -> {
                    Map<EpisodeItem, Map<String, String>> result = new LinkedHashMap<>(total);
                    for (int i = 0; i < total; i++) {
                        if (cancelToken.get() || Thread.currentThread().isInterrupted()) {
                            batchProgress.postValue(new BatchProgress(i, total, false, true));
                            return;
                        }
                        EpisodeItem ep = snapshot.get(i);
                        result.put(ep, kodikVideosService.getVideosMap(ep.getEpisodeUrl()));
                        batchProgress.postValue(new BatchProgress(i + 1, total, true, false));
                        if (i + 1 < total) {
                            try {
                                Thread.sleep(80);
                            } catch (InterruptedException e) {
                                batchProgress.postValue(
                                        new BatchProgress(i + 1, total, false, true));
                                return;
                            }
                        }
                    }
                    if (cancelToken.get()) {
                        batchProgress.postValue(new BatchProgress(total, total, false, true));
                        return;
                    }
                    batchProgress.postValue(new BatchProgress(total, total, false, false));
                    mapOfAllVideoLinks.postValue(result);
                });
    }

    public void cancelBatchLoad() {
        AtomicBoolean token = currentBatchCancel;
        if (token != null) {
            token.set(true);
        }
    }

    public LiveData<Map<String, String>> getVideosMap() {
        return mapOfVideoLinks;
    }

    public LiveData<Map<EpisodeItem, Map<String, String>>> getAllVideosMap() {
        return mapOfAllVideoLinks;
    }

    public LiveData<BatchProgress> getBatchProgress() {
        return batchProgress;
    }

    public void clearVideosMap() {
        mapOfVideoLinks.setValue(null);
    }

    public void clearAllVideosMap() {
        mapOfAllVideoLinks.setValue(null);
    }

    public void clearBatchProgress() {
        batchProgress.setValue(null);
    }

    @Override
    protected void onCleared() {
        super.onCleared();
        cancelBatchLoad();
        executor.shutdownNow();
    }
}
