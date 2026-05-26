package com.example.falconmap;

import android.os.Bundle;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

public class MapActivity extends AppCompatActivity {

    private WebView webView;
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
        webView = findViewById(R.id.webView);
        tvCoordinates = findViewById(R.id.tvCoordinates);
        chipGps = findViewById(R.id.chipGps);
        chipMapPack = findViewById(R.id.chipMapPack);
    }

    private void setupMap() {
        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setAllowFileAccess(true);
        settings.setAllowContentAccess(true);
        settings.setBuiltInZoomControls(false);
        settings.setDisplayZoomControls(false);

        webView.loadUrl("file:///android_asset/satellite-map.html");

        double lat = getIntent().getDoubleExtra("lat", 22.7196);
        double lng = getIntent().getDoubleExtra("lng", 75.8577);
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
        chipMapPack.setText("MAP: PREVIEW");
    }

    @Override
    protected void onResume() {
        super.onResume();
        webView.onResume();
    }

    @Override
    protected void onPause() {
        webView.onPause();
        super.onPause();
    }
}
