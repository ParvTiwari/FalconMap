package com.example.falconmap;

import org.maplibre.android.geometry.LatLng;
import org.maplibre.android.geometry.LatLngBounds;

/**
 * One searchable district / city: its name, bounding box (for the offline
 * download), centre point (for camera), and current download state.
 */
public class District {

    public enum DownloadState { NOT_DOWNLOADED, DOWNLOADING, DOWNLOADED }

    public final String name;
    public final LatLngBounds bounds;
    public final LatLng center;

    public DownloadState state = DownloadState.NOT_DOWNLOADED;
    public int progressPercent = 0;

    public District(String name, LatLngBounds bounds, LatLng center) {
        this.name = name;
        this.bounds = bounds;
        this.center = center;
    }
}
