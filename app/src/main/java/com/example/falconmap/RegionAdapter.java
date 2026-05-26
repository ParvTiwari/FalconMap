package com.example.falconmap;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class RegionAdapter extends RecyclerView.Adapter<RegionAdapter.VH> {

    public interface Listener {
        void onDownload(Region region);

        void onOpen(Region region);
    }

    private final Context context;
    private final Listener listener;
    private List<Region> regions = new ArrayList<>();
    private Map<String, RegionDownloadStatus> downloadStatus = new HashMap<>();

    public RegionAdapter(Context context, Listener listener) {
        this.context = context;
        this.listener = listener;
    }

    public void setRegions(List<Region> regions) {
        this.regions = regions;
        notifyDataSetChanged();
    }

    public void setDownloadStatus(Map<String, RegionDownloadStatus> downloadStatus) {
        this.downloadStatus = downloadStatus;
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(context).inflate(R.layout.item_region, parent, false);
        return new VH(view);
    }

    @Override
    public void onBindViewHolder(@NonNull VH holder, int position) {
        Region region = regions.get(position);
        holder.name.setText(region.name);
        holder.size.setText(region.sizeMB + " MB");

        RegionDownloadStatus status = downloadStatus.get(region.id);
        if (status == null) {
            status = region.isDownloaded(context)
                    ? RegionDownloadStatus.downloaded()
                    : RegionDownloadStatus.notDownloaded();
        }

        if (status.state == RegionDownloadStatus.State.DOWNLOADING) {
            holder.progress.setVisibility(View.VISIBLE);
            holder.progress.setProgress(status.percent);
            holder.button.setText(status.percent + "%");
            holder.button.setEnabled(false);
            holder.button.setOnClickListener(null);
        } else if (status.state == RegionDownloadStatus.State.QUEUED) {
            holder.progress.setVisibility(View.VISIBLE);
            holder.progress.setProgress(0);
            holder.button.setText("Queued");
            holder.button.setEnabled(false);
            holder.button.setOnClickListener(null);
        } else if (status.state == RegionDownloadStatus.State.DOWNLOADED) {
            holder.progress.setVisibility(View.GONE);
            holder.button.setText("Open");
            holder.button.setEnabled(true);
            holder.button.setOnClickListener(v -> listener.onOpen(region));
        } else if (status.state == RegionDownloadStatus.State.FAILED) {
            holder.progress.setVisibility(View.GONE);
            holder.button.setText("Retry");
            holder.button.setEnabled(true);
            holder.button.setOnClickListener(v -> listener.onDownload(region));
        } else {
            holder.progress.setVisibility(View.GONE);
            holder.button.setText("Download");
            holder.button.setEnabled(true);
            holder.button.setOnClickListener(v -> listener.onDownload(region));
        }
    }

    @Override
    public int getItemCount() {
        return regions.size();
    }

    static class VH extends RecyclerView.ViewHolder {
        final TextView name;
        final TextView size;
        final ProgressBar progress;
        final Button button;

        VH(View itemView) {
            super(itemView);
            name = itemView.findViewById(R.id.regionName);
            size = itemView.findViewById(R.id.regionSize);
            progress = itemView.findViewById(R.id.regionProgress);
            button = itemView.findViewById(R.id.regionButton);
        }
    }
}
