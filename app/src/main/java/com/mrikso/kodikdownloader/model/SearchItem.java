package com.mrikso.kodikdownloader.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

public class SearchItem {
    private boolean isSerial;
    private String title;
    private String translationTitle;
    private int season;
    private String url;
    private List<EpisodeItem> episodes;

    public SearchItem(String title, String url) {
        this.title = title;
        this.url = url;
    }

    public static SearchItem fromResult(SearchResultModel.Results result) {
        SearchItem searchItem = new SearchItem(result.getTitle(), result.getLink());
        if (result.getTranslation() != null) {
            searchItem.setTranslationTitle(result.getTranslation().getTitle());
        }
        boolean isSerial = result.getType() != null && result.getType().contains("serial");
        searchItem.setIsSerial(isSerial);

        if (isSerial) {
            List<EpisodeItem> episodesList = new ArrayList<>();
            Map<Integer, SearchResultModel.Results.Season> seasonsMap = result.getSeasons();
            if (seasonsMap != null) {
                List<Map.Entry<Integer, SearchResultModel.Results.Season>> sortedSeasons =
                        new ArrayList<>(seasonsMap.entrySet());
                Collections.sort(sortedSeasons, (a, b) -> Integer.compare(a.getKey(), b.getKey()));

                for (Map.Entry<Integer, SearchResultModel.Results.Season> seasonEntry :
                        sortedSeasons) {
                    SearchResultModel.Results.Season seasonModel = seasonEntry.getValue();
                    if (seasonModel == null || seasonModel.getEpisodes() == null) continue;

                    List<Map.Entry<Integer, String>> sortedEpisodes =
                            new ArrayList<>(seasonModel.getEpisodes().entrySet());
                    Collections.sort(
                            sortedEpisodes, (a, b) -> Integer.compare(a.getKey(), b.getKey()));

                    for (Map.Entry<Integer, String> episodeEntry : sortedEpisodes) {
                        EpisodeItem episodeItem =
                                new EpisodeItem(seasonEntry.getKey(), seasonModel.getTitle());
                        episodeItem.setEpisode(episodeEntry.getKey());
                        episodeItem.setEpisodeUrl(episodeEntry.getValue());
                        episodesList.add(episodeItem);
                    }
                }
            }
            searchItem.setEpisodes(episodesList);
        }
        return searchItem;
    }

    public boolean getIsSerial() {
        return this.isSerial;
    }

    public void setIsSerial(boolean isSerial) {
        this.isSerial = isSerial;
    }

    public String getTitle() {
        return this.title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getTranslationTitle() {
        return this.translationTitle;
    }

    public void setTranslationTitle(String translationTitle) {
        this.translationTitle = translationTitle;
    }

    public List<EpisodeItem> getEpisodes() {
        return this.episodes;
    }

    public void setEpisodes(List<EpisodeItem> episodes) {
        this.episodes = episodes;
    }

    public String getUrl() {
        return this.url;
    }

    public void setUrl(String url) {
        this.url = url;
    }

    public int getSeason() {
        return this.season;
    }

    public void setSeason(int season) {
        this.season = season;
    }
}
