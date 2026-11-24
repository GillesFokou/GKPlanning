
package fr.esaip.gkplanning.data;

import android.app.Application;
import android.util.Log;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentChange;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FirebaseFirestoreException;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.SetOptions;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import fr.esaip.gkplanning.data.local.AppDatabase;
import fr.esaip.gkplanning.data.local.MissionDao;
import fr.esaip.gkplanning.data.local.MissionEntity;

public class MissionRepository {

    private static final String TAG = "MissionRepository";
    private static final String COLLECTION = "missions";

    private static final int LIMITE_MISSIONS = 50;

    private final MissionDao missionDao;
    private final FirebaseFirestore firestore;
    private final LiveData<List<MissionEntity>> allMissions;
    private final LiveData<Integer> completedCount;
    private final LiveData<Integer> pendingCount;
    private final ExecutorService executorService;

    private ListenerRegistration listener;

    private final MutableLiveData<String> syncError = new MutableLiveData<>();
    private String derniereErreur = null;

    public MissionRepository(Application application) {
        AppDatabase database = AppDatabase.getDatabase(application);
        missionDao = database.missionDao();
        allMissions = missionDao.getAllMissions();
        completedCount = missionDao.getCompletedCount();
        pendingCount = missionDao.getPendingCount();

        firestore = FirebaseFirestore.getInstance();
        executorService = Executors.newFixedThreadPool(2);
    }

    public LiveData<List<MissionEntity>> getAllMissions() {
        return allMissions;
    }

    public LiveData<List<MissionEntity>> getActiveMissions(long now) {
        return missionDao.getActiveMissions(now);
    }

    // Méthode conservée temporairement pour ne pas casser MissionModel.
    // Les participations individuelles seront gérées séparément.
    public LiveData<List<MissionEntity>> getMissionsForUser(String userId) {
        return allMissions;
    }

    public LiveData<Integer> getCompletedCount() {
        return completedCount;
    }

    public LiveData<Integer> getPendingCount() {
        return pendingCount;
    }

    public LiveData<String> getSyncError() {
        return syncError;
    }

    public void insert(MissionEntity mission) {
        executorService.execute(() -> missionDao.insertMission(mission));

        Map<String, Object> data = new HashMap<>();

        data.put("id", mission.getId());
        data.put("title", mission.getTitle());
        data.put("description", mission.getDescription());
        data.put("status", mission.getStatus());
        data.put("location", mission.getLocation() == null ? "" : mission.getLocation());

        data.put("createdBy", mission.getCreatedBy());
        data.put("createdByName", mission.getCreatedByName());
        data.put("maxVolunteers", mission.getMaxVolunteers());
        data.put("expirationAt", mission.getExpirationAt());

        data.put("createdAt", System.currentTimeMillis());
        data.put("volunteersCount", 0);
        data.put("archived", false);

        firestore.collection(COLLECTION).document(mission.getId())
                .set(data)
                .addOnFailureListener(this::signalerErreur);
    }

    public void updateStatus(String missionId, String newStatus) {
        executorService.execute(() ->
                missionDao.updateMissionStatus(missionId, newStatus, false));

        Map<String, Object> data = new HashMap<>();
        data.put("status", newStatus);

        if ("COMPLETED".equalsIgnoreCase(newStatus)
                && FirebaseAuth.getInstance().getCurrentUser() != null) {
            data.put("completedBy",
                    FirebaseAuth.getInstance().getCurrentUser().getUid());
            data.put("completedAt", System.currentTimeMillis());
        }

        firestore.collection(COLLECTION).document(missionId)
                .set(data, SetOptions.merge())
                .addOnSuccessListener(unused -> executorService.execute(() ->
                        missionDao.updateMissionStatus(missionId, newStatus, true)))
                .addOnFailureListener(this::signalerErreur);
    }

    public void deleteMission(String missionId) {
        firestore.collection(COLLECTION).document(missionId)
                .delete()
                .addOnSuccessListener(unused -> executorService.execute(() ->
                        missionDao.deleteMission(missionId)))
                .addOnFailureListener(this::signalerErreur);
    }

    public void fetchMissionsFromServer(String userId) {
        ecouterMissions(userId);
    }

    public void listenAllMissions() {
        ecouterMissions(null);
    }

    public void stopListening() {
        if (listener != null) {
            listener.remove();
            listener = null;
        }
    }

    private void ecouterMissions(String userId) {
        stopListening();

        Query requete = firestore.collection(COLLECTION)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(LIMITE_MISSIONS);

        listener = requete.addSnapshotListener((snapshot, error) -> {
            if (error != null || snapshot == null) {
                signalerErreur(error);
                return;
            }

            derniereErreur = null;

            final List<MissionEntity> aEnregistrer = new ArrayList<>();

            for (DocumentChange changement : snapshot.getDocumentChanges()) {

                // On conserve les missions retirées de la requête dans Room.
                // Une mission expirée ne doit pas être supprimée de l'historique.
                if (changement.getType() == DocumentChange.Type.REMOVED) {
                    continue;
                }

                MissionEntity mission = versEntite(
                        changement.getDocument(), userId);

                if (mission != null) {
                    aEnregistrer.add(mission);
                }
            }

            if (!aEnregistrer.isEmpty()) {
                executorService.execute(() -> {
                    for (MissionEntity mission : aEnregistrer) {
                        missionDao.insertMission(mission);
                    }
                });
            }
        });
    }

    private MissionEntity versEntite(DocumentSnapshot doc, String userId) {

        String status = doc.getString("status");

        MissionEntity mission = new MissionEntity(
                doc.getId(),
                doc.getString("title"),
                doc.getString("description"),
                status == null ? "PENDING" : status,
                "",
                doc.getString("createdBy"),
                doc.getString("createdByName"),
                doc.getLong("maxVolunteers") == null
                        ? 0 : doc.getLong("maxVolunteers").intValue(),
                doc.getLong("expirationAt") == null
                        ? 0 : doc.getLong("expirationAt"),
                true
        );

        mission.setLocation(doc.getString("location"));

        return mission;
    }

    private void signalerErreur(Exception e) {
        String message;

        if (e instanceof FirebaseFirestoreException) {
            FirebaseFirestoreException.Code code =
                    ((FirebaseFirestoreException) e).getCode();

            if (code == FirebaseFirestoreException.Code.RESOURCE_EXHAUSTED) {
                message = "Limite quotidienne du serveur atteinte : l'application continue avec les données du téléphone.";
            } else if (code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                message = "Accès refusé par le serveur (vérifiez les règles Firestore).";
            } else if (code == FirebaseFirestoreException.Code.UNAVAILABLE) {
                return;
            } else {
                message = "Erreur de synchronisation avec le serveur.";
            }
        } else {
            message = "Erreur de synchronisation avec le serveur.";
        }

        Log.e(TAG, message, e);

        if (!message.equals(derniereErreur)) {
            derniereErreur = message;
            syncError.postValue(message);
        }
    }
}