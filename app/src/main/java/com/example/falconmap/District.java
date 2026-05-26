package com.example.falconmap;

import org.maplibre.android.geometry.LatLng;
import org.maplibre.android.geometry.LatLngBounds;
import org.maplibre.android.offline.OfflineRegion;

public class District {

    public enum DownloadState { NOT_DOWNLOADED, DOWNLOADING, DOWNLOADED }

    public final String name;
    public final String subtitle;
    public final LatLngBounds bounds;
    public final LatLng center;

    public DownloadState state = DownloadState.NOT_DOWNLOADED;
    public int progressPercent = 0;
    public OfflineRegion offlineRegion;

    public District(String name, String subtitle, LatLngBounds bounds, LatLng center) {
        this.name = name;
        this.subtitle = subtitle;
        this.bounds = bounds;
        this.center = center;
    }
}
