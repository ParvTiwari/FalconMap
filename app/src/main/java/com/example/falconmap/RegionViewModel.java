package com.example.falconmap;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.Observer;
import androidx.work.Constraints;
import androidx.work.Data;
import androidx.work.ExistingWorkPolicy;
import androidx.work.NetworkType;
import androidx.work.OneTimeWorkRequest;
import androidx.work.WorkInfo;
import androidx.work.WorkManager;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class RegionViewModel extends AndroidViewModel {
    private static final String WORK_NAME_PREFIX = "region-download-";

    private final WorkManager workManager;

    private final RegionRepository repo = new RegionRepository();
    private final MutableLiveData<List<Region>> regions = new MutableLiveData<>();
    private final MutableLiveData<String> error = new MutableLiveData<>();
    private final MutableLiveData<Map<String, RegionDownloadStatus>> downloadStatus =
            new MutableLiveData<>(new HashMap<>());
    private final Set<String> observedWorkNames = new HashSet<>();
    private final Map<String, Observer<List<WorkInfo>>> workObservers = new HashMap<>();

    public RegionViewModel(@NonNull Application application) {
        super(application);
        workManager = WorkManager.getInstance(application);
    }

    public LiveData<List<Region>> getRegions() {
        return regions;
    }

    public LiveData<String> getError() {
        return error;
    }

    public LiveData<Map<String, RegionDownloadStatus>> getDownloadStatus() {
        return downloadStatus;
    }

    public void loadRegions() {
        repo.fetchManifest(getApplication(), new RegionRepository.ManifestCallback() {
            @Override
            public void onResult(List<Region> result) {
                regions.setValue(result);
                attachObservers(result);
            }

            @Override
            public void onError(String message) {
                error.setValue(message);
            }
        });
    }

    public void download(Region region) {
        Data input = new Data.Builder()
                .putString(RegionDownloadWorker.KEY_REGION_ID, region.id)
                .putString(RegionDownloadWorker.KEY_REGION_NAME, region.name)
                .putString(RegionDownloadWorker.KEY_REGION_URL, region.url)
                .build();

        Constraints constraints = new Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build();

        OneTimeWorkRequest request = new OneTimeWorkRequest.Builder(RegionDownloadWorker.class)
                .setInputData(input)
                .setConstraints(constraints)
                .build();

        String workName = workNameFor(region.id);
        workManager.enqueueUniqueWork(workName, ExistingWorkPolicy.KEEP, request);
        setStatus(region.id, RegionDownloadStatus.queued());
    }

    private void attachObservers(List<Region> regionList) {
        for (Region region : regionList) {
            String workName = workNameFor(region.id);
            if (observedWorkNames.contains(workName)) {
                updateStatusFromFile(region);
                continue;
            }

            observedWorkNames.add(workName);
            Observer<List<WorkInfo>> observer = workInfos -> {
                if (workInfos == null || workInfos.isEmpty()) {
                    updateStatusFromFile(region);
                    return;
                }
                updateStatus(region, workInfos.get(0));
            };
            workObservers.put(workName, observer);
            workManager.getWorkInfosForUniqueWorkLiveData(workName)
                    .observeForever(observer);
            updateStatusFromFile(region);
        }
    }

    private void updateStatus(Region region, WorkInfo workInfo) {
        WorkInfo.State state = workInfo.getState();
        if (state == WorkInfo.State.SUCCEEDED) {
            setStatus(region.id, RegionDownloadStatus.downloaded());
            return;
        }
        if (state == WorkInfo.State.RUNNING) {
            int percent = workInfo.getProgress().getInt(RegionDownloadWorker.KEY_PROGRESS, 0);
            setStatus(region.id, RegionDownloadStatus.downloading(percent));
            return;
        }
        if (state == WorkInfo.State.ENQUEUED || state == WorkInfo.State.BLOCKED) {
            Data progress = workInfo.getProgress();
            int percent = progress.getInt(RegionDownloadWorker.KEY_PROGRESS, 0);
            if (percent > 0) {
                setStatus(region.id, RegionDownloadStatus.downloading(percent));
            } else {
                setStatus(region.id, RegionDownloadStatus.queued());
            }
            return;
        }
        if (state == WorkInfo.State.FAILED) {
            String message = workInfo.getOutputData().getString(RegionDownloadWorker.KEY_ERROR);
            setStatus(region.id, RegionDownloadStatus.failed(
                    message != null ? message : "Download failed"));
            error.setValue("Download failed for " + region.name);
            return;
        }
        if (state == WorkInfo.State.CANCELLED) {
            updateStatusFromFile(region);
        }
    }

    private void updateStatusFromFile(Region region) {
        if (region.isDownloaded(getApplication())) {
            setStatus(region.id, RegionDownloadStatus.downloaded());
        } else {
            setStatus(region.id, RegionDownloadStatus.notDownloaded());
        }
    }

    private void setStatus(String id, RegionDownloadStatus status) {
        Map<String, RegionDownloadStatus> current = downloadStatus.getValue();
        if (current == null) {
            current = new HashMap<>();
        }
        Map<String, RegionDownloadStatus> updated = new HashMap<>(current);
        updated.put(id, status);
        downloadStatus.setValue(updated);
    }

    private String workNameFor(String regionId) {
        return WORK_NAME_PREFIX + regionId;
    }

    @Override
    protected void onCleared() {
        super.onCleared();
        for (Map.Entry<String, Observer<List<WorkInfo>>> entry : workObservers.entrySet()) {
            workManager.getWorkInfosForUniqueWorkLiveData(entry.getKey())
                    .removeObserver(entry.getValue());
        }
        workObservers.clear();
        observedWorkNames.clear();
    }
}
