
package fr.esaip.gkplanning.authentification;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.text.InputType;
import android.util.Patterns;
import android.view.View;
import android.widget.EditText;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;

import fr.esaip.gkplanning.BenevoleActivity;
import fr.esaip.gkplanning.MainActivity;
import fr.esaip.gkplanning.R;

public class LoginActivity extends AppCompatActivity {

    private EditText login, pwd;
    private Manager authManager;

    private static final String PREFS_NAME = "UserPrefs";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_login);

        ViewCompat.setOnApplyWindowInsetsListener(
                findViewById(R.id.main), (v, insets) -> {
                    Insets systemBars = insets.getInsets(
                            WindowInsetsCompat.Type.systemBars()
                    );

                    v.setPadding(
                            systemBars.left,
                            systemBars.top,
                            systemBars.right,
                            systemBars.bottom
                    );

                    return insets;
                }
        );

        login = findViewById(R.id.etEmail);
        pwd = findViewById(R.id.etPassword);

        authManager = new Manager();

        FirebaseUser current = authManager.getCurrentUser();

        if (current != null) {
            // Ne jamais faire confiance uniquement au rôle local.
            chargerProfilEtRediriger(current);
        }
    }

    public void clicValidationButton(View v) {

        String email = login.getText().toString().trim();
        String password = pwd.getText().toString().trim();

        if (email.isEmpty() || password.isEmpty()) {
            Toast.makeText(
                    this,
                    "Veuillez remplir tous les champs",
                    Toast.LENGTH_SHORT
            ).show();
            return;
        }

        v.setEnabled(false);

        authManager.loginWithEmail(email, password,
                new Manager.AuthCallback() {

                    @Override
                    public void onSuccess(FirebaseUser user) {
                        chargerProfilEtRediriger(user);
                    }

                    @Override
                    public void onError(String errorMessage) {
                        v.setEnabled(true);

                        Toast.makeText(
                                LoginActivity.this,
                                "Authentification échouée",
                                Toast.LENGTH_LONG
                        ).show();

                        pwd.setText("");
                    }
                }
        );
    }

    private void chargerProfilEtRediriger(FirebaseUser user) {

        if (user == null) {
            authManager.logout();
            return;
        }

        String userId = user.getUid();

        FirebaseFirestore.getInstance()
                .collection("users")
                .document(userId)
                .get()
                .addOnSuccessListener(doc -> {

                    if (isFinishing() || isDestroyed()) {
                        return;
                    }

                    if (!doc.exists()) {
                        traiterErreurProfil(
                                "Profil introuvable. Veuillez contacter l'administrateur."
                        );
                        return;
                    }

                    String role = doc.getString("role");
                    String firstName = doc.getString("firstName");
                    String lastName = doc.getString("lastName");
                    String city = doc.getString("city");

                    if (!"chef".equals(role) &&
                            !"benevole".equals(role)) {

                        traiterErreurProfil(
                                "Rôle utilisateur invalide dans Firestore."
                        );
                        return;
                    }

                    SharedPreferences prefs =
                            getSharedPreferences(
                                    PREFS_NAME,
                                    MODE_PRIVATE
                            );

                    boolean saved = prefs.edit()
                            .putString("USER_ID", userId)
                            .putString("USER_ROLE", role)
                            .putString("USER_FIRSTNAME",
                                    firstName != null ? firstName : "")
                            .putString("USER_LASTNAME",
                                    lastName != null ? lastName : "")
                            .putString("USER_CITY",
                                    city != null ? city : "")
                            .commit();

                    if (!saved) {
                        traiterErreurProfil(
                                "Impossible d'enregistrer le profil local."
                        );
                        return;
                    }

                    Toast.makeText(
                            LoginActivity.this,
                            "Authentification réussie",
                            Toast.LENGTH_SHORT
                    ).show();

                    redirectUserByRole(role);
                })
                .addOnFailureListener(e -> {

                    if (isFinishing() || isDestroyed()) {
                        return;
                    }

                    traiterErreurProfil(
                            "Impossible de vérifier votre profil sur le serveur. "
                                    + "Vérifiez votre connexion et réessayez."
                    );
                });
    }

    private void traiterErreurProfil(String message) {

        authManager.logout();

        getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
                .edit()
                .clear()
                .apply();

        Toast.makeText(
                this,
                message,
                Toast.LENGTH_LONG
        ).show();
    }

    public void clicRegisterButton(View v) {
        startActivity(new Intent(this, RegisterActivity.class));
    }

    public void clicForgotPasswordButton(View v) {

        final EditText saisie = new EditText(this);

        saisie.setHint("Votre adresse e-mail");

        saisie.setInputType(
                InputType.TYPE_CLASS_TEXT |
                        InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS
        );

        saisie.setText(login.getText().toString().trim());

        new AlertDialog.Builder(this)
                .setTitle("Mot de passe oublié")
                .setMessage(
                        "Entrez votre e-mail : vous recevrez un lien "
                                + "pour choisir un nouveau mot de passe."
                )
                .setView(saisie)
                .setPositiveButton("Envoyer", (dialog, which) ->
                        envoyerEmailReinitialisation(
                                saisie.getText().toString().trim()
                        )
                )
                .setNegativeButton("Annuler", null)
                .show();
    }

    private void envoyerEmailReinitialisation(String email) {

        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            Toast.makeText(
                    this,
                    "Adresse e-mail invalide",
                    Toast.LENGTH_SHORT
            ).show();
            return;
        }

        FirebaseAuth.getInstance()
                .sendPasswordResetEmail(email)
                .addOnSuccessListener(unused ->
                        Toast.makeText(
                                this,
                                "Si un compte existe pour cette adresse, "
                                        + "un e-mail vient d'être envoyé. "
                                        + "Pensez à vérifier les courriers indésirables.",
                                Toast.LENGTH_LONG
                        ).show()
                )
                .addOnFailureListener(e ->
                        Toast.makeText(
                                this,
                                "Impossible d'envoyer l'e-mail : "
                                        + e.getMessage(),
                                Toast.LENGTH_LONG
                        ).show()
                );
    }

    private void redirectUserByRole(String role) {

        Intent intent;

        if ("chef".equals(role)) {
            intent = new Intent(this, MainActivity.class);
        } else {
            intent = new Intent(this, BenevoleActivity.class);
        }

        FirebaseUser user = authManager.getCurrentUser();

        intent.putExtra(
                "msg",
                user != null ? user.getEmail() : ""
        );

        startActivity(intent);
        finish();
    }
}