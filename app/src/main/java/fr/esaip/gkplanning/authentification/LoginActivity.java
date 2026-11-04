package fr.esaip.gkplanning.authentification;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;

import fr.esaip.gkplanning.MainActivity;
import fr.esaip.gkplanning.BenevoleActivity;
import fr.esaip.gkplanning.databinding.ActivityLoginBinding;

public class LoginActivity extends AppCompatActivity {

    private ActivityLoginBinding binding;
    private Manager authManager;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);

        // Initialisation du ViewBinding pour l'écran de login
        binding = ActivityLoginBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        ViewCompat.setOnApplyWindowInsetsListener(binding.main, (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        authManager = new Manager();

        // Action du bouton Connexion
        binding.btnLogin.setOnClickListener(v -> {
            String email = binding.etEmail.getText().toString().trim();
            String password = binding.etPassword.getText().toString().trim();

            if (!email.isEmpty() && !password.isEmpty()) {
                authManager.loginWithEmail(email, password, new Manager.AuthCallback() {
                    @Override
                    public void onSuccess(FirebaseUser user) {
                        String userId = user.getUid();

                        // 1. Récupérer le profil depuis Firestore pour mettre à jour les SharedPreferences
                        FirebaseFirestore.getInstance()
                                .collection("users")
                                .document(userId)
                                .get()
                                .addOnSuccessListener(documentSnapshot -> {
                                    if (documentSnapshot.exists()) {
                                        // Récupération des champs enregistrés à l'inscription
                                        String role = documentSnapshot.getString("role");
                                        String firstName = documentSnapshot.getString("firstName");
                                        String lastName = documentSnapshot.getString("lastName");
                                        String city = documentSnapshot.getString("city");

                                        // Sauvegarde dans les SharedPreferences locales
                                        SharedPreferences prefs = getSharedPreferences("UserPrefs", MODE_PRIVATE);
                                        SharedPreferences.Editor editor = prefs.edit();
                                        editor.putString("USER_ROLE", role != null ? role : "benevole");
                                        editor.putString("USER_FIRSTNAME", firstName != null ? firstName : "");
                                        editor.putString("USER_LASTNAME", lastName != null ? lastName : "");
                                        editor.putString("USER_CITY", city != null ? city : "");
                                        editor.apply();
                                    }

                                    Toast.makeText(LoginActivity.this, "Connexion réussie !", Toast.LENGTH_SHORT).show();

                                    // 2. Redirection dynamique basée sur le rôle fraîchement récupéré
                                    redirectUserByRole();
                                })
                                .addOnFailureListener(e -> {
                                    // Si Firestore ne répond pas (ex: hors-ligne), on tente quand même la redirection avec le cache local
                                    Toast.makeText(LoginActivity.this, "Connexion réussie (mode hors-ligne)", Toast.LENGTH_SHORT).show();
                                    redirectUserByRole();
                                });
                    }

                    @Override
                    public void onError(String errorMessage) {
                        Toast.makeText(LoginActivity.this, "Erreur : " + errorMessage, Toast.LENGTH_LONG).show();
                    }
                });
            } else {
                Toast.makeText(this, "Veuillez remplir tous les champs", Toast.LENGTH_SHORT).show();
            }
        });

        // Action du bouton Inscription -> Ouvre l'activité d'inscription
        binding.btnRegister.setOnClickListener(v -> {
            Intent intent = new Intent(LoginActivity.this, RegisterActivity.class);
            startActivity(intent);
        });
    }

    /**
     * Lit le rôle enregistré dans les SharedPreferences et redirige l'utilisateur.
     */
    private void redirectUserByRole() {
        try {
            SharedPreferences prefs = getSharedPreferences("UserPrefs", MODE_PRIVATE);
            String role = prefs.getString("USER_ROLE", "benevole"); // Par défaut "benevole"

            Intent intent;
            // Ajustez ici selon l'interface qui correspond au Chef ou au Bénévole
            if ("chef".equalsIgnoreCase(role)) {
                // Si "chef" doit aller sur MainActivity (ou inversement)
                intent = new Intent(LoginActivity.this, MainActivity.class);
            } else {
                // Si "benevole" doit aller sur BenevoleActivity
                intent = new Intent(LoginActivity.this, BenevoleActivity.class);
            }
            startActivity(intent);
            finish(); // Empêche de revenir en arrière via le bouton "Retour"
        } catch (Exception e) {
            Toast.makeText(this, "Erreur de redirection : " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }
}