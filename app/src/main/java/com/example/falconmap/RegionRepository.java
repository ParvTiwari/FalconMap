package com.example.falconmap;

import android.os.Handler;
import android.os.Looper;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class RegionRepository {

    public interface ManifestCallback {
        void onResult(List<Region> regions);

        void onError(String message);
    }

    private static final String MANIFEST_URL = "http://10.0.2.2:8080/manifest.json";

    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());

    public void fetchManifest(ManifestCallback callback) {
        io.execute(() -> {
            try {
                HttpURLConnection connection =
                        (HttpURLConnection) new URL(MANIFEST_URL).openConnection();
                connection.setConnectTimeout(8000);
                connection.setReadTimeout(8000);

                StringBuilder sb = new StringBuilder();
                try (BufferedReader reader = new BufferedReader(
                        new InputStreamReader(connection.getInputStream()))) {
                    String line;
                    while ((line = reader.readLine()) != null) {
                        sb.append(line);
                    }
                }

                List<Region> regions = parse(sb.toString());
                main.post(() -> callback.onResult(regions));
            } catch (Exception e) {
                main.post(() -> callback.onError(e.getMessage()));
            }
        });
    }

    private List<Region> parse(String json) throws Exception {
        List<Region> list = new ArrayList<>();
        JSONArray arr = new JSONObject(json).getJSONArray("regions");

        for (int i = 0; i < arr.length(); i++) {
            JSONObject obj = arr.getJSONObject(i);
            Region region = new Region();
            region.id = obj.getString("id");
            region.name = obj.getString("name");
            region.url = obj.getString("url");
            region.sizeMB = obj.getInt("sizeMB");
            region.centerLat = obj.getDouble("centerLat");
            region.centerLng = obj.getDouble("centerLng");
            list.add(region);
        }

        return list;
    }
}
