package com.mrikso.kodikdownloader.model;

public class BatchProgress {
    public final int done;
    public final int total;
    public final boolean active;
    public final boolean cancelled;

    public BatchProgress(int done, int total, boolean active, boolean cancelled) {
        this.done = done;
        this.total = total;
        this.active = active;
        this.cancelled = cancelled;
    }
}
