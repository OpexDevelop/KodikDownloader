package com.mrikso.kodikdownloader.model;

public final class BookmarkStatus {
    public static final String WATCHING = "watching";
    public static final String PLANNED = "planned";
    public static final String COMPLETED = "completed";
    public static final String ON_HOLD = "on_hold";
    public static final String DROPPED = "dropped";

    public static final String[] ALL =
            new String[] {WATCHING, PLANNED, COMPLETED, ON_HOLD, DROPPED};

    private BookmarkStatus() {}
}
