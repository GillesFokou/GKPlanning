
package fr.esaip.gkplanning.model;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;

import java.util.List;

import fr.esaip.gkplanning.data.MissionRepository;
import fr.esaip.gkplanning.data.local.MissionEntity;

public class MissionModel extends AndroidViewModel {

    private final MissionRepository missionRepository;
    private final LiveData<List<MissionEntity>> allMissions;
    private final LiveData<Integer> completedCount;
    private final LiveData<Integer> pendingCount;

    public MissionModel(@NonNull Application application) {
        super(application);

        missionRepository = new MissionRepository(application);

        allMissions = missionRepository.getAllMissions();
        completedCount = missionRepository.getCompletedCount();
        pendingCount = missionRepository.getPendingCount();
    }

    public LiveData<List<MissionEntity>> getAllMissions() {
        return allMissions;
    }

    public LiveData<List<MissionEntity>> getMissionsForUser(String userId) {
        return missionRepository.getMissionsForUser(userId);
    }

    public LiveData<List<MissionEntity>> getActiveMissions(long now) {
        return missionRepository.getActiveMissions(now);
    }

    public LiveData<Integer> getCompletedCount() {
        return completedCount;
    }

    public LiveData<Integer> getPendingCount() {
        return pendingCount;
    }

    public LiveData<String> getSyncError() {
        return missionRepository.getSyncError();
    }

    public void insert(MissionEntity mission) {
        missionRepository.insert(mission);
    }

    public void updateStatus(String missionId, String newStatus) {
        missionRepository.updateStatus(missionId, newStatus);
    }

    public void deleteMission(String missionId) {
        missionRepository.deleteMission(missionId);
    }

    public void fetchMissionsFromServer(String userId) {
        missionRepository.fetchMissionsFromServer(userId);
    }

    public void listenAllMissions() {
        missionRepository.listenAllMissions();
    }

    public void stopListening() {
        missionRepository.stopListening();
    }

    @Override
    protected void onCleared() {
        super.onCleared();
        missionRepository.stopListening();
    }
}