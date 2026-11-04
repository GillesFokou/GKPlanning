package fr.esaip.gkplanning.model;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;

import java.util.List;

import fr.esaip.gkplanning.data.MissionRepository; // Correspond à votre package data
import fr.esaip.gkplanning.data.local.MissionEntity;

public class MissionModel extends AndroidViewModel {

    private final MissionRepository missionRepository;
    private final LiveData<List<MissionEntity>> allMissions;
    private final LiveData<Integer> completedCount;
    private final LiveData<Integer> pendingCount;

    public MissionModel(@NonNull Application application) {
        super(application);

        // Initialisation du Repository
        missionRepository = new MissionRepository(application);
        allMissions = missionRepository.getAllMissions();
        completedCount = missionRepository.getCompletedCount();
        pendingCount = missionRepository.getPendingCount();
    }

    // --- ACCÈS AUX DONNÉES POUR L'UI ---

    public LiveData<List<MissionEntity>> getAllMissions() {
        return allMissions;
    }

    public LiveData<Integer> getCompletedCount() {
        return completedCount;
    }

    public LiveData<Integer> getPendingCount() {
        return pendingCount;
    }

    public void insert(MissionEntity mission) {
        missionRepository.insert(mission);
    }

    // Fait le lien avec la méthode updateStatus de votre Repository
    public void updateStatus(String missionId, String newStatus) {
        missionRepository.updateStatus(missionId, newStatus);
    }

    // Optionnel : si vous souhaitez forcer la synchronisation serveur depuis l'UI
    public void fetchMissionsFromServer(String userId) {
        missionRepository.fetchMissionsFromServer(userId);
    }
}