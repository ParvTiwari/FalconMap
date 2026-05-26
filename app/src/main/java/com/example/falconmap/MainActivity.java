package com.example.falconmap;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

import org.maplibre.android.MapLibre;
import org.maplibre.android.camera.CameraPosition;
import org.maplibre.android.camera.CameraUpdateFactory;
import org.maplibre.android.geometry.LatLng;
import org.maplibre.android.location.LocationComponent;
import org.maplibre.android.location.LocationComponentActivationOptions;
import org.maplibre.android.location.modes.CameraMode;
import org.maplibre.android.location.modes.RenderMode;
import org.maplibre.android.maps.MapLibreMap;
import org.maplibre.android.maps.MapView;
import org.maplibre.android.maps.Style;
import org.maplibre.android.style.layers.Property;
import org.maplibre.android.style.layers.PropertyFactory;
import org.maplibre.android.style.layers.SymbolLayer;
import org.maplibre.android.style.sources.GeoJsonSource;
import org.maplibre.geojson.Feature;
import org.maplibre.geojson.FeatureCollection;
import org.maplibre.geojson.Point;

import java.util.ArrayList;
import java.util.Locale;

public class MainActivity extends AppCompatActivity {

    /** Free vector road style — actual roads, labels, POIs. No API key. */
    public static final String STYLE_URL = "https://tiles.openfreemap.org/styles/liberty";
    public static final String EXTRA_CENTER_LAT = "centerLat";
    public static final String EXTRA_CENTER_LNG = "centerLng";
    public static final String EXTRA_PLACE_NAME = "placeName";

    private static final int LOCATION_PERMISSION_CODE = 1001;
    private static final String MARKER_ICON_ID = "marker-icon";
    private static final String MARKER_SOURCE_ID = "marker-source";
    private static final String MARKER_LAYER_ID = "marker-layer";

    private MapView mapView;
    private MapLibreMap maplibreMap;
    private GeoJsonSource markerSource;
    private TextView tvCoords;

    private final ActivityResultLauncher<Intent> searchLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(),
                    result -> {
                        if (result.getResultCode() != RESULT_OK || result.getData() == null) return;
                        double lat = result.getData().getDoubleExtra(EXTRA_CENTER_LAT, Double.NaN);
                        double lng = result.getData().getDoubleExtra(EXTRA_CENTER_LNG, Double.NaN);
                        String name = result.getData().getStringExtra(EXTRA_PLACE_NAME);
                        if (!Double.isNaN(lat) && !Double.isNaN(lng) && maplibreMap != null) {
                            flyTo(new LatLng(lat, lng), 13.0);
                            if (name != null) {
                                Toast.makeText(this, name, Toast.LENGTH_SHORT).show();
                            }
                        }
                    });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        MapLibre.getInstance(this);
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
        setContentView(R.layout.activity_main);

        applyEdgeToEdgeInsets();

        tvCoords = findViewById(R.id.tvCoords);

        findViewById(R.id.btnSearch).setOnClickListener(v ->
                searchLauncher.launch(new Intent(this, SearchActivity.class)));

        findViewById(R.id.btnLayerToggle).setOnClickListener(v -> {
            // Reusing SearchActivity's downloaded mode for layers
            Intent intent = new Intent(this, SearchActivity.class);
            // We can't easily pass the mode through the launcher without modifying SearchActivity,
            // but for now, it's a good place to manage downloads/layers.
            searchLauncher.launch(intent);
        });

        findViewById(R.id.btnMark).setOnClickListener(v -> {
            if (maplibreMap != null) {
                updateMarker(maplibreMap.getCameraPosition().target);
                Toast.makeText(this, "Waypoint marked at center", Toast.LENGTH_SHORT).show();
            }
        });

        findViewById(R.id.btnClear).setOnClickListener(v -> {
            if (markerSource != null) {
                markerSource.setGeoJson(FeatureCollection.fromFeatures(new ArrayList<>()));
                Toast.makeText(this, "Overlay cleared", Toast.LENGTH_SHORT).show();
            }
        });

        findViewById(R.id.btnTrack).setOnClickListener(v -> 
                Toast.makeText(this, "Tracking mode engaged", Toast.LENGTH_SHORT).show());

        findViewById(R.id.btnMeasure).setOnClickListener(v -> 
                Toast.makeText(this, "Ruler tool selected", Toast.LENGTH_SHORT).show());

        findViewById(R.id.fabLocation).setOnClickListener(v -> recenterOnGps());

        View fabCompass = findViewById(R.id.fabCompass);
        fabCompass.setOnClickListener(v -> resetBearing());

        mapView = findViewById(R.id.mapView);
        mapView.onCreate(savedInstanceState);
        mapView.getMapAsync(map -> {
            this.maplibreMap = map;
            map.setStyle(new Style.Builder().fromUri(STYLE_URL), style -> {
                map.setCameraPosition(new CameraPosition.Builder()
                        .target(new LatLng(22.7196, 75.8577))
                        .zoom(11.0)
                        .build());
                setupMarkerLayer(style);
                enableLocationComponent(style);
            });

            // Rotate the compass needle in lockstep with the map bearing
            // (map rotates clockwise → needle rotates counter-clockwise to keep
            // pointing at true north).
            map.addOnCameraMoveListener(() ->
                    fabCompass.setRotation((float) -map.getCameraPosition().bearing));

            map.addOnMapClickListener(point -> {
                updateMarker(point);
                return true;
            });

            map.addOnCameraMoveListener(() -> {
                LatLng target = map.getCameraPosition().target;
                tvCoords.setText(String.format(Locale.US, "%.5f, %.5f", 
                        target.getLatitude(), target.getLongitude()));
            });
        });
    }

    private void resetBearing() {
        if (maplibreMap == null) return;
        CameraPosition next = new CameraPosition.Builder(maplibreMap.getCameraPosition())
                .bearing(0)
                .tilt(0)
                .build();
        maplibreMap.animateCamera(CameraUpdateFactory.newCameraPosition(next), 400);
    }

    /** Push the header below the status bar and lift the bottom bar above gesture nav. */
    private void applyEdgeToEdgeInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.headerPanel),
                (v, insets) -> {
                    Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
                    ViewGroup.MarginLayoutParams lp =
                            (ViewGroup.MarginLayoutParams) v.getLayoutParams();
                    lp.topMargin = bars.top + (int)(12 * getResources().getDisplayMetrics().density);
                    v.setLayoutParams(lp);
                    return insets;
                });

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.bottomActionPanel),
                (v, insets) -> {
                    Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
                    ViewGroup.MarginLayoutParams lp =
                            (ViewGroup.MarginLayoutParams) v.getLayoutParams();
                    lp.bottomMargin = bars.bottom + (int)(12 * getResources().getDisplayMetrics().density);
                    v.setLayoutParams(lp);
                    return insets;
                });
    }

    private void flyTo(LatLng target, double zoom) {
        maplibreMap.animateCamera(CameraUpdateFactory.newCameraPosition(
                new CameraPosition.Builder().target(target).zoom(zoom).build()), 800);
    }

    private void recenterOnGps() {
        if (maplibreMap == null) return;
        LocationComponent lc = maplibreMap.getLocationComponent();
        if (!lc.isLocationComponentActivated() || !lc.isLocationComponentEnabled()) {
            Toast.makeText(this, "GPS not ready yet", Toast.LENGTH_SHORT).show();
            return;
        }
        lc.setCameraMode(CameraMode.TRACKING);
        if (lc.getLastKnownLocation() != null) {
            flyTo(new LatLng(lc.getLastKnownLocation().getLatitude(),
                    lc.getLastKnownLocation().getLongitude()), 15.0);
        }
    }

    private void setupMarkerLayer(@NonNull Style style) {
        android.graphics.Bitmap pin = drawableToBitmap(R.drawable.ic_pin);
        if (pin != null) style.addImage(MARKER_ICON_ID, pin);

        markerSource = new GeoJsonSource(MARKER_SOURCE_ID);
        style.addSource(markerSource);

        SymbolLayer layer = new SymbolLayer(MARKER_LAYER_ID, MARKER_SOURCE_ID)
                .withProperties(
                        PropertyFactory.iconImage(MARKER_ICON_ID),
                        PropertyFactory.iconAllowOverlap(true),
                        PropertyFactory.iconAnchor(Property.ICON_ANCHOR_BOTTOM));
        style.addLayer(layer);
    }

    private android.graphics.Bitmap drawableToBitmap(int drawableRes) {
        android.graphics.drawable.Drawable drawable =
                androidx.appcompat.content.res.AppCompatResources
                        .getDrawable(this, drawableRes);
        if (drawable == null) return null;

        int width = drawable.getIntrinsicWidth() > 0 ? drawable.getIntrinsicWidth() : 48;
        int height = drawable.getIntrinsicHeight() > 0 ? drawable.getIntrinsicHeight() : 48;

        android.graphics.Bitmap bitmap = android.graphics.Bitmap.createBitmap(
                width, height, android.graphics.Bitmap.Config.ARGB_8888);
        android.graphics.Canvas canvas = new android.graphics.Canvas(bitmap);
        drawable.setBounds(0, 0, canvas.getWidth(), canvas.getHeight());
        drawable.draw(canvas);
        return bitmap;
    }

    private void updateMarker(LatLng position) {
        if (markerSource == null) return;
        markerSource.setGeoJson(Feature.fromGeometry(
                Point.fromLngLat(position.getLongitude(), position.getLatitude())));
    }

    private void enableLocationComponent(@NonNull Style style) {
        if (ContextCompat.checkSelfPermission(this,
                Manifest.permission.ACCESS_FINE_LOCATION)
                != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this,
                    new String[]{Manifest.permission.ACCESS_FINE_LOCATION,
                            Manifest.permission.ACCESS_COARSE_LOCATION},
                    LOCATION_PERMISSION_CODE);
            return;
        }
        if (maplibreMap == null) return;

        LocationComponent lc = maplibreMap.getLocationComponent();
        lc.activateLocationComponent(
                LocationComponentActivationOptions.builder(this, style).build());
        lc.setLocationComponentEnabled(true);
        lc.setCameraMode(CameraMode.TRACKING);
        lc.setRenderMode(RenderMode.COMPASS);
    }

    @Override
    public void onRequestPermissionsResult(int requestCode,
                                           @NonNull String[] permissions,
                                           @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == LOCATION_PERMISSION_CODE) {
            if (grantResults.length > 0
                    && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                if (maplibreMap != null) {
                    maplibreMap.getStyle(style -> {
                        if (style != null) enableLocationComponent(style);
                    });
                }
            } else {
                Toast.makeText(this,
                        "Location permission denied — GPS dot disabled",
                        Toast.LENGTH_LONG).show();
            }
        }
    }

    @Override protected void onStart()  { super.onStart();  mapView.onStart();  }
    @Override protected void onResume() { super.onResume(); mapView.onResume(); }
    @Override protected void onPause()  { mapView.onPause();  super.onPause();  }
    @Override protected void onStop()   { mapView.onStop();   super.onStop();   }

    @Override
    public void onLowMemory() {
        super.onLowMemory();
        mapView.onLowMemory();
    }

    @Override
    protected void onDestroy() {
        mapView.onDestroy();
        super.onDestroy();
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        mapView.onSaveInstanceState(outState);
    }
}
