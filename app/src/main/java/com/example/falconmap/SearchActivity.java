package com.example.falconmap;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.Log;
import android.view.View;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.button.MaterialButtonToggleGroup;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;
import com.google.android.material.textfield.TextInputEditText;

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
 * Two-mode screen:
 *  - SEARCH: live geocoding through Nominatim. Tap the download icon next to
 *    any place to cache its tiles for offline use.
 *  - DOWNLOADED: lists your offline regions, lets you tap to open one on the
 *    map, or delete it to free space.
 */
public class SearchActivity extends AppCompatActivity {

    public enum Mode { SEARCH, DOWNLOADED }

    private static final String TAG = "SearchActivity";
    private static final double MIN_ZOOM = 10.0;
    private static final double MAX_ZOOM = 16.0;
    private static final int DEBOUNCE_MS = 350;

    private final List<District> searchResults = new ArrayList<>();
    private final List<District> downloaded = new ArrayList<>();

    private Mode mode = Mode.SEARCH;
    private DistrictAdapter adapter;
    private OfflineManager offlineManager;
    private TextInputEditText searchField;
    private TextView emptyView;
    private View progressIndicator;

    private final Handler debounce = new Handler(Looper.getMainLooper());
    private Runnable pending;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        MapLibre.getInstance(this);
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
        setContentView(R.layout.activity_search);

        offlineManager = OfflineManager.getInstance(this);

        applyEdgeToEdgeInsets();

        Toolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
            getSupportActionBar().setTitle(R.string.app_name);
        }
        toolbar.setNavigationOnClickListener(v -> finish());

        searchField = findViewById(R.id.editSearch);
        emptyView = findViewById(R.id.txtEmpty);
        progressIndicator = findViewById(R.id.progressSearch);

        RecyclerView rv = findViewById(R.id.recyclerDistricts);
        rv.setLayoutManager(new LinearLayoutManager(this));
        adapter = new DistrictAdapter(new ArrayList<>(),
                this::onDownloadClicked,
                this::onDeleteClicked,
                this::onOpenClicked);
        rv.setAdapter(adapter);

        MaterialButtonToggleGroup toggle = findViewById(R.id.toggleMode);
        toggle.check(R.id.btnModeSearch);
        toggle.addOnButtonCheckedListener((group, checkedId, isChecked) -> {
            if (!isChecked) return;
            mode = (checkedId == R.id.btnModeDownloaded) ? Mode.DOWNLOADED : Mode.SEARCH;
            applyMode();
        });

        searchField.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void afterTextChanged(Editable s) {
                onQueryChanged(s.toString().trim());
            }
        });

        loadDownloaded();
        applyMode();
    }

    /**
     * Push the AppBar below the status bar (so the toolbar / search field sit
     * just under the notch) and pad the RecyclerView so the last row clears
     * the gesture navigation bar.
     */
    private void applyEdgeToEdgeInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.appBar),
                (v, insets) -> {
                    Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
                    v.setPadding(v.getPaddingLeft(), bars.top,
                            v.getPaddingRight(), v.getPaddingBottom());
                    return insets;
                });

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.recyclerDistricts),
                (v, insets) -> {
                    Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
                    float density = getResources().getDisplayMetrics().density;
                    v.setPadding(v.getPaddingLeft(), v.getPaddingTop(),
                            v.getPaddingRight(), bars.bottom + (int) (16 * density));
                    return insets;
                });
    }

    private void onQueryChanged(String q) {
        if (pending != null) debounce.removeCallbacks(pending);

        if (mode == Mode.DOWNLOADED) {
            adapter.setItems(filterDownloaded(q));
            updateEmpty();
            return;
        }

        if (q.length() < 2) {
            searchResults.clear();
            adapter.setItems(searchResults);
            progressIndicator.setVisibility(View.GONE);
            updateEmpty();
            return;
        }

        pending = () -> doRemoteSearch(q);
        debounce.postDelayed(pending, DEBOUNCE_MS);
    }

    private void doRemoteSearch(String q) {
        progressIndicator.setVisibility(View.VISIBLE);
        emptyView.setVisibility(View.GONE);
        GeocodingService.search(q, new GeocodingService.Callback() {
            @Override
            public void onResults(List<District> results) {
                progressIndicator.setVisibility(View.GONE);
                for (District r : results) markIfAlreadyDownloaded(r);
                searchResults.clear();
                searchResults.addAll(results);
                adapter.setMode(Mode.SEARCH);
                adapter.setItems(searchResults);
                updateEmpty();
            }

            @Override
            public void onError(String msg) {
                progressIndicator.setVisibility(View.GONE);
                Snackbar.make(searchField,
                                getString(R.string.search_failed, msg),
                                Snackbar.LENGTH_LONG)
                        .setAction(R.string.downloaded_tab, v -> {
                            MaterialButtonToggleGroup t = findViewById(R.id.toggleMode);
                            t.check(R.id.btnModeDownloaded);
                        })
                        .show();
                searchResults.clear();
                adapter.setItems(searchResults);
                updateEmpty();
            }
        });
    }

    private void markIfAlreadyDownloaded(District r) {
        for (District d : downloaded) {
            if (Math.abs(r.center.getLatitude() - d.center.getLatitude()) < 0.02
                    && Math.abs(r.center.getLongitude() - d.center.getLongitude()) < 0.02) {
                r.state = District.DownloadState.DOWNLOADED;
                r.offlineRegion = d.offlineRegion;
                return;
            }
        }
    }

    private void applyMode() {
        adapter.setMode(mode);
        if (mode == Mode.SEARCH) {
            searchField.setHint(R.string.search_places);
            adapter.setItems(searchResults);
        } else {
            searchField.setHint(R.string.filter_downloaded);
            adapter.setItems(filterDownloaded(
                    searchField.getText() == null ? "" : searchField.getText().toString()));
        }
        progressIndicator.setVisibility(View.GONE);
        updateEmpty();
    }

    private List<District> filterDownloaded(String q) {
        String s = q == null ? "" : q.trim().toLowerCase(Locale.getDefault());
        if (s.isEmpty()) return new ArrayList<>(downloaded);
        List<District> r = new ArrayList<>();
        for (District d : downloaded) {
            if (d.name.toLowerCase(Locale.getDefault()).contains(s)
                    || (d.subtitle != null
                            && d.subtitle.toLowerCase(Locale.getDefault()).contains(s))) {
                r.add(d);
            }
        }
        return r;
    }

    private void updateEmpty() {
        if (adapter.getItemCount() == 0) {
            emptyView.setVisibility(View.VISIBLE);
            String q = searchField.getText() == null ? "" : searchField.getText().toString().trim();
            if (mode == Mode.DOWNLOADED) {
                emptyView.setText(R.string.empty_downloads);
            } else if (q.isEmpty()) {
                emptyView.setText(R.string.empty_search_hint);
            } else {
                emptyView.setText(R.string.no_results);
            }
        } else {
            emptyView.setVisibility(View.GONE);
        }
    }

    private void loadDownloaded() {
        DistrictRepository.loadDownloaded(this, list -> {
            downloaded.clear();
            downloaded.addAll(list);
            if (mode == Mode.DOWNLOADED) {
                applyMode();
            } else {
                for (District r : searchResults) markIfAlreadyDownloaded(r);
                adapter.notifyDataSetChanged();
            }
        });
    }

    // ---- actions ----

    private void onDownloadClicked(@NonNull District d) {
        if (d.state != District.DownloadState.NOT_DOWNLOADED) return;
        d.state = District.DownloadState.DOWNLOADING;
        d.progressPercent = 0;
        adapter.notifyDataSetChanged();

        OfflineTilePyramidRegionDefinition def = new OfflineTilePyramidRegionDefinition(
                MainActivity.STYLE_URL, d.bounds, MIN_ZOOM, MAX_ZOOM,
                getResources().getDisplayMetrics().density);

        offlineManager.createOfflineRegion(def, buildMetadata(d),
                new OfflineManager.CreateOfflineRegionCallback() {
                    @Override
                    public void onCreate(OfflineRegion region) {
                        d.offlineRegion = region;
                        attachObserver(region, d);
                        region.setDownloadState(OfflineRegion.STATE_ACTIVE);
                    }

                    @Override
                    public void onError(String error) {
                        Log.e(TAG, "createOfflineRegion failed: " + error);
                        d.state = District.DownloadState.NOT_DOWNLOADED;
                        runOnUiThread(() -> {
                            adapter.notifyDataSetChanged();
                            Snackbar.make(searchField,
                                    "Download failed: " + error,
                                    Snackbar.LENGTH_LONG).show();
                        });
                    }
                });
    }

    private void attachObserver(OfflineRegion region, District d) {
        region.setObserver(new OfflineRegion.OfflineRegionObserver() {
            @Override
            public void onStatusChanged(OfflineRegionStatus status) {
                long required = status.getRequiredResourceCount();
                int pct = required > 0
                        ? (int) (100 * status.getCompletedResourceCount() / required)
                        : 0;
                d.progressPercent = pct;
                if (status.isComplete()) {
                    d.state = District.DownloadState.DOWNLOADED;
                    d.progressPercent = 100;
                    runOnUiThread(() -> {
                        if (!downloaded.contains(d)) downloaded.add(d);
                        adapter.notifyDataSetChanged();
                    });
                } else {
                    runOnUiThread(() -> adapter.notifyDataSetChanged());
                }
            }

            @Override
            public void onError(OfflineRegionError error) {
                Log.e(TAG, "download error: " + error.getReason() + " / " + error.getMessage());
                d.state = District.DownloadState.NOT_DOWNLOADED;
                runOnUiThread(() -> {
                    adapter.notifyDataSetChanged();
                    Snackbar.make(searchField,
                            "Download failed: " + error.getMessage(),
                            Snackbar.LENGTH_LONG).show();
                });
            }

            @Override
            public void mapboxTileCountLimitExceeded(long limit) {
                Log.e(TAG, "tile limit exceeded: " + limit);
            }
        });
    }

    private void onDeleteClicked(@NonNull District d) {
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.delete_confirm_title)
                .setMessage(getString(R.string.delete_confirm_message, d.name))
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.delete, (dlg, w) -> performDelete(d))
                .show();
    }

    private void performDelete(District d) {
        if (d.offlineRegion == null) return;
        d.offlineRegion.delete(new OfflineRegion.OfflineRegionDeleteCallback() {
            @Override
            public void onDelete() {
                downloaded.remove(d);
                d.state = District.DownloadState.NOT_DOWNLOADED;
                d.offlineRegion = null;
                if (mode == Mode.DOWNLOADED) applyMode();
                else adapter.notifyDataSetChanged();
            }

            @Override
            public void onError(String error) {
                Snackbar.make(searchField, "Delete failed: " + error,
                        Snackbar.LENGTH_LONG).show();
            }
        });
    }

    private void onOpenClicked(@NonNull District d) {
        Intent result = new Intent();
        result.putExtra(MainActivity.EXTRA_CENTER_LAT, d.center.getLatitude());
        result.putExtra(MainActivity.EXTRA_CENTER_LNG, d.center.getLongitude());
        result.putExtra(MainActivity.EXTRA_PLACE_NAME, d.name);
        setResult(RESULT_OK, result);
        finish();
    }

    private byte[] buildMetadata(District d) {
        try {
            JSONObject json = new JSONObject();
            json.put("name", d.name);
            json.put("subtitle", d.subtitle == null ? "" : d.subtitle);
            json.put("centerLat", d.center.getLatitude());
            json.put("centerLng", d.center.getLongitude());
            json.put("neLat", d.bounds.getLatNorth());
            json.put("neLng", d.bounds.getLonEast());
            json.put("swLat", d.bounds.getLatSouth());
            json.put("swLng", d.bounds.getLonWest());
            return json.toString().getBytes(StandardCharsets.UTF_8);
        } catch (Exception e) {
            return new byte[0];
        }
    }
}
