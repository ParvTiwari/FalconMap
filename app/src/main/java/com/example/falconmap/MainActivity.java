package com.example.falconmap;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.BitmapFactory;
import android.os.Bundle;
<<<<<<< Updated upstream
import android.webkit.WebSettings;
import android.webkit.WebView;
=======
import android.widget.Toast;
>>>>>>> Stashed changes

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import org.maplibre.android.MapLibre;
import org.maplibre.android.camera.CameraPosition;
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
import org.maplibre.geojson.Point;

/**
 * The map screen.
 *  - Renders a vector road map (online from STYLE_URL, offline from cached regions)
 *  - Shows the user's GPS position (blue dot) — works without internet
 *  - Lets the user tap the map to drop a marker — works without internet
 *  - A button opens SearchActivity to download districts for offline use
 */
public class MainActivity extends AppCompatActivity {

<<<<<<< Updated upstream
    WebView webView;
=======
    /**
     * The map style.
     *  - Demo style below works instantly while online.
     *  - For your own offline-capable server, replace with your TileServer GL
     *    style URL, e.g. "http://192.168.1.50:8080/styles/basic/style.json"
     *  IMPORTANT: the SAME url must be used here and in the offline download
     *  (SearchActivity), or the cached tiles will not match.
     */
    public static final String STYLE_URL = "https://demotiles.maplibre.org/style.json";

    private static final int LOCATION_PERMISSION_CODE = 1001;
    private static final String MARKER_ICON_ID = "marker-icon";
    private static final String MARKER_SOURCE_ID = "marker-source";
    private static final String MARKER_LAYER_ID = "marker-layer";

    private MapView mapView;
    private MapLibreMap maplibreMap;
    private GeoJsonSource markerSource;
>>>>>>> Stashed changes

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

<<<<<<< Updated upstream
        setContentView(R.layout.activity_main);

        webView = findViewById(R.id.webView);

        WebSettings settings = webView.getSettings();

        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setAllowFileAccess(true);

        webView.loadUrl(
                "file:///android_asset/satellite-map.html"
        );
    }
=======
        // MUST be called before setContentView / inflating the MapView
        MapLibre.getInstance(this);
        setContentView(R.layout.activity_main);

        // The "Download maps" button -> opens the search screen
        findViewById(R.id.btnSearch).setOnClickListener(v ->
                startActivity(new Intent(this, SearchActivity.class)));

        mapView = findViewById(R.id.mapView);
        mapView.onCreate(savedInstanceState);
        mapView.getMapAsync(map -> {
            this.maplibreMap = map;
            map.setStyle(new Style.Builder().fromUri(STYLE_URL), style -> {
                // start camera over Indore
                map.setCameraPosition(new CameraPosition.Builder()
                        .target(new LatLng(22.7196, 75.8577))
                        .zoom(11.0)
                        .build());

                setupMarkerLayer(style);
                enableLocationComponent(style);
            });

            // tap the map to drop / move the marker
            map.addOnMapClickListener(point -> {
                updateMarker(point);
                return true;
            });
        });
    }

    /** Registers the marker icon, an (initially empty) source, and the layer. */
    private void setupMarkerLayer(@NonNull Style style) {
        android.graphics.Bitmap pin = drawableToBitmap(R.drawable.ic_pin);
        if (pin != null) {
            style.addImage(MARKER_ICON_ID, pin);
        }

        markerSource = new GeoJsonSource(MARKER_SOURCE_ID);
        style.addSource(markerSource);

        SymbolLayer layer = new SymbolLayer(MARKER_LAYER_ID, MARKER_SOURCE_ID)
                .withProperties(
                        PropertyFactory.iconImage(MARKER_ICON_ID),
                        PropertyFactory.iconAllowOverlap(true),
                        PropertyFactory.iconAnchor(Property.ICON_ANCHOR_BOTTOM));
        style.addLayer(layer);
    }

    /** Converts any drawable (including vector) to a Bitmap. */
    private android.graphics.Bitmap drawableToBitmap(int drawableRes) {
        android.graphics.drawable.Drawable drawable =
                androidx.appcompat.content.res.AppCompatResources
                        .getDrawable(this, drawableRes);
        if (drawable == null) return null;

        int width  = drawable.getIntrinsicWidth()  > 0 ? drawable.getIntrinsicWidth()  : 48;
        int height = drawable.getIntrinsicHeight() > 0 ? drawable.getIntrinsicHeight() : 48;

        android.graphics.Bitmap bitmap = android.graphics.Bitmap.createBitmap(
                width, height, android.graphics.Bitmap.Config.ARGB_8888);
        android.graphics.Canvas canvas = new android.graphics.Canvas(bitmap);
        drawable.setBounds(0, 0, canvas.getWidth(), canvas.getHeight());
        drawable.draw(canvas);
        return bitmap;
    }

    /** Moves the marker to a tapped location (markers need no network). */
    private void updateMarker(LatLng position) {
        if (markerSource == null) return;
        markerSource.setGeoJson(Feature.fromGeometry(
                Point.fromLngLat(position.getLongitude(), position.getLatitude())));
    }

    /** Enables the blue GPS dot. GPS hardware works fully offline. */
    private void enableLocationComponent(@NonNull Style style) {
        if (ContextCompat.checkSelfPermission(this,
                Manifest.permission.ACCESS_FINE_LOCATION)
                != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this,
                    new String[]{Manifest.permission.ACCESS_FINE_LOCATION},
                    LOCATION_PERMISSION_CODE);
            return;
        }
        if (maplibreMap == null) return;

        LocationComponent lc = maplibreMap.getLocationComponent();
        lc.activateLocationComponent(
                LocationComponentActivationOptions.builder(this, style).build());
        lc.setLocationComponentEnabled(true);
        lc.setCameraMode(CameraMode.TRACKING);   // camera follows the user
        lc.setRenderMode(RenderMode.COMPASS);    // dot + heading wedge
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

    // ---- MapView lifecycle: every one of these is mandatory ----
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
>>>>>>> Stashed changes
}