package com.example.falconmap;

import android.os.Bundle;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import org.osmdroid.config.Configuration;
import org.osmdroid.tileprovider.tilesource.TileSourceFactory;
import org.osmdroid.util.GeoPoint;
import org.osmdroid.views.MapView;
import org.osmdroid.views.overlay.Marker;

import java.io.File;

public class MapActivity extends AppCompatActivity {

    private MapView mapView;
    private TextView tvCoordinates;
    private TextView chipGps;
    private TextView chipMapPack;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        initViews();
        setupMap();
        setupActions();
        showDummyStatus();
    }

    private void initViews() {
        mapView = findViewById(R.id.mapView);
        tvCoordinates = findViewById(R.id.tvCoordinates);
        chipGps = findViewById(R.id.chipGps);
        chipMapPack = findViewById(R.id.chipMapPack);
    }

    private void setupMap() {
        double lat = getIntent().getDoubleExtra("lat", 22.7196);
        double lng = getIntent().getDoubleExtra("lng", 75.8577);
        Configuration.getInstance().setUserAgentValue(getPackageName());
        File osmdroidTileCache = new File(getCacheDir(), "osmdroid");
        Configuration.getInstance().setOsmdroidTileCache(osmdroidTileCache);

        mapView.setTileSource(TileSourceFactory.MAPNIK);
        mapView.setMultiTouchControls(true);
        mapView.setBuiltInZoomControls(false);
        mapView.getController().setZoom(12.0);

        org.osmdroid.views.overlay.compass.CompassOverlay compassOverlay = new org.osmdroid.views.overlay.compass.CompassOverlay(this, mapView);
        compassOverlay.enableCompass();
        mapView.getOverlays().add(compassOverlay);

        org.osmdroid.views.overlay.ScaleBarOverlay scaleBarOverlay = new org.osmdroid.views.overlay.ScaleBarOverlay(mapView);
        mapView.getOverlays().add(scaleBarOverlay);

        GeoPoint center = new GeoPoint(lat, lng);
        mapView.getController().setCenter(center);

        Marker marker = new Marker(mapView);
        marker.setPosition(center);
        marker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM);
        marker.setTitle("Selected region");
        mapView.getOverlays().clear();
        mapView.getOverlays().add(marker);

        tvCoordinates.setText(lat + ", " + lng);
    }

    private void setupActions() {
        ImageButton btnMyLocation = findViewById(R.id.btnMyLocation);
        ImageButton btnCompass = findViewById(R.id.btnCompass);
        ImageButton btnLayers = findViewById(R.id.btnLayers);

        Button btnAddMarker = findViewById(R.id.btnAddMarker);
        Button btnTrack = findViewById(R.id.btnTrack);
        Button btnMeasure = findViewById(R.id.btnMeasure);
        Button btnCoords = findViewById(R.id.btnCoords);

        btnMyLocation.setOnClickListener(v ->
                Toast.makeText(this, "My Location clicked", Toast.LENGTH_SHORT).show());

        btnCompass.setOnClickListener(v ->
                Toast.makeText(this, "Compass clicked", Toast.LENGTH_SHORT).show());

        btnLayers.setOnClickListener(v ->
                Toast.makeText(this, "Layers clicked", Toast.LENGTH_SHORT).show());

        btnAddMarker.setOnClickListener(v ->
                Toast.makeText(this, "Add Marker clicked", Toast.LENGTH_SHORT).show());

        btnTrack.setOnClickListener(v ->
                Toast.makeText(this, "Track clicked", Toast.LENGTH_SHORT).show());

        btnMeasure.setOnClickListener(v ->
                Toast.makeText(this, "Measure clicked", Toast.LENGTH_SHORT).show());

        btnCoords.setOnClickListener(v ->
                Toast.makeText(this, "Coordinates clicked", Toast.LENGTH_SHORT).show());
    }

    private void showDummyStatus() {
        chipGps.setText("GPS: READY");
        chipMapPack.setText("MAP: ONLINE PREVIEW");
    }

    @Override
    protected void onResume() {
        super.onResume();
        mapView.onResume();
    }

    @Override
    protected void onPause() {
        mapView.onPause();
        super.onPause();
    }
}
