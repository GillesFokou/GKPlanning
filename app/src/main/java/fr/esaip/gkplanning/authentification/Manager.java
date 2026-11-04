package fr.esaip.gkplanning.authentification;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

public class Manager {

    private final FirebaseAuth mAuth;

    public Manager() {
        mAuth = FirebaseAuth.getInstance();
    }

    // Récupérer l'utilisateur actuellement connecté
    public FirebaseUser getCurrentUser() {
        return mAuth.getCurrentUser();
    }

    // Connexion automatique sécurisée par Firebase (Email / Mot de passe)
    public void loginWithEmail(String email, String password, AuthCallback callback) {
        mAuth.signInWithEmailAndPassword(email, password)
                .addOnCompleteListener(task -> {
                    if (task.isSuccessful()) {
                        callback.onSuccess(mAuth.getCurrentUser());
                    } else {
                        callback.onError(task.getException() != null ? task.getException().getMessage() : "Erreur de connexion");
                    }
                });
    }

    // Inscription automatique sécurisée par Firebase (le hachage est géré par le cloud)
    public void registerWithEmail(String email, String password, AuthCallback callback) {
        mAuth.createUserWithEmailAndPassword(email, password)
                .addOnCompleteListener(task -> {
                    if (task.isSuccessful()) {
                        callback.onSuccess(mAuth.getCurrentUser());
                    } else {
                        callback.onError(task.getException() != null ? task.getException().getMessage() : "Erreur d'inscription");
                    }
                });
    }

    // Déconnexion
    public void logout() {
        mAuth.signOut();
    }

    // Interface de callback pour remonter les résultats à l'IHM
    public interface AuthCallback {
        void onSuccess(FirebaseUser user);
        void onError(String errorMessage);
    }
}