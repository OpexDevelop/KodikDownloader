package com.mrikso.kodikdownloader.downloader;

public enum DownloaderMode {
    ADM(0),
    IDM(1),
    BROWSER(2),
    COPY(3),
    SHARE(4),
    PLAYER(5);

    private final int mode;

    DownloaderMode(int mode) {
        this.mode = mode;
    }

    public int getMode() {
        return mode;
    }

    public static DownloaderMode fromInt(int value) {
        for (DownloaderMode m : values()) {
            if (m.mode == value) {
                return m;
            }
        }
        return BROWSER;
    }
}
