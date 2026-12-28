package com.mrikso.kodikdownloader.viewmodel;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.mrikso.kodikdownloader.model.EpisodeItem;
import com.mrikso.kodikdownloader.model.GroupedSearchItem;
import com.mrikso.kodikdownloader.model.SearchResultModel;
import com.mrikso.kodikdownloader.repository.KodikRepository;
import com.mrikso.kodikdownloader.service.KodikVideosService;
import com.mrikso.kodikdownloader.utils.SearchResultGrouper;

import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executors;

public class MainFragmentViewModel extends ViewModel {
    private final KodikRepository kodikRepository;
    private final KodikVideosService kodikVideosService;
    private final LiveData<SearchResultModel> searchResults;
    private final Map<String, GroupedSearchItem> groupedItemsByKey = new LinkedHashMap<>();
    private final MutableLiveData<Map<String, String>> mapOfVideoLinks = new MutableLiveData<>();
    private final MutableLiveData<Map<EpisodeItem, Map<String, String>>> mapOfAllVideoLinks =
            new MutableLiveData<>();

    public MainFragmentViewModel() {
        kodikRepository = new KodikRepository();
        kodikVideosService = new KodikVideosService();
        searchResults = kodikRepository.getResults();
    }

    public void startSearch(String name, int mode) {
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

    public LiveData<SearchResultModel> getSearchResults() {
        return searchResults;
    }

    public List<GroupedSearchItem> groupSearchResults(SearchResultModel model) {
        groupedItemsByKey.clear();
        if (model == null || model.getResults() == null) {
            return Collections.emptyList();
        }
        List<GroupedSearchItem> groups = SearchResultGrouper.group(model.getResults());
        for (GroupedSearchItem group : groups) {
            groupedItemsByKey.put(group.getKey(), group);
        }
        return groups;
    }

    public GroupedSearchItem getGroupedItem(String key) {
        return groupedItemsByKey.get(key);
    }

    public void loadVideos(String url) {
        Executors.newSingleThreadExecutor()
                .execute(() -> mapOfVideoLinks.postValue(kodikVideosService.getVideosMap(url)));
    }

    public void loadVideos(List<EpisodeItem> seasonEpisodes) {
        Executors.newSingleThreadExecutor()
                .execute(
                        () -> {
                            try {
                                mapOfAllVideoLinks.postValue(batchDownload(seasonEpisodes));
                            } catch (InterruptedException ie) {
                                ie.printStackTrace();
                            }
                        });
    }

    public LiveData<Map<String, String>> getVideosMap() {
        return mapOfVideoLinks;
    }

    public LiveData<Map<EpisodeItem, Map<String, String>>> getAllVideosMap() {
        return mapOfAllVideoLinks;
    }

    private Map<EpisodeItem, Map<String, String>> batchDownload(List<EpisodeItem> seasonEpisodes)
            throws InterruptedException {
        Map<EpisodeItem, Map<String, String>> episodesVideos = new HashMap<>(seasonEpisodes.size());
        for (EpisodeItem ep : seasonEpisodes) {
            episodesVideos.put(ep, kodikVideosService.getVideosMap(ep.getEpisodeUrl()));
            Thread.sleep(100);
        }
        return episodesVideos;
    }
}
