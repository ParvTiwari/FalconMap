package com.example.falconmap;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.util.List;

/**
 * Shows each district as a row: name + a Download button that switches
 * between "Download", a progress bar while downloading, and "Downloaded".
 */
public class DistrictAdapter
        extends RecyclerView.Adapter<DistrictAdapter.DistrictViewHolder> {

    private List<District> items;
    private final SearchActivity.OnDownloadClickListener listener;

    public DistrictAdapter(List<District> items,
                           SearchActivity.OnDownloadClickListener listener) {
        this.items = items;
        this.listener = listener;
    }

    public void setItems(List<District> newItems) {
        this.items = newItems;
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public DistrictViewHolder onCreateViewHolder(@NonNull ViewGroup parent,
                                                 int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_district, parent, false);
        return new DistrictViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull DistrictViewHolder holder, int position) {
        District d = items.get(position);
        holder.name.setText(d.name);

        switch (d.state) {
            case NOT_DOWNLOADED:
                holder.progressBar.setVisibility(View.GONE);
                holder.downloadButton.setVisibility(View.VISIBLE);
                holder.downloadButton.setEnabled(true);
                holder.downloadButton.setImageResource(R.drawable.ic_download);
                break;

            case DOWNLOADING:
                holder.progressBar.setVisibility(View.VISIBLE);
                holder.downloadButton.setVisibility(View.GONE);  // spinner replaces icon
                break;

            case DOWNLOADED:
                holder.progressBar.setVisibility(View.GONE);
                holder.downloadButton.setVisibility(View.VISIBLE);
                holder.downloadButton.setEnabled(false);
                holder.downloadButton.setImageResource(R.drawable.ic_done);
                break;
        }

        holder.downloadButton.setOnClickListener(v -> {
            if (d.state == District.DownloadState.NOT_DOWNLOADED) {
                listener.onDownloadClick(d);
            }
        });
    }

    @Override
    public int getItemCount() {
        return items == null ? 0 : items.size();
    }

    static class DistrictViewHolder extends RecyclerView.ViewHolder {
        final TextView name;
        final ImageButton downloadButton;   // was Button
        final ProgressBar progressBar;

        DistrictViewHolder(@NonNull View itemView) {
            super(itemView);
            name = itemView.findViewById(R.id.txtDistrictName);
            downloadButton = itemView.findViewById(R.id.btnDownload);
            progressBar = itemView.findViewById(R.id.progressDownload);
        }
    }
}
