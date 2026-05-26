package com.example.falconmap;

import android.os.Handler;
import android.os.Looper;

import org.json.JSONArray;
import org.json.JSONObject;
import org.maplibre.android.geometry.LatLng;
import org.maplibre.android.geometry.LatLngBounds;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;

/**
 * Live place search backed by Nominatim (OpenStreetMap). Requires internet —
 * the caller should fall back to the downloaded-maps list when offline.
 */
public class GeocodingService {

    private static final String BASE = "https://nominatim.openstreetmap.org/search";
    private static final String USER_AGENT = "FalconMap-Android/1.0 (offline-map)";
    private static final Executor IO = Executors.newSingleThreadExecutor();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    public interface Callback {
        void onResults(List<District> results);
        void onError(String message);
    }

    public static void search(String query, Callback cb) {
        IO.execute(() -> {
            HttpURLConnection conn = null;
            try {
                String url = BASE
                        + "?format=jsonv2&limit=12&addressdetails=1&q="
                        + URLEncoder.encode(query, "UTF-8");
                conn = (HttpURLConnection) new URL(url).openConnection();
                conn.setRequestProperty("User-Agent", USER_AGENT);
                conn.setRequestProperty("Accept-Language", "en");
                conn.setConnectTimeout(8000);
                conn.setReadTimeout(10000);

                int code = conn.getResponseCode();
                if (code != 200) {
                    postError(cb, "HTTP " + code);
                    return;
                }

                StringBuilder sb = new StringBuilder();
                try (BufferedReader r = new BufferedReader(
                        new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = r.readLine()) != null) sb.append(line);
                }

                JSONArray arr = new JSONArray(sb.toString());
                List<District> out = new ArrayList<>();
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject o = arr.getJSONObject(i);
                    double lat = o.getDouble("lat");
                    double lon = o.getDouble("lon");
                    String displayName = o.optString("display_name", "");
                    String name = displayName.isEmpty() ? "Unknown" : displayName.split(",")[0].trim();

                    LatLngBounds bounds;
                    JSONArray bbox = o.optJSONArray("boundingbox");
                    if (bbox != null && bbox.length() == 4) {
                        double south = Double.parseDouble(bbox.getString(0));
                        double north = Double.parseDouble(bbox.getString(1));
                        double west = Double.parseDouble(bbox.getString(2));
                        double east = Double.parseDouble(bbox.getString(3));
                        bounds = LatLngBounds.from(north, east, south, west);
                    } else {
                        double d = 0.05;
                        bounds = LatLngBounds.from(lat + d, lon + d, lat - d, lon - d);
                    }
                    out.add(new District(name, displayName, bounds, new LatLng(lat, lon)));
                }
                MAIN.post(() -> cb.onResults(out));
            } catch (Exception e) {
                postError(cb, e.getMessage() != null ? e.getMessage() : "Network error");
            } finally {
                if (conn != null) conn.disconnect();
            }
        });
    }

    private static void postError(Callback cb, String msg) {
        MAIN.post(() -> cb.onError(msg));
    }
}
