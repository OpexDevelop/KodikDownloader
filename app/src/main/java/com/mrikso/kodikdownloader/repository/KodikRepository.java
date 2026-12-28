package com.mrikso.kodikdownloader.repository;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.mrikso.kodikdownloader.api.ApiClient;
import com.mrikso.kodikdownloader.model.SearchResultModel;
import com.mrikso.kodikdownloader.service.KodikService;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class KodikRepository {
    public final String KODIK_TOKEN = "4492ae176f94d3103750b9443139fdc5";
    private static final int PAGE_LIMIT = 100;
    private static final int MAX_PAGES = 10;

    private static KodikService myInterface;
    private final MutableLiveData<SearchResultModel> listOfMovies = new MutableLiveData<>();

    private Call<SearchResultModel> activeCall;
    private int currentRequestId = 0;

    private static KodikRepository newsRepository;

    public static KodikRepository getInstance() {
        if (newsRepository == null) {
            newsRepository = new KodikRepository();
        }
        return newsRepository;
    }

    public KodikRepository() {
        myInterface = ApiClient.getInstance().getKodikService();
    }

    public LiveData<SearchResultModel> getResults() {
        return listOfMovies;
    }

    public void getSearchByTitle(String name) {
        startPagedSearch(myInterface.searchByTitle(KODIK_TOKEN, name, PAGE_LIMIT));
    }

    public void getSearchByIMDbId(String id) {
        startPagedSearch(myInterface.searchByIMDbId(KODIK_TOKEN, id, PAGE_LIMIT));
    }

    public void getSearchByKinopoiskId(String id) {
        startPagedSearch(myInterface.searchByKinopoiskId(KODIK_TOKEN, id, PAGE_LIMIT));
    }

    public void getSearchByShikimoriId(String id) {
        startPagedSearch(myInterface.searchByShikimoriId(KODIK_TOKEN, id, PAGE_LIMIT));
    }

    private void startPagedSearch(Call<SearchResultModel> firstCall) {
        if (activeCall != null) {
            activeCall.cancel();
        }
        int requestId = ++currentRequestId;
        List<SearchResultModel.Results> accumulated = new ArrayList<>();
        Set<String> seenIds = new HashSet<>();
        fetchPage(firstCall, requestId, accumulated, seenIds, 1, 0, null);
    }

    private void fetchPage(
            Call<SearchResultModel> call,
            int requestId,
            List<SearchResultModel.Results> accumulated,
            Set<String> seenIds,
            int pageNumber,
            int lastKnownTotal,
            String lastTime) {
        activeCall = call;
        call.enqueue(
                new Callback<SearchResultModel>() {
                    @Override
                    public void onResponse(
                            @NonNull Call<SearchResultModel> call,
                            @NonNull Response<SearchResultModel> response) {
                        if (requestId != currentRequestId) {
                            return;
                        }
                        SearchResultModel body = response.body();
                        if (!response.isSuccessful() || body == null) {
                            publishResult(accumulated, lastKnownTotal, lastTime, null);
                            return;
                        }

                        boolean addedAny = false;
                        if (body.getResults() != null) {
                            for (SearchResultModel.Results r : body.getResults()) {
                                if (r == null) continue;
                                if (r.getId() == null || seenIds.add(r.getId())) {
                                    accumulated.add(r);
                                    addedAny = true;
                                }
                            }
                        }

                        int total = Math.max(lastKnownTotal, body.getTotal());
                        String time = body.getTime() != null ? body.getTime() : lastTime;
                        String nextPage = body.getNextPage();

                        if (addedAny
                                && nextPage != null
                                && !nextPage.isEmpty()
                                && pageNumber < MAX_PAGES) {
                            if (nextPage.startsWith("//")) {
                                nextPage = "https:" + nextPage;
                            }
                            fetchPage(
                                    myInterface.searchNextPage(nextPage),
                                    requestId,
                                    accumulated,
                                    seenIds,
                                    pageNumber + 1,
                                    total,
                                    time);
                        } else {
                            publishResult(accumulated, total, time, addedAny ? nextPage : null);
                        }
                    }

                    @Override
                    public void onFailure(
                            @NonNull Call<SearchResultModel> call, @NonNull Throwable t) {
                        if (call.isCanceled() || requestId != currentRequestId) {
                            return;
                        }
                        t.printStackTrace();
                        publishResult(accumulated, lastKnownTotal, lastTime, null);
                    }
                });
    }

    private void publishResult(
            List<SearchResultModel.Results> accumulated,
            int total,
            String time,
            String remainingNextPage) {
        activeCall = null;
        if (accumulated.isEmpty()) {
            listOfMovies.postValue(null);
            return;
        }
        SearchResultModel merged = new SearchResultModel();
        merged.setResults(accumulated);
        merged.setTotal(Math.max(total, accumulated.size()));
        merged.setTime(time);
        merged.setNextPage(remainingNextPage);
        listOfMovies.postValue(merged);
    }
}
