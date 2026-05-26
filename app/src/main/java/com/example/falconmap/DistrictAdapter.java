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

public class DistrictAdapter extends RecyclerView.Adapter<DistrictAdapter.VH> {

    public interface OnAction {
        void onAction(@NonNull District d);
    }

    private List<District> items;
    private final OnAction onDownload;
    private final OnAction onDelete;
    private final OnAction onOpen;
    private SearchActivity.Mode mode = SearchActivity.Mode.SEARCH;

    public DistrictAdapter(List<District> items,
                           OnAction onDownload,
                           OnAction onDelete,
                           OnAction onOpen) {
        this.items = items;
        this.onDownload = onDownload;
        this.onDelete = onDelete;
        this.onOpen = onOpen;
    }

    public void setItems(List<District> newItems) {
        this.items = newItems;
        notifyDataSetChanged();
    }

    public void setMode(SearchActivity.Mode m) {
        this.mode = m;
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_district, parent, false);
        return new VH(v);
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int pos) {
        District d = items.get(pos);
        h.name.setText(d.name);
        if (d.subtitle != null && !d.subtitle.isEmpty()) {
            h.subtitle.setText(d.subtitle);
            h.subtitle.setVisibility(View.VISIBLE);
        } else {
            h.subtitle.setVisibility(View.GONE);
        }

        h.progressBar.setVisibility(View.GONE);
        h.btnDownload.setVisibility(View.GONE);
        h.btnDelete.setVisibility(View.GONE);
        h.icDone.setVisibility(View.GONE);

        switch (d.state) {
            case NOT_DOWNLOADED:
                h.btnDownload.setVisibility(View.VISIBLE);
                break;
            case DOWNLOADING:
                h.progressBar.setVisibility(View.VISIBLE);
                h.progressBar.setProgress(d.progressPercent);
                break;
            case DOWNLOADED:
                if (mode == SearchActivity.Mode.DOWNLOADED) {
                    h.btnDelete.setVisibility(View.VISIBLE);
                } else {
                    h.icDone.setVisibility(View.VISIBLE);
                }
                break;
        }

        h.btnDownload.setOnClickListener(v -> onDownload.onAction(d));
        h.btnDelete.setOnClickListener(v -> onDelete.onAction(d));
        h.itemView.setOnClickListener(v -> {
            // Tapping anywhere on the row (other than the download/delete button)
            // flies the map to that place — works for both search results and downloads.
            if (d.state != District.DownloadState.DOWNLOADING) {
                onOpen.onAction(d);
            }
        });
    }

    @Override
    public int getItemCount() {
        return items == null ? 0 : items.size();
    }

    static class VH extends RecyclerView.ViewHolder {
        final TextView name;
        final TextView subtitle;
        final ImageButton btnDownload;
        final ImageButton btnDelete;
        final View icDone;
        final ProgressBar progressBar;

        VH(@NonNull View v) {
            super(v);
            name = v.findViewById(R.id.txtDistrictName);
            subtitle = v.findViewById(R.id.txtSubtitle);
            btnDownload = v.findViewById(R.id.btnDownload);
            btnDelete = v.findViewById(R.id.btnDelete);
            icDone = v.findViewById(R.id.icDone);
            progressBar = v.findViewById(R.id.progressDownload);
        }
    }
}
