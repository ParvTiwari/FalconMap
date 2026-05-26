package com.example.falconmap;

import android.content.Context;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONObject;
import org.maplibre.android.geometry.LatLng;
import org.maplibre.android.geometry.LatLngBounds;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Loads the bundled districts.json asset into a list of District objects.
 * This list works offline because it ships inside the APK.
 */
public class DistrictRepository {

    private static final String TAG = "DistrictRepository";
    private static final String ASSET_FILE = "districts.json";

    public static List<District> loadDistricts(Context context) {
        List<District> result = new ArrayList<>();
        try {
            String json = readAsset(context, ASSET_FILE);
            JSONArray array = new JSONArray(json);
            for (int i = 0; i < array.length(); i++) {
                JSONObject o = array.getJSONObject(i);

                LatLng sw = new LatLng(o.getDouble("swLat"), o.getDouble("swLng"));
                LatLng ne = new LatLng(o.getDouble("neLat"), o.getDouble("neLng"));
                LatLngBounds bounds = LatLngBounds.from(
                        ne.getLatitude(), ne.getLongitude(),
                        sw.getLatitude(), sw.getLongitude());

                LatLng center = new LatLng(
                        o.getDouble("centerLat"), o.getDouble("centerLng"));

                result.add(new District(o.getString("name"), bounds, center));
            }
        } catch (Exception e) {
            Log.e(TAG, "Failed to load districts.json", e);
        }
        return result;
    }

    private static String readAsset(Context context, String fileName) throws Exception {
        StringBuilder sb = new StringBuilder();
        try (InputStream is = context.getAssets().open(fileName);
             BufferedReader reader = new BufferedReader(
                     new InputStreamReader(is, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                sb.append(line);
            }
        }
        return sb.toString();
    }
}
