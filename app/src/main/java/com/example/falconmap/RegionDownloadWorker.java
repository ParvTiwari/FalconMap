package com.example.falconmap;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.work.Data;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.RandomAccessFile;
import java.net.HttpURLConnection;
import java.net.URL;

public class RegionDownloadWorker extends Worker {
    public static final String KEY_REGION_ID = "region_id";
    public static final String KEY_REGION_NAME = "region_name";
    public static final String KEY_REGION_URL = "region_url";
    public static final String KEY_PROGRESS = "progress";
    public static final String KEY_ERROR = "error";

    public RegionDownloadWorker(@NonNull Context context, @NonNull WorkerParameters params) {
        super(context, params);
    }

    @NonNull
    @Override
    public Result doWork() {
        String regionId = getInputData().getString(KEY_REGION_ID);
        String regionName = getInputData().getString(KEY_REGION_NAME);
        String regionUrl = getInputData().getString(KEY_REGION_URL);

        if (regionId == null || regionName == null || regionUrl == null) {
            return Result.failure(new Data.Builder()
                    .putString(KEY_ERROR, "Missing region metadata")
                    .build());
        }

        File regionDir = getApplicationContext().getExternalFilesDir("regions");
        if (regionDir == null) {
            return Result.failure(new Data.Builder()
                    .putString(KEY_ERROR, "Storage unavailable")
                    .build());
        }

        if (!regionDir.exists() && !regionDir.mkdirs()) {
            return Result.failure(new Data.Builder()
                    .putString(KEY_ERROR, "Could not create storage folder")
                    .build());
        }

        File target = new File(regionDir, regionId + ".mbtiles");
        File part = new File(regionDir, regionId + ".mbtiles.part");

        try {
            long existingBytes = part.exists() ? part.length() : 0L;
            HttpURLConnection connection = (HttpURLConnection) new URL(regionUrl).openConnection();
            connection.setConnectTimeout(10000);
            connection.setReadTimeout(15000);
            connection.setRequestProperty("Accept-Encoding", "identity");
            if (existingBytes > 0L) {
                connection.setRequestProperty("Range", "bytes=" + existingBytes + "-");
            }

            int responseCode = connection.getResponseCode();
            boolean isResume = responseCode == HttpURLConnection.HTTP_PARTIAL && existingBytes > 0L;
            if (!(responseCode == HttpURLConnection.HTTP_OK
                    || responseCode == HttpURLConnection.HTTP_PARTIAL)) {
                return Result.retry();
            }

            long contentLength = connection.getContentLengthLong();
            long totalBytes = isResume ? existingBytes + contentLength : contentLength;

            if (!isResume && existingBytes > 0L && part.exists() && !part.delete()) {
                return Result.failure(new Data.Builder()
                        .putString(KEY_ERROR, "Could not reset partial file")
                        .build());
            }

            if (part.exists() || part.createNewFile()) {
                if (isResume) {
                    downloadWithResume(connection, part, existingBytes, totalBytes);
                } else {
                    downloadFresh(connection, part, totalBytes);
                }
            }

            if (target.exists() && !target.delete()) {
                return Result.failure(new Data.Builder()
                        .putString(KEY_ERROR, "Could not replace old file")
                        .build());
            }

            if (!part.renameTo(target)) {
                return Result.failure(new Data.Builder()
                        .putString(KEY_ERROR, "Could not finalize download")
                        .build());
            }

            setProgressAsync(new Data.Builder().putInt(KEY_PROGRESS, 100).build());
            return Result.success();
        } catch (Exception e) {
            return Result.retry();
        }
    }

    private void downloadFresh(HttpURLConnection connection, File part, long totalBytes)
            throws Exception {
        try (InputStream in = connection.getInputStream();
             FileOutputStream out = new FileOutputStream(part, false)) {
            streamToFile(in, out, 0L, totalBytes);
        }
    }

    private void downloadWithResume(HttpURLConnection connection, File part,
                                    long existingBytes, long totalBytes) throws Exception {
        try (InputStream in = connection.getInputStream();
             RandomAccessFile out = new RandomAccessFile(part, "rw")) {
            out.seek(existingBytes);
            streamToFile(in, out, existingBytes, totalBytes);
        }
    }

    private void streamToFile(InputStream in, FileOutputStream out,
                              long startingBytes, long totalBytes) throws Exception {
        byte[] buffer = new byte[16384];
        long downloaded = startingBytes;
        int lastProgress = -1;
        int read;

        while ((read = in.read(buffer)) != -1) {
            if (isStopped()) {
                throw new InterruptedException("Worker stopped");
            }
            out.write(buffer, 0, read);
            downloaded += read;
            lastProgress = publishProgress(downloaded, totalBytes, lastProgress);
        }
    }

    private void streamToFile(InputStream in, RandomAccessFile out,
                              long startingBytes, long totalBytes) throws Exception {
        byte[] buffer = new byte[16384];
        long downloaded = startingBytes;
        int lastProgress = -1;
        int read;

        while ((read = in.read(buffer)) != -1) {
            if (isStopped()) {
                throw new InterruptedException("Worker stopped");
            }
            out.write(buffer, 0, read);
            downloaded += read;
            lastProgress = publishProgress(downloaded, totalBytes, lastProgress);
        }
    }

    private int publishProgress(long downloaded, long totalBytes, int lastProgress) {
        if (totalBytes <= 0L) {
            return lastProgress;
        }

        int progress = (int) ((downloaded * 100L) / totalBytes);
        if (progress != lastProgress) {
            setProgressAsync(new Data.Builder().putInt(KEY_PROGRESS, progress).build());
            return progress;
        }
        return lastProgress;
    }
}
