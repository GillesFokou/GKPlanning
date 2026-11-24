
package fr.esaip.gkplanning.authentification;

import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.HashMap;
import java.util.Map;

import fr.esaip.gkplanning.R;

public class RegisterActivity extends AppCompatActivity {

    private EditText etFirstName, etLastName, etCity, etJob;
    private EditText etEmail, etPhone, etPassword, etConfirmPassword;
    private EditText etChefCode;

    private Spinner spinnerRole;
    private Button btnRegister;

    private FirebaseAuth auth;
    private FirebaseFirestore db;

    private String selectedRole;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_register);

        auth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();

        initialiserVues();
        configurerSpinner();

        btnRegister.setOnClickListener(v -> inscrireUtilisateur());
    }

    private void initialiserVues() {

        etFirstName = findViewById(R.id.etRegisterFirstName);
        etLastName = findViewById(R.id.etRegisterLastName);
        etCity = findViewById(R.id.etRegisterCity);
        etJob = findViewById(R.id.etRegisterJob);

        spinnerRole = findViewById(R.id.spinnerRegisterRole);
        etChefCode = findViewById(R.id.etRegisterChefCode);

        etEmail = findViewById(R.id.etRegisterEmail);
        etPhone = findViewById(R.id.etRegisterPhone);
        etPassword = findViewById(R.id.etRegisterPassword);
        etConfirmPassword = findViewById(R.id.etRegisterConfirmPassword);

        btnRegister = findViewById(R.id.btnRegisterSubmit);
    }

    private void configurerSpinner() {

        String[] roles = {"Bénévole", "Chef"};

        ArrayAdapter<String> adapter = new ArrayAdapter<>(
                this,
                android.R.layout.simple_spinner_item,
                roles
        );

        adapter.setDropDownViewResource(
                android.R.layout.simple_spinner_dropdown_item
        );

        spinnerRole.setAdapter(adapter);

        spinnerRole.setOnItemSelectedListener(
                new AdapterView.OnItemSelectedListener() {

                    @Override
                    public void onItemSelected(
                            AdapterView<?> parent,
                            View view,
                            int position,
                            long id) {

                        String role = parent.getItemAtPosition(position)
                                .toString();

                        if ("Chef".equalsIgnoreCase(role)) {
                            etChefCode.setVisibility(View.VISIBLE);
                        } else {
                            etChefCode.setVisibility(View.GONE);
                            etChefCode.setText("");
                        }
                    }

                    @Override
                    public void onNothingSelected(AdapterView<?> parent) {
                    }
                }
        );
    }

    private void inscrireUtilisateur() {

        String firstName = etFirstName.getText().toString().trim();
        String lastName = etLastName.getText().toString().trim();
        String city = etCity.getText().toString().trim();
        String job = etJob.getText().toString().trim();

        String email = etEmail.getText().toString().trim();
        String phone = etPhone.getText().toString().trim();

        String password = etPassword.getText().toString();
        String confirmPassword = etConfirmPassword.getText().toString();

        String chefCode = etChefCode.getText().toString().trim();

        String roleSelection = spinnerRole.getSelectedItem().toString();

        selectedRole = "Chef".equalsIgnoreCase(roleSelection)
                ? "chef"
                : "benevole";

        if (TextUtils.isEmpty(firstName)
                || TextUtils.isEmpty(lastName)
                || TextUtils.isEmpty(city)
                || TextUtils.isEmpty(email)
                || TextUtils.isEmpty(password)
                || TextUtils.isEmpty(confirmPassword)) {

            Toast.makeText(
                    this,
                    "Veuillez remplir tous les champs obligatoires.",
                    Toast.LENGTH_SHORT
            ).show();

            return;
        }

        if (!android.util.Patterns.EMAIL_ADDRESS
                .matcher(email).matches()) {

            etEmail.setError("Adresse e-mail invalide");
            return;
        }

        if (!password.equals(confirmPassword)) {
            etConfirmPassword.setError(
                    "Les mots de passe ne correspondent pas"
            );
            return;
        }

        if (password.length() < 6) {
            etPassword.setError(
                    "Le mot de passe doit contenir au moins 6 caractères"
            );
            return;
        }

        if ("chef".equals(selectedRole)
                && TextUtils.isEmpty(chefCode)) {

            etChefCode.setError("Le code chef est obligatoire");
            return;
        }

        btnRegister.setEnabled(false);

        auth.createUserWithEmailAndPassword(email, password)
                .addOnCompleteListener(this, task -> {

                    if (!task.isSuccessful()) {

                        btnRegister.setEnabled(true);

                        String message = task.getException() != null
                                ? task.getException().getMessage()
                                : "Erreur lors de la création du compte.";

                        Toast.makeText(
                                this,
                                message,
                                Toast.LENGTH_LONG
                        ).show();

                        return;
                    }

                    FirebaseUser firebaseUser = auth.getCurrentUser();

                    if (firebaseUser == null) {

                        btnRegister.setEnabled(true);

                        Toast.makeText(
                                this,
                                "Impossible de récupérer le compte créé.",
                                Toast.LENGTH_LONG
                        ).show();

                        return;
                    }

                    enregistrerProfil(
                            firebaseUser,
                            firstName,
                            lastName,
                            city,
                            job,
                            email,
                            phone,
                            chefCode
                    );
                });
    }

    private void enregistrerProfil(
            FirebaseUser firebaseUser,
            String firstName,
            String lastName,
            String city,
            String job,
            String email,
            String phone,
            String chefCode) {

        String userId = firebaseUser.getUid();

        Map<String, Object> userMap = new HashMap<>();

        userMap.put("userId", userId);
        userMap.put("firstName", firstName);
        userMap.put("lastName", lastName);
        userMap.put("city", city);
        userMap.put("job", job);
        userMap.put("role", selectedRole);
        userMap.put("email", email);
        userMap.put("phone", phone);

        if ("chef".equals(selectedRole)) {
            userMap.put("chefCode", chefCode);
        }

        db.collection("users")
                .document(userId)
                .set(userMap)
                .addOnSuccessListener(unused -> {

                    if ("chef".equals(selectedRole)) {

                        db.collection("users")
                                .document(userId)
                                .update("chefCode", FieldValue.delete())
                                .addOnSuccessListener(unusedUpdate ->
                                        creerProfilPublic(
                                                userId,
                                                firstName,
                                                lastName
                                        )
                                )
                                .addOnFailureListener(e -> {

                                    btnRegister.setEnabled(true);
                                    auth.signOut();

                                    Toast.makeText(
                                            this,
                                            "Profil créé, mais le code chef "
                                                    + "n'a pas pu être supprimé. "
                                                    + "Contactez l'administrateur.",
                                            Toast.LENGTH_LONG
                                    ).show();
                                });

                    } else {

                        creerProfilPublic(
                                userId,
                                firstName,
                                lastName
                        );
                    }
                })
                .addOnFailureListener(e -> {

                    firebaseUser.delete()
                            .addOnCompleteListener(deleteTask -> {

                                auth.signOut();
                                btnRegister.setEnabled(true);

                                Toast.makeText(
                                        this,
                                        "Erreur lors de l'enregistrement : "
                                                + e.getMessage(),
                                        Toast.LENGTH_LONG
                                ).show();
                            });
                });
    }

    // Création du profil public utilisé par la messagerie
    private void creerProfilPublic(
            String userId,
            String firstName,
            String lastName) {

        Map<String, Object> publicProfile = new HashMap<>();

        publicProfile.put("firstName", firstName);
        publicProfile.put("lastName", lastName);
        publicProfile.put("role", selectedRole);

        db.collection("publicProfiles")
                .document(userId)
                .set(publicProfile)
                .addOnSuccessListener(unused -> {

                    terminerInscription();

                })
                .addOnFailureListener(e -> {

                    btnRegister.setEnabled(true);
                    auth.signOut();

                    Toast.makeText(
                            this,
                            "Votre compte a été créé, mais votre profil "
                                    + "public n'a pas pu être enregistré : "
                                    + e.getMessage()
                                    + ". Contactez l'administrateur pour "
                                    + "finaliser votre inscription.",
                            Toast.LENGTH_LONG
                    ).show();
                });
    }

    private void terminerInscription() {

        auth.signOut();

        Toast.makeText(
                this,
                "Inscription réussie ! Vous pouvez vous connecter.",
                Toast.LENGTH_LONG
        ).show();

        Intent intent = new Intent(
                RegisterActivity.this,
                LoginActivity.class
        );

        intent.setFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK
                        | Intent.FLAG_ACTIVITY_CLEAR_TASK
        );

        startActivity(intent);
        finish();
    }

    public void clicSubmitButton(View view) {
        inscrireUtilisateur();
    }

    public void clicBackToLoginButton(View view) {
        startActivity(new Intent(this, LoginActivity.class));
        finish();
    }
}