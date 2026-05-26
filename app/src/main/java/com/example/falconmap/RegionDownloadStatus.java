package com.example.falconmap;

public class RegionDownloadStatus {
    public enum State {
        NOT_DOWNLOADED,
        QUEUED,
        DOWNLOADING,
        DOWNLOADED,
        FAILED
    }

    public final State state;
    public final int percent;
    public final String error;

    public RegionDownloadStatus(State state, int percent, String error) {
        this.state = state;
        this.percent = percent;
        this.error = error;
    }

    public static RegionDownloadStatus notDownloaded() {
        return new RegionDownloadStatus(State.NOT_DOWNLOADED, 0, null);
    }

    public static RegionDownloadStatus queued() {
        return new RegionDownloadStatus(State.QUEUED, 0, null);
    }

    public static RegionDownloadStatus downloading(int percent) {
        return new RegionDownloadStatus(State.DOWNLOADING, percent, null);
    }

    public static RegionDownloadStatus downloaded() {
        return new RegionDownloadStatus(State.DOWNLOADED, 100, null);
    }

    public static RegionDownloadStatus failed(String error) {
        return new RegionDownloadStatus(State.FAILED, 0, error);
    }
}
