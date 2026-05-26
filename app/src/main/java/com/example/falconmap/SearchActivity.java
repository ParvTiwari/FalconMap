package com.example.falconmap;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.Log;
import android.widget.EditText;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import org.json.JSONObject;
import org.maplibre.android.MapLibre;
import org.maplibre.android.offline.OfflineManager;
import org.maplibre.android.offline.OfflineRegion;
import org.maplibre.android.offline.OfflineRegionError;
import org.maplibre.android.offline.OfflineRegionStatus;
import org.maplibre.android.offline.OfflineTilePyramidRegionDefinition;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Search screen: lists districts from districts.json, filters as the user
 * types, and gives each row a Download button. Tapping Download caches that
 * district's tiles via MapLibre's OfflineManager so the map works later
 * without internet.
 */
public class SearchActivity extends AppCompatActivity {

    private static final String TAG = "SearchActivity";

    // Zoom range for the offline download.
    // Tile count grows ~4x per zoom level — keep maxZoom modest.
    private static final double MIN_ZOOM = 10.0;
    private static final double MAX_ZOOM = 16.0;

    private final List<District> allDistricts = new ArrayList<>();
    private DistrictAdapter adapter;
    private OfflineManager offlineManager;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        MapLibre.getInstance(this);
        setContentView(R.layout.activity_search);

        offlineManager = OfflineManager.getInstance(this);

        // load the bundled district list
        allDistricts.addAll(DistrictRepository.loadDistricts(this));

        RecyclerView recyclerView = findViewById(R.id.recyclerDistricts);
        recyclerView.setLayoutManager(new LinearLayoutManager(this));
        adapter = new DistrictAdapter(new ArrayList<>(allDistricts),
                this::downloadDistrict);
        recyclerView.setAdapter(adapter);

        // mark already-downloaded districts
        refreshDownloadedStates();

        // filter the list as the user types
        EditText search = findViewById(R.id.editSearch);
        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void afterTextChanged(Editable s) {
                filter(s.toString());
            }
        });
    }

    private void filter(String query) {
        String q = query.trim().toLowerCase(Locale.getDefault());
        List<District> filtered = new ArrayList<>();
        for (District d : allDistricts) {
            if (d.name.toLowerCase(Locale.getDefault()).contains(q)) {
                filtered.add(d);
            }
        }
        adapter.setItems(filtered);
    }

    /** Called when a row's Download button is tapped. */
    private void downloadDistrict(District district) {
        if (district.state == District.DownloadState.DOWNLOADED) {
            Toast.makeText(this, district.name + " already downloaded",
                    Toast.LENGTH_SHORT).show();
            return;
        }
        district.state = District.DownloadState.DOWNLOADING;
        district.progressPercent = 0;
        adapter.notifyDataSetChanged();

        OfflineTilePyramidRegionDefinition definition =
                new OfflineTilePyramidRegionDefinition(
                        MainActivity.STYLE_URL,            // must match the map screen
                        district.bounds,
                        MIN_ZOOM,
                        MAX_ZOOM,
                        getResources().getDisplayMetrics().density);

        byte[] metadata = buildMetadata(district.name);

        offlineManager.createOfflineRegion(definition, metadata,
                new OfflineManager.CreateOfflineRegionCallback() {
                    @Override
                    public void onCreate(OfflineRegion offlineRegion) {
                        startDownload(offlineRegion, district);
                    }
                    @Override
                    public void onError(String error) {
                        Log.e(TAG, "createOfflineRegion failed: " + error);
                        district.state = District.DownloadState.NOT_DOWNLOADED;
                        runOnUiThread(() -> {
                            adapter.notifyDataSetChanged();
                            Toast.makeText(SearchActivity.this,
                                    "Download failed: " + district.name,
                                    Toast.LENGTH_SHORT).show();
                        });
                    }
                });
    }

    private void startDownload(OfflineRegion region, District district) {
        region.setObserver(new OfflineRegion.OfflineRegionObserver() {
            @Override
            public void onStatusChanged(OfflineRegionStatus status) {
                long required = status.getRequiredResourceCount();
                int pct = required > 0
                        ? (int) (100 * status.getCompletedResourceCount() / required)
                        : 0;
                district.progressPercent = pct;

                if (status.isComplete()) {
                    district.state = District.DownloadState.DOWNLOADED;
                    district.progressPercent = 100;
                }
                runOnUiThread(() -> adapter.notifyDataSetChanged());
            }

            @Override
            public void onError(OfflineRegionError error) {
                Log.e(TAG, "download error: " + error.getReason()
                        + " / " + error.getMessage());
                district.state = District.DownloadState.NOT_DOWNLOADED;
                runOnUiThread(() -> adapter.notifyDataSetChanged());
            }

            @Override
            public void mapboxTileCountLimitExceeded(long limit) {
                Log.e(TAG, "tile count limit exceeded: " + limit);
            }
        });
        // begin (or resume) the download
        region.setDownloadState(OfflineRegion.STATE_ACTIVE);
    }

    /** Stores the district name inside the region so we can identify it later. */
    private byte[] buildMetadata(String regionName) {
        try {
            JSONObject json = new JSONObject();
            json.put("region_name", regionName);
            return json.toString().getBytes(StandardCharsets.UTF_8);
        } catch (Exception e) {
            return new byte[0];
        }
    }

    /** Marks districts that already have a cached offline region. */
    private void refreshDownloadedStates() {
        offlineManager.listOfflineRegions(
                new OfflineManager.ListOfflineRegionsCallback() {
                    @Override
                    public void onList(OfflineRegion[] regions) {
                        if (regions == null) return;
                        for (OfflineRegion region : regions) {
                            String name = readRegionName(region);
                            for (District d : allDistricts) {
                                if (d.name.equals(name)) {
                                    d.state = District.DownloadState.DOWNLOADED;
                                    d.progressPercent = 100;
                                }
                            }
                        }
                        runOnUiThread(() -> adapter.notifyDataSetChanged());
                    }
                    @Override
                    public void onError(String error) {
                        Log.e(TAG, "listOfflineRegions failed: " + error);
                    }
                });
    }

    private String readRegionName(OfflineRegion region) {
        try {
            String json = new String(region.getMetadata(), StandardCharsets.UTF_8);
            return new JSONObject(json).optString("region_name", "");
        } catch (Exception e) {
            return "";
        }
    }

    /** Simple callback the adapter uses to report a Download tap. */
    public interface OnDownloadClickListener {
        void onDownloadClick(@NonNull District district);
    }
}
