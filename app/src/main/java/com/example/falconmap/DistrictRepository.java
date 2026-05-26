package com.example.falconmap;

import android.content.Context;
import android.util.Log;

import org.json.JSONObject;
import org.maplibre.android.geometry.LatLng;
import org.maplibre.android.geometry.LatLngBounds;
import org.maplibre.android.offline.OfflineManager;
import org.maplibre.android.offline.OfflineRegion;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Loads the user's downloaded offline regions and decodes their metadata back
 * into District objects so they can be listed, opened on the map, or deleted.
 */
public class DistrictRepository {

    private static final String TAG = "DistrictRepository";

    public interface DownloadsCallback {
        void onLoaded(List<District> places);
    }

    public static void loadDownloaded(Context ctx, DownloadsCallback cb) {
        OfflineManager.getInstance(ctx).listOfflineRegions(
                new OfflineManager.ListOfflineRegionsCallback() {
                    @Override
                    public void onList(OfflineRegion[] regions) {
                        List<District> out = new ArrayList<>();
                        if (regions != null) {
                            for (OfflineRegion region : regions) {
                                District d = decode(region);
                                if (d != null) out.add(d);
                            }
                        }
                        cb.onLoaded(out);
                    }

                    @Override
                    public void onError(String error) {
                        Log.e(TAG, "listOfflineRegions failed: " + error);
                        cb.onLoaded(new ArrayList<>());
                    }
                });
    }

    private static District decode(OfflineRegion region) {
        try {
            String meta = new String(region.getMetadata(), StandardCharsets.UTF_8);
            JSONObject json = new JSONObject(meta);
            String name = json.optString("name", "Unnamed");
            String subtitle = json.optString("subtitle", "");
            double cLat = json.optDouble("centerLat", 0);
            double cLng = json.optDouble("centerLng", 0);
            double neLat = json.optDouble("neLat", cLat + 0.05);
            double neLng = json.optDouble("neLng", cLng + 0.05);
            double swLat = json.optDouble("swLat", cLat - 0.05);
            double swLng = json.optDouble("swLng", cLng - 0.05);
            LatLngBounds bounds = LatLngBounds.from(neLat, neLng, swLat, swLng);

            District d = new District(name, subtitle, bounds, new LatLng(cLat, cLng));
            d.state = District.DownloadState.DOWNLOADED;
            d.progressPercent = 100;
            d.offlineRegion = region;
            return d;
        } catch (Exception e) {
            Log.w(TAG, "Skipping region with bad metadata", e);
            return null;
        }
    }
}
