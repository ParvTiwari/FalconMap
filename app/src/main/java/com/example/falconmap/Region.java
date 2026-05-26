package com.example.falconmap;

import android.content.Context;

import java.io.File;

public class Region {
    public String id;
    public String name;
    public String url;
    public int sizeMB;
    public double centerLat;
    public double centerLng;

    public File localFile(Context context) {
        return new File(context.getExternalFilesDir("regions"), id + ".mbtiles");
    }

    public boolean isDownloaded(Context context) {
        return localFile(context).exists();
    }
}
