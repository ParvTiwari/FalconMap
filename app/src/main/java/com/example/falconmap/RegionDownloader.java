package com.example.falconmap;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class RegionDownloader {

    public interface ProgressListener {
        void onProgress(int percent);

        void onComplete(File file);

        void onError(String message);
    }

    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());

    public void download(Context context, Region region, ProgressListener listener) {
        io.execute(() -> {
            File target = region.localFile(context);
            File tmp = new File(target.getAbsolutePath() + ".part");

            try {
                File parent = target.getParentFile();
                if (parent != null) {
                    parent.mkdirs();
                }

                HttpURLConnection connection =
                        (HttpURLConnection) new URL(region.url).openConnection();
                connection.setConnectTimeout(10000);
                connection.setReadTimeout(10000);
                int total = connection.getContentLength();

                try (InputStream in = connection.getInputStream();
                     OutputStream out = new FileOutputStream(tmp)) {
                    byte[] buf = new byte[16384];
                    int read;
                    int downloaded = 0;
                    int lastPct = -1;

                    while ((read = in.read(buf)) != -1) {
                        out.write(buf, 0, read);
                        downloaded += read;

                        if (total > 0) {
                            int pct = (int) (downloaded * 100L / total);
                            if (pct != lastPct) {
                                lastPct = pct;
                                int progress = pct;
                                main.post(() -> listener.onProgress(progress));
                            }
                        }
                    }
                }

                if (!tmp.renameTo(target)) {
                    throw new IllegalStateException("rename failed");
                }
                main.post(() -> listener.onComplete(target));
            } catch (Exception e) {
                tmp.delete();
                main.post(() -> listener.onError(e.getMessage()));
            }
        });
    }
}
