package com.example.falconmap;

import android.content.Intent;
import android.os.Bundle;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

public class RegionListActivity extends AppCompatActivity implements RegionAdapter.Listener {

    private RegionViewModel viewModel;
    private RegionAdapter adapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_region_list);

        RecyclerView recyclerView = findViewById(R.id.list);
        recyclerView.setLayoutManager(new LinearLayoutManager(this));

        adapter = new RegionAdapter(this, this);
        recyclerView.setAdapter(adapter);

        viewModel = new ViewModelProvider(this).get(RegionViewModel.class);
        viewModel.getRegions().observe(this, adapter::setRegions);
        viewModel.getDownloadStatus().observe(this, adapter::setDownloadStatus);
        viewModel.getError().observe(this, message ->
                Toast.makeText(this, "Error: " + message, Toast.LENGTH_LONG).show());

        viewModel.loadRegions();
    }

    @Override
    public void onDownload(Region region) {
        viewModel.download(region);
    }

    @Override
    public void onOpen(Region region) {
        Intent intent = new Intent(this, MapActivity.class);
        intent.putExtra("regionId", region.id);
        intent.putExtra("lat", region.centerLat);
        intent.putExtra("lng", region.centerLng);
        startActivity(intent);
    }
}
