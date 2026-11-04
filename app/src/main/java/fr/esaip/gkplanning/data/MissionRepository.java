package fr.esaip.gkplanning.data;

import android.app.Application;
import androidx.lifecycle.LiveData;

import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import fr.esaip.gkplanning.data.local.AppDatabase;
import fr.esaip.gkplanning.data.local.MissionDao;
import fr.esaip.gkplanning.data.local.MissionEntity;
import fr.esaip.gkplanning.data.remote.ApiClient;
import fr.esaip.gkplanning.data.remote.ApiService;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class MissionRepository {

    private final MissionDao missionDao;
    private final ApiService apiService;
    private final LiveData<List<MissionEntity>> allMissions;
    private final LiveData<Integer> completedCount;
    private final LiveData<Integer> pendingCount;
    private final ExecutorService executorService;

    public MissionRepository(Application application) {
        // Initialisation de Room
        AppDatabase database = AppDatabase.getDatabase(application);
        missionDao = database.missionDao();
        allMissions = missionDao.getAllMissions();
        completedCount = missionDao.getCompletedCount();
        pendingCount = missionDao.getPendingCount();

        // Initialisation de Retrofit
        apiService = ApiClient.getApiService();

        // Threads en arrière-plan pour ne jamais bloquer l'UI Thread
        executorService = Executors.newFixedThreadPool(2);
    }

    // --- ACCÈS AUX DONNÉES LOCALES (ROOM) ---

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
        executorService.execute(() -> missionDao.insertMission(mission));
    }

    public void updateStatus(String missionId, String newStatus) {
        // 1. Mise à jour immédiate en local (Offline-First)
        executorService.execute(() -> {
            missionDao.updateMissionStatus(missionId, newStatus, true); // Marqué comme synchronisé ou géré selon votre logique
        });

        // 2. Propagation vers le serveur distant via Retrofit
        apiService.updateMissionStatus(missionId, newStatus).enqueue(new Callback<Void>() {
            @Override
            public void onResponse(Call<Void> call, Response<Void> response) {
                if (response.isSuccessful()) {
                    // Statut mis à jour avec succès sur le serveur distant
                }
            }

            @Override
            public void onFailure(Call<Void> call, Throwable t) {
                // Pas de réseau : l'application reste fonctionnelle grâce à Room
            }
        });
    }

    // --- SYNCHRONISATION RÉSEAU (RETROFIT) ---

    public void fetchMissionsFromServer(String userId) {
        apiService.getMissionsForUser(userId).enqueue(new Callback<List<MissionEntity>>() {
            @Override
            public void onResponse(Call<List<MissionEntity>> call, Response<List<MissionEntity>> response) {
                if (response.isSuccessful() && response.body() != null) {
                    executorService.execute(() -> {
                        for (MissionEntity mission : response.body()) {
                            mission.setSynced(true);
                            missionDao.insertMission(mission);
                        }
                    });
                }
            }

            @Override
            public void onFailure(Call<List<MissionEntity>> call, Throwable t) {
                // En cas d'échec du réseau, l'application continue de fonctionner grâce à Room
            }
        });
    }
}