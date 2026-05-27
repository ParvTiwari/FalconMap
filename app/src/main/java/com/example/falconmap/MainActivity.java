package com.example.falconmap;

import android.Manifest;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.location.Location;
import android.location.LocationManager;
import android.os.Bundle;
import android.os.Looper;
import android.provider.Settings;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.Toast;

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
import org.maplibre.android.location.engine.LocationEngine;
import org.maplibre.android.location.engine.LocationEngineCallback;
import org.maplibre.android.location.engine.LocationEngineRequest;
import org.maplibre.android.location.engine.LocationEngineResult;
import org.maplibre.android.location.modes.CameraMode;
import org.maplibre.android.location.modes.RenderMode;
import org.maplibre.android.maps.MapLibreMap;
import org.maplibre.android.maps.MapView;
import org.maplibre.android.maps.Style;
import org.maplibre.android.style.layers.LineLayer;
import org.maplibre.android.style.layers.Property;
import org.maplibre.android.style.layers.PropertyFactory;
import org.maplibre.android.style.layers.SymbolLayer;
import org.maplibre.android.style.sources.GeoJsonSource;
import org.maplibre.geojson.Feature;
import org.maplibre.geojson.FeatureCollection;
import org.maplibre.geojson.LineString;
import org.maplibre.geojson.Point;

import java.util.ArrayList;
import java.util.List;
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
    private static final String TRACK_SOURCE_ID = "track-source";
    private static final String TRACK_LAYER_ID = "track-layer";
    private static final String RULER_SOURCE_ID = "ruler-source";
    private static final String RULER_LAYER_ID = "ruler-layer";

    private static final String PREFS = "falconmap_prefs";
    private static final String KEY_COORD_FORMAT = "coord_format";

    private MapView mapView;
    private MapLibreMap maplibreMap;
    private GeoJsonSource markerSource;
    private GeoJsonSource trackSource;
    private GeoJsonSource rulerSource;

    private TextView txtCoords;
    private TextView txtDistanceBearing;
    private LatLng selectedMarker;
    private CoordinateFormatter.Format coordFormat = CoordinateFormatter.Format.DECIMAL;

    private final List<Feature> markerFeatures = new ArrayList<>();
    private final List<Feature> rulerMarkers = new ArrayList<>();
    private final List<Point> trackPoints = new ArrayList<>();
    private final List<Point> measurePoints = new ArrayList<>();
    private boolean isTracking = false;
    private boolean isMeasuring = false;
    private boolean isMarking = false;

    private LocationEngine trackingEngine;
    private final LocationEngineCallback<LocationEngineResult> trackingCallback =
            new LocationEngineCallback<LocationEngineResult>() {
                @Override
                public void onSuccess(LocationEngineResult result) {
                    if (!isTracking || result == null) return;
                    Location loc = result.getLastLocation();
                    if (loc == null) return;
                    Point next = Point.fromLngLat(loc.getLongitude(), loc.getLatitude());
                    if (!trackPoints.isEmpty()) {
                        Point last = trackPoints.get(trackPoints.size() - 1);
                        if (last.latitude() == next.latitude()
                                && last.longitude() == next.longitude()) {
                            return;
                        }
                    }
                    trackPoints.add(next);
                    updateTrackSource();
                }

                @Override
                public void onFailure(@NonNull Exception exception) {
                    // GPS update failed — next callback may succeed.
                }
            };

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
        setupActionButtons();

        mapView = findViewById(R.id.mapView);
        mapView.onCreate(savedInstanceState);
        mapView.getMapAsync(map -> {
            this.maplibreMap = map;
            map.getUiSettings().setCompassEnabled(false);
            map.setStyle(new Style.Builder().fromUri(STYLE_URL), style -> {
                map.setCameraPosition(new CameraPosition.Builder()
                        .target(new LatLng(22.7196, 75.8577))
                        .zoom(11.0)
                        .build());
                setupMarkerLayer(style);
                setupTrackLayer(style);
                setupRulerLayer(style);
                enableLocationComponent(style);
                refreshCoordCard();
            });

            map.addOnCameraMoveListener(() -> {
                fabCompass.setRotation((float) -map.getCameraPosition().bearing);
                if (selectedMarker == null) refreshCoordCard();
            });

            map.addOnMapClickListener(point -> {
                if (isMeasuring) {
                    addMeasurePoint(point);
                    return true;
                }
                if (isMarking) {
                    dropMarker(point);
                    return true;
                }
                // No tactical mode active — peer's default: drop a single
                // selectedMarker for the distance/bearing readout.
                selectedMarker = point;
                updateMarkerSource();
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

        coordCard.setOnClickListener(v -> {
            if (selectedMarker == null) {
                Toast.makeText(this,
                        getString(R.string.coord_card_long_press_hint),
                        Toast.LENGTH_SHORT).show();
                return;
            }
            selectedMarker = null;
            updateMarkerSource();
            refreshCoordCard();
        });
    }

    private void setupActionButtons() {
        findViewById(R.id.btnMark).setOnClickListener(v -> {
            isMarking = !isMarking;
            if (isMarking && isMeasuring) {
                isMeasuring = false;
                setButtonActive(R.id.btnMeasure, false);
            }
            setButtonActive(R.id.btnMark, isMarking);
            Toast.makeText(this,
                    isMarking ? "Marker mode: tap the map to place a marker"
                              : "Marker mode off",
                    Toast.LENGTH_SHORT).show();
        });

        findViewById(R.id.btnClear).setOnClickListener(v -> {
            markerFeatures.clear();
            rulerMarkers.clear();
            trackPoints.clear();
            measurePoints.clear();
            selectedMarker = null;
            isTracking = false;
            isMeasuring = false;
            isMarking = false;
            stopTrackingUpdates();
            updateMarkerSource();
            updateTrackSource();
            updateRulerSource();
            setButtonActive(R.id.btnTrack, false);
            setButtonActive(R.id.btnMeasure, false);
            setButtonActive(R.id.btnMark, false);
            refreshCoordCard();
            Toast.makeText(this, "All tactical overlays cleared", Toast.LENGTH_SHORT).show();
        });

        findViewById(R.id.btnTrack).setOnClickListener(v -> {
            if (!isTracking) {
                if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                        != PackageManager.PERMISSION_GRANTED) {
                    ActivityCompat.requestPermissions(this,
                            new String[]{Manifest.permission.ACCESS_FINE_LOCATION,
                                    Manifest.permission.ACCESS_COARSE_LOCATION},
                            LOCATION_PERMISSION_CODE);
                    return;
                }
                if (!ensureDeviceLocationOn()) return;
            }
            isTracking = !isTracking;
            setButtonActive(R.id.btnTrack, isTracking);
            if (isTracking) {
                startTrackingUpdates();
                Toast.makeText(this, "Tracking your GPS position", Toast.LENGTH_SHORT).show();
            } else {
                stopTrackingUpdates();
                Toast.makeText(this, "Tracking stopped", Toast.LENGTH_SHORT).show();
            }
        });

        findViewById(R.id.btnMeasure).setOnClickListener(v -> {
            isMeasuring = !isMeasuring;
            if (isMeasuring) {
                // Fresh ruler session — discard any previous measurement.
                measurePoints.clear();
                rulerMarkers.clear();
                updateRulerSource();
                updateMarkerSource();
                if (isMarking) {
                    isMarking = false;
                    setButtonActive(R.id.btnMark, false);
                }
            }
            setButtonActive(R.id.btnMeasure, isMeasuring);
            Toast.makeText(this,
                    isMeasuring ? "Ruler: tap two points to measure distance"
                                : "Ruler deactivated",
                    Toast.LENGTH_SHORT).show();
        });
    }

    private void setButtonActive(int viewId, boolean active) {
        findViewById(viewId).setBackgroundTintList(ContextCompat.getColorStateList(this,
                active ? R.color.tactical_accent : R.color.tactical_panel));
    }

    /**
     * Refresh the top-left coord card.
     *  - With no marker: live map-centre coordinates in the active format.
     *  - With a marker: marker coords plus distance + bearing from current GPS fix.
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

    /** Push the search bar below the status bar, lift the FABs and action panel above gesture nav. */
    private void applyEdgeToEdgeInsets() {
        float density = getResources().getDisplayMetrics().density;
        int searchExtraTop = (int) (8 * density);
        int actionExtraBottom = (int) (12 * density);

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
                    // Sit above the bottom action panel (panel + buffer).
                    lp.bottomMargin = bars.bottom + (int) (110 * density);
                    v.setLayoutParams(lp);
                    return insets;
                });

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.bottomActionPanel),
                (v, insets) -> {
                    Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
                    ViewGroup.MarginLayoutParams lp =
                            (ViewGroup.MarginLayoutParams) v.getLayoutParams();
                    lp.bottomMargin = bars.bottom + actionExtraBottom;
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
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this,
                    new String[]{Manifest.permission.ACCESS_FINE_LOCATION,
                            Manifest.permission.ACCESS_COARSE_LOCATION},
                    LOCATION_PERMISSION_CODE);
            return;
        }
        if (!ensureDeviceLocationOn()) return;
        LocationComponent lc = maplibreMap.getLocationComponent();
        if (!lc.isLocationComponentActivated() || !lc.isLocationComponentEnabled()) {
            maplibreMap.getStyle(style -> {
                if (style != null) enableLocationComponent(style);
            });
            Toast.makeText(this, "Acquiring GPS fix...", Toast.LENGTH_SHORT).show();
            return;
        }
        lc.setCameraMode(CameraMode.TRACKING);
        Location last = lc.getLastKnownLocation();
        if (last != null) {
            flyTo(new LatLng(last.getLatitude(), last.getLongitude()), 16.0);
            return;
        }
        LocationEngine engine = lc.getLocationEngine();
        if (engine == null) {
            Toast.makeText(this, "Acquiring GPS fix...", Toast.LENGTH_SHORT).show();
            return;
        }
        try {
            engine.getLastLocation(new LocationEngineCallback<LocationEngineResult>() {
                @Override
                public void onSuccess(LocationEngineResult result) {
                    Location loc = result == null ? null : result.getLastLocation();
                    if (loc != null && maplibreMap != null) {
                        flyTo(new LatLng(loc.getLatitude(), loc.getLongitude()), 16.0);
                    } else {
                        Toast.makeText(MainActivity.this,
                                "GPS fix not available yet", Toast.LENGTH_SHORT).show();
                    }
                }

                @Override
                public void onFailure(@NonNull Exception exception) {
                    Toast.makeText(MainActivity.this, "GPS unavailable",
                            Toast.LENGTH_SHORT).show();
                }
            });
        } catch (SecurityException ignored) {
            Toast.makeText(this, "Location permission missing", Toast.LENGTH_SHORT).show();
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

    private void setupTrackLayer(@NonNull Style style) {
        trackSource = new GeoJsonSource(TRACK_SOURCE_ID);
        style.addSource(trackSource);

        LineLayer layer = new LineLayer(TRACK_LAYER_ID, TRACK_SOURCE_ID)
                .withProperties(
                        PropertyFactory.lineColor(ContextCompat.getColor(this, R.color.tactical_accent)),
                        PropertyFactory.lineWidth(4f),
                        PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
                        PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND));
        style.addLayer(layer);
    }

    private void setupRulerLayer(@NonNull Style style) {
        rulerSource = new GeoJsonSource(RULER_SOURCE_ID);
        style.addSource(rulerSource);

        LineLayer layer = new LineLayer(RULER_LAYER_ID, RULER_SOURCE_ID)
                .withProperties(
                        PropertyFactory.lineColor(ContextCompat.getColor(this, R.color.tactical_error)),
                        PropertyFactory.lineWidth(3f),
                        PropertyFactory.lineDasharray(new Float[]{2f, 2f}),
                        PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
                        PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND));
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

    private void dropMarker(LatLng position) {
        markerFeatures.add(Feature.fromGeometry(
                Point.fromLngLat(position.getLongitude(), position.getLatitude())));
        updateMarkerSource();
    }

    /** Build the combined feature collection: selected pin + tactical markers + ruler endpoints. */
    private void updateMarkerSource() {
        if (markerSource == null) return;
        List<Feature> all = new ArrayList<>(
                markerFeatures.size() + rulerMarkers.size() + 1);
        if (selectedMarker != null) {
            all.add(Feature.fromGeometry(Point.fromLngLat(
                    selectedMarker.getLongitude(), selectedMarker.getLatitude())));
        }
        all.addAll(markerFeatures);
        all.addAll(rulerMarkers);
        markerSource.setGeoJson(FeatureCollection.fromFeatures(all));
    }

    private void updateTrackSource() {
        if (trackSource == null) return;
        if (trackPoints.size() >= 2) {
            trackSource.setGeoJson(LineString.fromLngLats(trackPoints));
        } else {
            trackSource.setGeoJson(FeatureCollection.fromFeatures(new ArrayList<>()));
        }
    }

    private void updateRulerSource() {
        if (rulerSource == null) return;
        if (measurePoints.size() == 2) {
            rulerSource.setGeoJson(LineString.fromLngLats(measurePoints));
        } else {
            rulerSource.setGeoJson(FeatureCollection.fromFeatures(new ArrayList<>()));
        }
    }

    private void addMeasurePoint(LatLng point) {
        if (measurePoints.size() >= 2) {
            Toast.makeText(this,
                    "Ruler already has 2 points — press CLR to reset",
                    Toast.LENGTH_SHORT).show();
            return;
        }
        Point p = Point.fromLngLat(point.getLongitude(), point.getLatitude());
        measurePoints.add(p);
        rulerMarkers.add(Feature.fromGeometry(p));
        updateMarkerSource();
        updateRulerSource();

        if (measurePoints.size() == 2) {
            double distKm = calculateDistance(measurePoints.get(0), measurePoints.get(1));
            String msg = distKm < 1.0
                    ? String.format(Locale.US, "Distance: %.0f m", distKm * 1000)
                    : String.format(Locale.US, "Distance: %.2f km", distKm);
            Toast.makeText(this, msg, Toast.LENGTH_LONG).show();
        }
    }

    private double calculateDistance(Point p1, Point p2) {
        double R = 6371;
        double dLat = Math.toRadians(p2.latitude() - p1.latitude());
        double dLon = Math.toRadians(p2.longitude() - p1.longitude());
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2) +
                Math.cos(Math.toRadians(p1.latitude())) * Math.cos(Math.toRadians(p2.latitude())) *
                        Math.sin(dLon / 2) * Math.sin(dLon / 2);
        double c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
        return R * c;
    }

    private void startTrackingUpdates() {
        if (maplibreMap == null) return;
        LocationComponent lc = maplibreMap.getLocationComponent();
        if (!lc.isLocationComponentActivated()) return;
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                != PackageManager.PERMISSION_GRANTED) {
            Toast.makeText(this, "Location permission required for tracking",
                    Toast.LENGTH_SHORT).show();
            return;
        }

        trackingEngine = lc.getLocationEngine();
        if (trackingEngine == null) return;

        LocationEngineRequest req = new LocationEngineRequest.Builder(2000L)
                .setPriority(LocationEngineRequest.PRIORITY_HIGH_ACCURACY)
                .setFastestInterval(1000L)
                .build();
        try {
            trackingEngine.requestLocationUpdates(req, trackingCallback, Looper.getMainLooper());
            Location last = lc.getLastKnownLocation();
            if (last != null) {
                trackPoints.add(Point.fromLngLat(last.getLongitude(), last.getLatitude()));
                updateTrackSource();
            }
        } catch (SecurityException ignored) {
            // Permission revoked between checks — silently abort.
        }
    }

    private void stopTrackingUpdates() {
        if (trackingEngine != null) {
            trackingEngine.removeLocationUpdates(trackingCallback);
        }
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
        LocationEngineRequest engineRequest = new LocationEngineRequest.Builder(1000L)
                .setPriority(LocationEngineRequest.PRIORITY_HIGH_ACCURACY)
                .setFastestInterval(500L)
                .build();
        lc.activateLocationComponent(
                LocationComponentActivationOptions.builder(this, style)
                        .useDefaultLocationEngine(true)
                        .locationEngineRequest(engineRequest)
                        .build());
        lc.setLocationComponentEnabled(true);
        lc.setCameraMode(CameraMode.TRACKING);
        lc.setRenderMode(RenderMode.COMPASS);
    }

    /** Returns true if device location services are on; otherwise prompts the user. */
    private boolean ensureDeviceLocationOn() {
        LocationManager lm = (LocationManager) getSystemService(LOCATION_SERVICE);
        boolean on = lm != null && (lm.isProviderEnabled(LocationManager.GPS_PROVIDER)
                || lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER));
        if (!on) {
            Toast.makeText(this,
                    "Enable Location on your phone to use GPS",
                    Toast.LENGTH_LONG).show();
            try {
                startActivity(new Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS));
            } catch (Exception ignored) { }
        }
        return on;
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
        stopTrackingUpdates();
        mapView.onDestroy();
        super.onDestroy();
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        mapView.onSaveInstanceState(outState);
    }
}
