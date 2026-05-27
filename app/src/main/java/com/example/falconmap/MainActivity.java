package com.example.falconmap;

import android.Manifest;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.location.Location;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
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

    private static final String PREFS = "falconmap_prefs";
    private static final String KEY_COORD_FORMAT = "coord_format";

    private MapView mapView;
    private MapLibreMap maplibreMap;
    private GeoJsonSource markerSource;

    private TextView txtCoords;
    private TextView txtDistanceBearing;
    private LatLng selectedMarker;
    private CoordinateFormatter.Format coordFormat = CoordinateFormatter.Format.DECIMAL;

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

        findViewById(R.id.searchCard).setOnClickListener(v ->
                searchLauncher.launch(new Intent(this, SearchActivity.class)));

        findViewById(R.id.fabLocation).setOnClickListener(v -> recenterOnGps());

        View fabCompass = findViewById(R.id.fabCompass);
        fabCompass.setOnClickListener(v -> resetBearing());

        setupCoordCard();

        mapView = findViewById(R.id.mapView);
        mapView.onCreate(savedInstanceState);
        mapView.getMapAsync(map -> {
            this.maplibreMap = map;
            // Hide MapLibre's built-in compass at top-right; we own the needle (fabCompass).
            map.getUiSettings().setCompassEnabled(false);
            map.setStyle(new Style.Builder().fromUri(STYLE_URL), style -> {
                map.setCameraPosition(new CameraPosition.Builder()
                        .target(new LatLng(22.7196, 75.8577))
                        .zoom(11.0)
                        .build());
                setupMarkerLayer(style);
                enableLocationComponent(style);
                refreshCoordCard();
            });

            // Rotate the compass needle in lockstep with the map bearing.
            // Also keep the coord card in sync with the map centre when no marker is set.
            map.addOnCameraMoveListener(() -> {
                fabCompass.setRotation((float) -map.getCameraPosition().bearing);
                if (selectedMarker == null) refreshCoordCard();
            });

            map.addOnMapClickListener(point -> {
                updateMarker(point);
                selectedMarker = point;
                refreshCoordCard();
                return true;
            });
        });
    }

    private void setupCoordCard() {
        txtCoords = findViewById(R.id.txtCoords);
        txtDistanceBearing = findViewById(R.id.txtDistanceBearing);
        View coordCard = findViewById(R.id.coordCard);

        SharedPreferences prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
        String saved = prefs.getString(KEY_COORD_FORMAT, CoordinateFormatter.Format.DECIMAL.name());
        try {
            coordFormat = CoordinateFormatter.Format.valueOf(saved);
        } catch (IllegalArgumentException ignored) {
            coordFormat = CoordinateFormatter.Format.DECIMAL;
        }

        coordCard.setOnLongClickListener(v -> {
            coordFormat = coordFormat.next();
            prefs.edit().putString(KEY_COORD_FORMAT, coordFormat.name()).apply();
            Toast.makeText(this,
                    getString(R.string.coord_format_switched, coordFormat.label),
                    Toast.LENGTH_SHORT).show();
            refreshCoordCard();
            return true;
        });

        // Tapping the card clears the dropped marker — restoring the map-centre readout.
        coordCard.setOnClickListener(v -> {
            if (selectedMarker == null) {
                Toast.makeText(this,
                        getString(R.string.coord_card_long_press_hint),
                        Toast.LENGTH_SHORT).show();
                return;
            }
            selectedMarker = null;
            if (markerSource != null) {
                markerSource.setGeoJson(FeatureCollection.fromFeatures(new ArrayList<>()));
            }
            refreshCoordCard();
        });
    }

    /**
     * Refresh the bottom-left coord card.
     *  - With no marker: shows the live map-centre coordinates in the active format.
     *  - With a marker: shows the marker's coords plus distance + bearing from the
     *    user's current GPS fix (if available).
     */
    private void refreshCoordCard() {
        if (maplibreMap == null || txtCoords == null) return;

        LatLng displayPoint = selectedMarker != null
                ? selectedMarker
                : maplibreMap.getCameraPosition().target;
        if (displayPoint == null) return;

        txtCoords.setText(CoordinateFormatter.format(
                displayPoint.getLatitude(), displayPoint.getLongitude(), coordFormat));

        if (selectedMarker == null) {
            txtDistanceBearing.setVisibility(View.GONE);
            return;
        }

        LocationComponent lc = maplibreMap.getLocationComponent();
        Location loc = lc.isLocationComponentActivated() ? lc.getLastKnownLocation() : null;
        if (loc == null) {
            txtDistanceBearing.setText("(GPS not ready)");
            txtDistanceBearing.setVisibility(View.VISIBLE);
            return;
        }

        double dist = GeoMath.distanceMeters(
                loc.getLatitude(), loc.getLongitude(),
                selectedMarker.getLatitude(), selectedMarker.getLongitude());
        double bearing = GeoMath.bearingDegrees(
                loc.getLatitude(), loc.getLongitude(),
                selectedMarker.getLatitude(), selectedMarker.getLongitude());

        txtDistanceBearing.setText(getString(R.string.distance_bearing_format,
                GeoMath.formatDistance(dist), GeoMath.formatBearing(bearing)));
        txtDistanceBearing.setVisibility(View.VISIBLE);
    }

    private void resetBearing() {
        if (maplibreMap == null) return;
        CameraPosition next = new CameraPosition.Builder(maplibreMap.getCameraPosition())
                .bearing(0)
                .tilt(0)
                .build();
        maplibreMap.animateCamera(CameraUpdateFactory.newCameraPosition(next), 400);
    }

    /** Push the search bar below the status bar and lift the FAB stack above gesture nav. */
    private void applyEdgeToEdgeInsets() {
        float density = getResources().getDisplayMetrics().density;
        int searchExtraTop = (int) (8 * density);
        int fabExtraBottom = (int) (24 * density);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.searchCard),
                (v, insets) -> {
                    Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
                    ViewGroup.MarginLayoutParams lp =
                            (ViewGroup.MarginLayoutParams) v.getLayoutParams();
                    lp.topMargin = bars.top + searchExtraTop;
                    v.setLayoutParams(lp);
                    return insets;
                });

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.fabStack),
                (v, insets) -> {
                    Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
                    ViewGroup.MarginLayoutParams lp =
                            (ViewGroup.MarginLayoutParams) v.getLayoutParams();
                    lp.bottomMargin = bars.bottom + fabExtraBottom;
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
                androidx.appcompat.content.res.AppCompatResources.getDrawable(this, drawableRes);
        if (drawable == null) return null;

        int width = drawable.getIntrinsicWidth() > 0 ? drawable.getIntrinsicWidth() : 48;
        int height = drawable.getIntrinsicHeight() > 0 ? drawable.getIntrinsicHeight() : 48;

        android.graphics.Bitmap bitmap = android.graphics.Bitmap.createBitmap(width, height,
                android.graphics.Bitmap.Config.ARGB_8888);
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
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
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
        if (requestCode == LOCATION_PERMISSION_CODE
                && grantResults.length > 0
                && grantResults[0] == PackageManager.PERMISSION_GRANTED
                && maplibreMap != null) {
            maplibreMap.getStyle(style -> {
                if (style != null) enableLocationComponent(style);
            });
        }
    }

    @Override protected void onStart()  { super.onStart();  mapView.onStart();  }
    @Override protected void onResume() { super.onResume(); mapView.onResume(); }
    @Override protected void onPause()  { mapView.onPause();  super.onPause();  }
    @Override protected void onStop()   { mapView.onStop();   super.onStop();   }
    @Override public void onLowMemory() { super.onLowMemory(); mapView.onLowMemory(); }
    @Override protected void onDestroy() { mapView.onDestroy(); super.onDestroy(); }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        mapView.onSaveInstanceState(outState);
    }
}
