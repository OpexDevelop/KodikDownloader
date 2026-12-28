package com.mrikso.kodikdownloader.model;

import com.google.gson.annotations.SerializedName;
import java.util.List;
import java.util.Map;

public class SearchResultModel {

    @SerializedName("time")
    private String time;

    @SerializedName("total")
    private int total;

    @SerializedName("next_page")
    private String nextPage;

    @SerializedName("results")
    private List<Results> results;

    private transient String fallbackSource;

    public String getTime() {
        return time;
    }

    public int getTotal() {
        return total;
    }

    public String getNextPage() {
        return nextPage;
    }

    public List<Results> getResults() {
        return results;
    }

    public String getFallbackSource() {
        return fallbackSource;
    }

    public void setTime(String time) {
        this.time = time;
    }

    public void setTotal(int total) {
        this.total = total;
    }

    public void setNextPage(String nextPage) {
        this.nextPage = nextPage;
    }

    public void setResults(List<Results> results) {
        this.results = results;
    }

    public void setFallbackSource(String fallbackSource) {
        this.fallbackSource = fallbackSource;
    }

    public static class Results {

        @SerializedName("id")
        private String id;

        @SerializedName("type")
        private String type;

        @SerializedName("link")
        private String link;

        @SerializedName("title")
        private String title;

        @SerializedName("title_orig")
        private String titleOrig;

        @SerializedName("other_title")
        private String otherTitle;

        @SerializedName("translation")
        private Translation translation;

        @SerializedName("year")
        private int year;

        @SerializedName("last_season")
        private int lastSeason;

        @SerializedName("last_episode")
        private int lastEpisode;

        @SerializedName("episodes_count")
        private int episodesCount;

        @SerializedName("kinopoisk_id")
        private String kinopoiskId;

        @SerializedName("imdb_id")
        private String imdbId;

        @SerializedName("worldart_link")
        private String worldartLink;

        @SerializedName("shikimori_id")
        private String shikimoriId;

        @SerializedName("quality")
        private String quality;

        @SerializedName("camrip")
        private boolean camrip;

        @SerializedName("lgbt")
        private boolean lgbt;

        @SerializedName("created_at")
        private String createdAt;

        @SerializedName("updated_at")
        private String updatedAt;

        @SerializedName("screenshots")
        private List<String> screenshots;

        @SerializedName("seasons")
        private Map<Integer, Season> seasons;

        @SerializedName("material_data")
        private MaterialData materialData;

        public String getId() {
            return id;
        }

        public String getType() {
            return type;
        }

        public String getLink() {
            return link;
        }

        public String getTitle() {
            return title;
        }

        public String getTitleOrig() {
            return titleOrig;
        }

        public String getOtherTitle() {
            return otherTitle;
        }

        public Translation getTranslation() {
            return translation;
        }

        public int getLastSeason() {
            return lastSeason;
        }

        public Map<Integer, Season> getSeasons() {
            return seasons;
        }

        public int getLastEpisode() {
            return lastEpisode;
        }

        public int getEpisodesCount() {
            return episodesCount;
        }

        public int getYear() {
            return year;
        }

        public String getKinopoiskId() {
            return kinopoiskId;
        }

        public String getImdbId() {
            return imdbId;
        }

        public String getWorldartLink() {
            return worldartLink;
        }

        public String getShikimoriId() {
            return shikimoriId;
        }

        public String getQuality() {
            return quality;
        }

        public boolean isCamrip() {
            return camrip;
        }

        public boolean isLgbt() {
            return lgbt;
        }

        public String getCreatedAt() {
            return createdAt;
        }

        public String getUpdatedAt() {
            return updatedAt;
        }

        public List<String> getScreenshots() {
            return screenshots;
        }

        public MaterialData getMaterialData() {
            return materialData;
        }

        public String getBestPosterUrl() {
            if (materialData != null) {
                String animePoster = normalizeImageUrl(materialData.getAnimePosterUrl());
                if (animePoster != null) return animePoster;

                String poster = normalizeImageUrl(materialData.getPosterUrl());
                if (poster != null) return poster;

                if (materialData.getScreenshots() != null
                        && !materialData.getScreenshots().isEmpty()) {
                    String shot = normalizeImageUrl(materialData.getScreenshots().get(0));
                    if (shot != null) return shot;
                }
            }
            if (screenshots != null && !screenshots.isEmpty()) {
                return normalizeImageUrl(screenshots.get(0));
            }
            return null;
        }

        private static String normalizeImageUrl(String url) {
            if (url == null) return null;
            String trimmed = url.trim();
            if (trimmed.isEmpty()) return null;
            if (trimmed.startsWith("//")) {
                return "https:" + trimmed;
            }
            return trimmed;
        }

        public static class Translation {

            @SerializedName("id")
            private int id;

            @SerializedName("title")
            private String title;

            @SerializedName("type")
            private String type;

            public int getId() {
                return id;
            }

            public String getTitle() {
                return title;
            }

            public String getType() {
                return type;
            }
        }

        public static class Season {

            @SerializedName("link")
            private String link;

            @SerializedName("title")
            private String title;

            @SerializedName("episodes")
            private Map<Integer, String> episodes;

            public String getLink() {
                return link;
            }

            public Map<Integer, String> getEpisodes() {
                return episodes;
            }

            public String getTitle() {
                return title;
            }
        }

        public static class MaterialData {

            @SerializedName("title")
            private String title;

            @SerializedName("anime_title")
            private String animeTitle;

            @SerializedName("title_en")
            private String titleEn;

            @SerializedName("other_titles")
            private List<String> otherTitles;

            @SerializedName("other_titles_en")
            private List<String> otherTitlesEn;

            @SerializedName("other_titles_jp")
            private List<String> otherTitlesJp;

            @SerializedName("anime_kind")
            private String animeKind;

            @SerializedName("all_status")
            private String allStatus;

            @SerializedName("anime_status")
            private String animeStatus;

            @SerializedName("description")
            private String description;

            @SerializedName("anime_description")
            private String animeDescription;

            @SerializedName("poster_url")
            private String posterUrl;

            @SerializedName("anime_poster_url")
            private String animePosterUrl;

            @SerializedName("screenshots")
            private List<String> screenshots;

            @SerializedName("genres")
            private List<String> genres;

            @SerializedName("anime_genres")
            private List<String> animeGenres;

            @SerializedName("all_genres")
            private List<String> allGenres;

            @SerializedName("anime_studios")
            private List<String> animeStudios;

            @SerializedName("countries")
            private List<String> countries;

            @SerializedName("year")
            private Integer year;

            @SerializedName("aired_at")
            private String airedAt;

            @SerializedName("released_at")
            private String releasedAt;

            @SerializedName("premiere_world")
            private String premiereWorld;

            @SerializedName("duration")
            private Integer duration;

            @SerializedName("episodes_total")
            private Integer episodesTotal;

            @SerializedName("episodes_aired")
            private Integer episodesAired;

            @SerializedName("minimal_age")
            private Integer minimalAge;

            @SerializedName("rating_mpaa")
            private String ratingMpaa;

            @SerializedName("kinopoisk_rating")
            private Double kinopoiskRating;

            @SerializedName("kinopoisk_votes")
            private Integer kinopoiskVotes;

            @SerializedName("imdb_rating")
            private Double imdbRating;

            @SerializedName("imdb_votes")
            private Integer imdbVotes;

            @SerializedName("shikimori_rating")
            private Double shikimoriRating;

            @SerializedName("shikimori_votes")
            private Integer shikimoriVotes;

            public String getTitle() {
                return title;
            }

            public String getAnimeTitle() {
                return animeTitle;
            }

            public String getTitleEn() {
                return titleEn;
            }

            public List<String> getOtherTitles() {
                return otherTitles;
            }

            public List<String> getOtherTitlesEn() {
                return otherTitlesEn;
            }

            public List<String> getOtherTitlesJp() {
                return otherTitlesJp;
            }

            public String getAnimeKind() {
                return animeKind;
            }

            public String getAllStatus() {
                return allStatus;
            }

            public String getAnimeStatus() {
                return animeStatus;
            }

            public String getDescription() {
                return description;
            }

            public String getAnimeDescription() {
                return animeDescription;
            }

            public String getPosterUrl() {
                return posterUrl;
            }

            public String getAnimePosterUrl() {
                return animePosterUrl;
            }

            public List<String> getScreenshots() {
                return screenshots;
            }

            public List<String> getGenres() {
                return genres;
            }

            public List<String> getAnimeGenres() {
                return animeGenres;
            }

            public List<String> getAllGenres() {
                return allGenres;
            }

            public List<String> getAnimeStudios() {
                return animeStudios;
            }

            public List<String> getCountries() {
                return countries;
            }

            public Integer getYear() {
                return year;
            }

            public String getAiredAt() {
                return airedAt;
            }

            public String getReleasedAt() {
                return releasedAt;
            }

            public String getPremiereWorld() {
                return premiereWorld;
            }

            public Integer getDuration() {
                return duration;
            }

            public Integer getEpisodesTotal() {
                return episodesTotal;
            }

            public Integer getEpisodesAired() {
                return episodesAired;
            }

            public Integer getMinimalAge() {
                return minimalAge;
            }

            public String getRatingMpaa() {
                return ratingMpaa;
            }

            public Double getKinopoiskRating() {
                return kinopoiskRating;
            }

            public Integer getKinopoiskVotes() {
                return kinopoiskVotes;
            }

            public Double getImdbRating() {
                return imdbRating;
            }

            public Integer getImdbVotes() {
                return imdbVotes;
            }

            public Double getShikimoriRating() {
                return shikimoriRating;
            }

            public Integer getShikimoriVotes() {
                return shikimoriVotes;
            }
        }
    }
}
