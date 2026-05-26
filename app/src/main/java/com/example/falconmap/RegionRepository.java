package com.example.falconmap;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedInputStream;
import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class RegionRepository {

    public interface ManifestCallback {
        void onResult(List<Region> regions);

        void onError(String message);
    }

    private static final String LOCAL_MANIFEST_ASSET = "regions-manifest.json";
    private static final List<String> MANIFEST_URLS = Arrays.asList(
            "http://10.0.2.2:8080/manifest.json",
            "http://127.0.0.1:8080/manifest.json"
    );

    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());

    public void fetchManifest(Context context, ManifestCallback callback) {
        io.execute(() -> {
            try {
                String manifestJson = null;
                Exception remoteError = null;

                for (String manifestUrl : MANIFEST_URLS) {
                    try {
                        manifestJson = fetchRemoteManifest(manifestUrl);
                        if (manifestJson != null) {
                            break;
                        }
                    } catch (Exception e) {
                        remoteError = e;
                    }
                }

                if (manifestJson == null) {
                    manifestJson = loadBundledManifest(context);
                }

                List<Region> regions = parse(manifestJson);
                main.post(() -> callback.onResult(regions));
            } catch (Exception e) {
                main.post(() -> callback.onError(
                        e.getMessage() != null ? e.getMessage() : "Unable to load regions"));
            }
        });
    }

    private String fetchRemoteManifest(String manifestUrl) throws Exception {
        HttpURLConnection connection = (HttpURLConnection) new URL(manifestUrl).openConnection();
        connection.setConnectTimeout(3000);
        connection.setReadTimeout(3000);
        connection.setRequestProperty("Accept", "application/json");

        try {
            int responseCode = connection.getResponseCode();
            if (responseCode != HttpURLConnection.HTTP_OK) {
                throw new IllegalStateException("Manifest request failed: HTTP " + responseCode);
            }
            return readAll(connection.getInputStream());
        } finally {
            connection.disconnect();
        }
    }

    private String loadBundledManifest(Context context) throws Exception {
        try (InputStream inputStream = new BufferedInputStream(
                context.getAssets().open(LOCAL_MANIFEST_ASSET))) {
            return readAll(inputStream);
        }
    }

    private String readAll(InputStream inputStream) throws Exception {
        StringBuilder sb = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(inputStream, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                sb.append(line);
            }
        }
        return sb.toString();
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
