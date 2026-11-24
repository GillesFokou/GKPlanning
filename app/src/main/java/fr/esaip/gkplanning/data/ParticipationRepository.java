
package fr.esaip.gkplanning.data;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.google.android.gms.tasks.Task;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

public class ParticipationRepository {

    private static final String COLLECTION = "missions";
    private static final String PARTICIPATIONS = "participations";

    private final FirebaseFirestore firestore;

    private ListenerRegistration participationListener;

    private final MutableLiveData<Set<String>> mesParticipations =
            new MutableLiveData<>(new HashSet<>());

    public ParticipationRepository() {
        firestore = FirebaseFirestore.getInstance();
    }

    public LiveData<Set<String>> ecouterMesParticipations() {

        if (FirebaseAuth.getInstance().getCurrentUser() == null) {
            throw new IllegalStateException("Utilisateur non connecté");
        }

        String userId = FirebaseAuth.getInstance()
                .getCurrentUser().getUid();

        if (participationListener != null) {
            participationListener.remove();
        }

        participationListener = firestore.collectionGroup(PARTICIPATIONS)
                .whereEqualTo("userId", userId)
                .addSnapshotListener((snapshots, error) -> {

                    if (error != null) {
                        return;
                    }

                    if (snapshots == null) {
                        return;
                    }

                    Set<String> missionsChoisies = new HashSet<>();

                    for (DocumentSnapshot document : snapshots.getDocuments()) {

                        if (document.getReference().getParent() != null &&
                                document.getReference().getParent().getParent() != null) {

                            String missionId = document.getReference()
                                    .getParent()
                                    .getParent()
                                    .getId();

                            missionsChoisies.add(missionId);
                        }
                    }

                    mesParticipations.setValue(missionsChoisies);
                });

        return mesParticipations;
    }

    public Task<Void> participer(String missionId, String benevoleName) {

        if (FirebaseAuth.getInstance().getCurrentUser() == null) {
            throw new IllegalStateException("Utilisateur non connecté");
        }

        String userId = FirebaseAuth.getInstance()
                .getCurrentUser().getUid();

        DocumentReference missionRef = firestore.collection(COLLECTION)
                .document(missionId);

        DocumentReference participationRef = missionRef
                .collection(PARTICIPATIONS)
                .document(userId);

        return firestore.runTransaction(transaction -> {

            DocumentSnapshot mission = transaction.get(missionRef);
            DocumentSnapshot participation = transaction.get(participationRef);

            if (!mission.exists()) {
                throw new IllegalStateException("Cette mission n'existe plus.");
            }

            if (participation.exists()) {
                throw new IllegalStateException("Tu participes déjà à cette mission.");
            }

            String status = mission.getString("status");

            if (!"PENDING".equalsIgnoreCase(status)) {
                throw new IllegalStateException("Cette mission n'est plus disponible.");
            }

            Long expirationAt = mission.getLong("expirationAt");

            if (expirationAt == null ||
                    expirationAt <= System.currentTimeMillis()) {
                throw new IllegalStateException("Cette mission a expiré.");
            }

            Long max = mission.getLong("maxVolunteers");
            Long count = mission.getLong("volunteersCount");

            long maxVolunteers = max == null ? 0 : max;
            long volunteersCount = count == null ? 0 : count;

            if (maxVolunteers <= 0 || volunteersCount >= maxVolunteers) {
                throw new IllegalStateException("Il n'y a plus de place disponible.");
            }

            Map<String, Object> data = new HashMap<>();

            data.put("userId", userId);
            data.put("benevoleName", benevoleName);
            data.put("joinedAt", System.currentTimeMillis());

            transaction.set(participationRef, data);
            transaction.update(missionRef,
                    "volunteersCount", volunteersCount + 1);

            return null;
        });
    }

    public void stopEcouterMesParticipations() {

        if (participationListener != null) {
            participationListener.remove();
            participationListener = null;
        }
    }

    public Task<Void> annulerParticipation(String missionId) {

        if (FirebaseAuth.getInstance().getCurrentUser() == null) {
            throw new IllegalStateException("Utilisateur non connecté");
        }

        String userId = FirebaseAuth.getInstance()
                .getCurrentUser().getUid();

        DocumentReference missionRef = firestore.collection(COLLECTION)
                .document(missionId);

        DocumentReference participationRef = missionRef
                .collection(PARTICIPATIONS)
                .document(userId);

        return firestore.runTransaction(transaction -> {

            DocumentSnapshot mission = transaction.get(missionRef);
            DocumentSnapshot participation = transaction.get(participationRef);

            if (!mission.exists()) {
                throw new IllegalStateException("Cette mission n'existe plus.");
            }

            if (!participation.exists()) {
                throw new IllegalStateException("Tu ne participes pas à cette mission.");
            }

            Long count = mission.getLong("volunteersCount");
            long volunteersCount = count == null ? 0 : count;

            transaction.delete(participationRef);

            transaction.update(missionRef,
                    "volunteersCount", Math.max(0, volunteersCount - 1));

            return null;
        });
    }
}