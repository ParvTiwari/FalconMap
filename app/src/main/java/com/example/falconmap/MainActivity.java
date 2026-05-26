package com.example.falconmap;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import org.osmdroid.config.Configuration;
import org.osmdroid.tileprovider.tilesource.TileSourceFactory;
import org.osmdroid.util.GeoPoint;
import org.osmdroid.views.MapView;
import org.osmdroid.views.overlay.Marker;

import java.io.File;

public class MainActivity extends AppCompatActivity {

    private static final int PERMISSION_REQUEST_CODE = 100;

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
        checkPermissions();
    }

    private void checkPermissions() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this,
                    new String[]{Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.WRITE_EXTERNAL_STORAGE},
                    PERMISSION_REQUEST_CODE);
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == PERMISSION_REQUEST_CODE) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                Toast.makeText(this, "Permissions granted", Toast.LENGTH_SHORT).show();
            } else {
                Toast.makeText(this, "Permissions denied", Toast.LENGTH_SHORT).show();
            }
        }
    }

    private void initViews() {
        mapView = findViewById(R.id.mapView);
        tvCoordinates = findViewById(R.id.tvCoordinates);
        chipGps = findViewById(R.id.chipGps);
        chipMapPack = findViewById(R.id.chipMapPack);
    }

    private void setupMap() {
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

        GeoPoint center = new GeoPoint(22.7196, 75.8577);
        mapView.getController().setCenter(center);

        Marker marker = new Marker(mapView);
        marker.setPosition(center);
        marker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM);
        marker.setTitle("Preview");
        mapView.getOverlays().clear();
        mapView.getOverlays().add(marker);
        tvCoordinates.setText("22.7196, 75.8577");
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

        btnLayers.setOnClickListener(v -> {
            Intent intent = new Intent(this, RegionListActivity.class);
            startActivity(intent);
        });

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
        chipMapPack.setText("MAP: SATELLITE VIEW");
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
