package com.mrikso.kodikdownloader.model;

public class AnixartVoiceInfo {
    public final int id;
    public final String name;
    public final boolean isSub;
    public final long viewCount;
    public final int episodesCount;

    public AnixartVoiceInfo(int id, String name, boolean isSub, long viewCount, int episodesCount) {
        this.id = id;
        this.name = name != null ? name : "";
        this.isSub = isSub;
        this.viewCount = Math.max(0L, viewCount);
        this.episodesCount = Math.max(0, episodesCount);
    }
}
