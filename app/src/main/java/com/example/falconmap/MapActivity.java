package com.example.falconmap;

import android.os.Bundle;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;

import org.maplibre.android.MapLibre;
import org.maplibre.android.camera.CameraPosition;
import org.maplibre.android.geometry.LatLng;
import org.maplibre.android.maps.MapLibreMap;
import org.maplibre.android.maps.MapView;
import org.maplibre.android.maps.Style;

import java.util.Locale;

public class MapActivity extends AppCompatActivity {

    private MapView mapView;
    private MapLibreMap maplibreMap;
    private TextView tvCoords;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        MapLibre.getInstance(this);
        setContentView(R.layout.activity_main);

        double lat = getIntent().getDoubleExtra(MainActivity.EXTRA_CENTER_LAT, 22.7196);
        double lng = getIntent().getDoubleExtra(MainActivity.EXTRA_CENTER_LNG, 75.8577);

        tvCoords = findViewById(R.id.tvCoords);
        tvCoords.setText(String.format(Locale.US, "%.5f, %.5f", lat, lng));

        mapView = findViewById(R.id.mapView);
        mapView.onCreate(savedInstanceState);
        mapView.getMapAsync(map -> {
            this.maplibreMap = map;
            map.setStyle(new Style.Builder().fromUri(MainActivity.STYLE_URL), style -> {
                map.setCameraPosition(new CameraPosition.Builder()
                        .target(new LatLng(lat, lng))
                        .zoom(13.0)
                        .build());
            });

            map.addOnCameraMoveListener(() -> {
                LatLng target = map.getCameraPosition().target;
                tvCoords.setText(String.format(Locale.US, "%.5f, %.5f", 
                        target.getLatitude(), target.getLongitude()));
            });
        });

        setupActions();
    }

    private void setupActions() {
        findViewById(R.id.btnSearch).setOnClickListener(v -> finish());
        findViewById(R.id.btnMark).setOnClickListener(v -> 
                Toast.makeText(this, "Waypoint marked", Toast.LENGTH_SHORT).show());
        findViewById(R.id.btnTrack).setOnClickListener(v -> 
                Toast.makeText(this, "Tracking active", Toast.LENGTH_SHORT).show());
        findViewById(R.id.btnMeasure).setOnClickListener(v -> 
                Toast.makeText(this, "Ruler active", Toast.LENGTH_SHORT).show());
        findViewById(R.id.btnClear).setOnClickListener(v -> 
                Toast.makeText(this, "Cleared", Toast.LENGTH_SHORT).show());
    }

    @Override protected void onStart()  { super.onStart();  mapView.onStart();  }
    @Override protected void onResume() { super.onResume(); mapView.onResume(); }
    @Override protected void onPause()  { mapView.onPause();  super.onPause();  }
    @Override protected void onStop()   { mapView.onStop();   super.onStop();   }
    @Override public void onLowMemory() { super.onLowMemory(); mapView.onLowMemory(); }
    @Override protected void onDestroy() { mapView.onDestroy(); super.onDestroy(); }
    @Override protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        mapView.onSaveInstanceState(outState);
    }
}
