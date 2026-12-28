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
import java.util.regex.Pattern;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class KodikRepository {
    public final String KODIK_TOKEN = "4492ae176f94d3103750b9443139fdc5";
    private static final int PAGE_LIMIT = 100;
    private static final int MAX_PAGES = 10;

    private static final Pattern IMDB_ID_PATTERN =
            Pattern.compile("^tt\\d+$", Pattern.CASE_INSENSITIVE);
    private static final Pattern NUMERIC_ID_PATTERN = Pattern.compile("^\\d+$");

    private static final int STAGE_DIRECT = 0;
    private static final int STAGE_TITLE_AUTO = 1;
    private static final int STAGE_FALLBACK_IMDB = 2;
    private static final int STAGE_FALLBACK_SHIKI = 3;
    private static final int STAGE_FALLBACK_KP = 4;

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
        String trimmed = name != null ? name.trim() : "";
        SearchState state = new SearchState(++currentRequestId, trimmed, STAGE_TITLE_AUTO);
        startPagedSearch(myInterface.searchByTitle(KODIK_TOKEN, trimmed, PAGE_LIMIT), state);
    }

    public void getSearchByIMDbId(String id) {
        String trimmed = id != null ? id.trim() : "";
        SearchState state = new SearchState(++currentRequestId, trimmed, STAGE_DIRECT);
        startPagedSearch(myInterface.searchByIMDbId(KODIK_TOKEN, trimmed, PAGE_LIMIT), state);
    }

    public void getSearchByKinopoiskId(String id) {
        String trimmed = id != null ? id.trim() : "";
        SearchState state = new SearchState(++currentRequestId, trimmed, STAGE_DIRECT);
        startPagedSearch(myInterface.searchByKinopoiskId(KODIK_TOKEN, trimmed, PAGE_LIMIT), state);
    }

    public void getSearchByShikimoriId(String id) {
        String trimmed = id != null ? id.trim() : "";
        SearchState state = new SearchState(++currentRequestId, trimmed, STAGE_DIRECT);
        startPagedSearch(myInterface.searchByShikimoriId(KODIK_TOKEN, trimmed, PAGE_LIMIT), state);
    }

    private void startPagedSearch(Call<SearchResultModel> firstCall, SearchState state) {
        if (activeCall != null) {
            activeCall.cancel();
        }
        fetchPage(firstCall, state, 1);
    }

    private void fetchPage(Call<SearchResultModel> call, SearchState state, int pageNumber) {
        activeCall = call;
        call.enqueue(
                new Callback<SearchResultModel>() {
                    @Override
                    public void onResponse(
                            @NonNull Call<SearchResultModel> call,
                            @NonNull Response<SearchResultModel> response) {
                        if (state.requestId != currentRequestId) {
                            return;
                        }
                        SearchResultModel body = response.body();
                        if (!response.isSuccessful() || body == null) {
                            finishStage(state, null);
                            return;
                        }

                        boolean addedAny = false;
                        if (body.getResults() != null) {
                            for (SearchResultModel.Results r : body.getResults()) {
                                if (r == null) continue;
                                if (r.getId() == null || state.seenIds.add(r.getId())) {
                                    state.accumulated.add(r);
                                    addedAny = true;
                                }
                            }
                        }

                        state.lastKnownTotal = Math.max(state.lastKnownTotal, body.getTotal());
                        if (body.getTime() != null) {
                            state.lastTime = body.getTime();
                        }
                        String nextPage = body.getNextPage();

                        if (addedAny
                                && nextPage != null
                                && !nextPage.isEmpty()
                                && pageNumber < MAX_PAGES) {
                            if (nextPage.startsWith("//")) {
                                nextPage = "https:" + nextPage;
                            }
                            fetchPage(
                                    myInterface.searchNextPage(nextPage), state, pageNumber + 1);
                        } else {
                            finishStage(state, addedAny ? nextPage : null);
                        }
                    }

                    @Override
                    public void onFailure(
                            @NonNull Call<SearchResultModel> call, @NonNull Throwable t) {
                        if (call.isCanceled() || state.requestId != currentRequestId) {
                            return;
                        }
                        t.printStackTrace();
                        finishStage(state, null);
                    }
                });
    }

    private void finishStage(SearchState state, String remainingNextPage) {
        if (state.requestId != currentRequestId) {
            return;
        }

        if (state.stage == STAGE_TITLE_AUTO && state.accumulated.isEmpty()) {
            if (IMDB_ID_PATTERN.matcher(state.query).matches()) {
                state.stage = STAGE_FALLBACK_IMDB;
                state.beforeStageCount = 0;
                fetchPage(
                        myInterface.searchByIMDbId(KODIK_TOKEN, state.query, PAGE_LIMIT),
                        state,
                        1);
                return;
            }
            if (NUMERIC_ID_PATTERN.matcher(state.query).matches()) {
                state.stage = STAGE_FALLBACK_SHIKI;
                state.beforeStageCount = 0;
                fetchPage(
                        myInterface.searchByShikimoriId(KODIK_TOKEN, state.query, PAGE_LIMIT),
                        state,
                        1);
                return;
            }
        } else if (state.stage == STAGE_FALLBACK_SHIKI) {
            state.foundShiki = state.accumulated.size() > state.beforeStageCount;
            state.stage = STAGE_FALLBACK_KP;
            state.beforeStageCount = state.accumulated.size();
            fetchPage(
                    myInterface.searchByKinopoiskId(KODIK_TOKEN, state.query, PAGE_LIMIT),
                    state,
                    1);
            return;
        } else if (state.stage == STAGE_FALLBACK_KP) {
            state.foundKp = state.accumulated.size() > state.beforeStageCount;
            if (state.foundShiki && state.foundKp) {
                state.fallbackSource = "Shikimori / Kinopoisk ID";
            } else if (state.foundShiki) {
                state.fallbackSource = "Shikimori ID";
            } else if (state.foundKp) {
                state.fallbackSource = "Kinopoisk ID";
            }
        } else if (state.stage == STAGE_FALLBACK_IMDB && !state.accumulated.isEmpty()) {
            state.fallbackSource = "IMDb ID";
        }

        publishResult(state, remainingNextPage);
    }

    private void publishResult(SearchState state, String remainingNextPage) {
        activeCall = null;
        if (state.accumulated.isEmpty()) {
            listOfMovies.postValue(null);
            return;
        }
        SearchResultModel merged = new SearchResultModel();
        merged.setResults(state.accumulated);
        merged.setTotal(Math.max(state.lastKnownTotal, state.accumulated.size()));
        merged.setTime(state.lastTime);
        merged.setNextPage(remainingNextPage);
        merged.setFallbackSource(state.fallbackSource);
        listOfMovies.postValue(merged);
    }

    private static class SearchState {
        final int requestId;
        final String query;
        final List<SearchResultModel.Results> accumulated = new ArrayList<>();
        final Set<String> seenIds = new HashSet<>();

        int stage;
        int beforeStageCount = 0;
        int lastKnownTotal = 0;
        String lastTime;
        String fallbackSource;
        boolean foundShiki;
        boolean foundKp;

        SearchState(int requestId, String query, int stage) {
            this.requestId = requestId;
            this.query = query;
            this.stage = stage;
        }
    }
}
