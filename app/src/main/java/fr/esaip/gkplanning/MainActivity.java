package fr.esaip.gkplanning;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.result.ActivityResultLauncher;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Query;
import com.journeyapps.barcodescanner.ScanContract;
import com.journeyapps.barcodescanner.ScanOptions;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import fr.esaip.gkplanning.adapter.MissionAdapter;
import fr.esaip.gkplanning.data.local.MissionEntity;
import fr.esaip.gkplanning.databinding.ActivityMainBinding;
import fr.esaip.gkplanning.model.MissionModel;

public class MainActivity extends AppCompatActivity {

    private ActivityMainBinding binding;
    private MissionModel missionModel;
    private MissionAdapter missionAdapter;

    // 1. Définition du launcher pour récupérer le résultat du scan QR Code
    private final ActivityResultLauncher<ScanOptions> barcodeLauncher = registerForActivityResult(new ScanContract(), result -> {
        if (result.getContents() == null) {
            Toast.makeText(this, "Scan annulé", Toast.LENGTH_SHORT).show();
        } else {
            String scannedMissionId = result.getContents(); // Le QR code contient l'ID de la mission

            // Mise à jour du statut dans Room (passe à "COMPLETED")
            missionModel.updateStatus(scannedMissionId, "COMPLETED");

            Toast.makeText(this, "Mission validée avec succès !", Toast.LENGTH_LONG).show();
        }
    });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);

        binding = ActivityMainBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        ViewCompat.setOnApplyWindowInsetsListener(binding.main, (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        // 2. Chargement des informations du profil Chef (Nom, Ville, Poste)
        loadChefProfileInfo();

        // 3. Configuration du RecyclerView pour les missions du chef
        missionAdapter = new MissionAdapter();
        binding.rvMissions.setLayoutManager(new LinearLayoutManager(this));
        binding.rvMissions.setAdapter(missionAdapter);

        // 4. Initialisation du ViewModel
        missionModel = new ViewModelProvider(this).get(MissionModel.class);

        // 5. Observation des données Room pour alimenter la liste et la courbe
        missionModel.getAllMissions().observe(this, missions -> {
            if (missions != null) {
                missionAdapter.setMissions(missions);
                updateLineChart(missions); // Met à jour la courbe d'évolution
            }
        });

        // 6. Chargement des disponibilités des bénévoles depuis Firestore
        loadVolunteersAvailabilities();

        // 7. Action du bouton fixe pour créer une mission
        binding.btnCreateMission.setOnClickListener(v -> showAddMissionDialog());

        // 8. Action pour ouvrir la messagerie (Chat) du Chef
        View btnOpenChat = binding.getRoot().findViewById(R.id.btnOpenChat);
        if (btnOpenChat != null) {
            btnOpenChat.setOnClickListener(v -> {
                Intent intent = new Intent(MainActivity.this, ChatActivity.class);
                startActivity(intent);
            });
        }
    }

    /**
     * Charge les informations du chef enregistrées dans les SharedPreferences lors de l'inscription
     */
    private void loadChefProfileInfo() {
        SharedPreferences prefs = getSharedPreferences("UserPrefs", Context.MODE_PRIVATE);
        String firstName = prefs.getString("USER_FIRSTNAME", "");
        String lastName = prefs.getString("USER_LASTNAME", "");
        String city = prefs.getString("USER_CITY", "");
        String job = prefs.getString("USER_JOB", "");

        // Si vous avez des TextViews correspondants dans activity_main.xml, vous pouvez les assigner ici :
        // Ex: binding.tvChefName.setText("Nom : " + firstName + " " + lastName);
        // Ex: binding.tvChefCity.setText("Ville : " + city);
        // Ex: binding.tvChefJob.setText("Poste : " + job);
    }

    /**
     * Charge et affiche en temps réel les disponibilités des bénévoles depuis Firestore
     */
    private void loadVolunteersAvailabilities() {
        FirebaseFirestore.getInstance().collection("availabilities")
                .orderBy("timestamp", Query.Direction.DESCENDING)
                .addSnapshotListener((value, error) -> {
                    if (error != null || value == null) {
                        return;
                    }

                    StringBuilder summary = new StringBuilder("Disponibilités des bénévoles :\n");
                    for (DocumentSnapshot doc : value.getDocuments()) {
                        String name = doc.getString("benevoleName");
                        String date = doc.getString("date");
                        if (name != null && date != null) {
                            summary.append("• ").append(name).append(" : ").append(date).append("\n");
                        }
                    }

                    // Assurez-vous d'avoir un TextView nommé tvAvailabilitiesList dans activity_main.xml
                    if (binding.tvAvailabilitiesList != null) {
                        if (value.isEmpty()) {
                            binding.tvAvailabilitiesList.setText("Aucune disponibilité enregistrée.");
                        } else {
                            binding.tvAvailabilitiesList.setText(summary.toString());
                        }
                    }
                });
    }

    // 9. Affichage de la boîte de dialogue pour créer une mission
    private void showAddMissionDialog() {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(50, 40, 50, 10);

        final EditText inputTitle = new EditText(this);
        inputTitle.setHint("Titre de la mission");
        layout.addView(inputTitle);

        final EditText inputDesc = new EditText(this);
        inputDesc.setHint("Description de la mission");
        layout.addView(inputDesc);

        new AlertDialog.Builder(this)
                .setTitle("Créer une nouvelle mission")
                .setView(layout)
                .setPositiveButton("Créer", (dialog, which) -> {
                    String title = inputTitle.getText().toString().trim();
                    String description = inputDesc.getText().toString().trim();

                    if (!title.isEmpty() && FirebaseAuth.getInstance().getCurrentUser() != null) {
                        String currentUserId = FirebaseAuth.getInstance().getCurrentUser().getUid();
                        String missionId = UUID.randomUUID().toString();

                        // Création de l'entité Room liée au créateur
                        MissionEntity newMission = new MissionEntity(
                                missionId,
                                title,
                                description,
                                "PENDING",       // Statut par défaut
                                currentUserId,   // Assigné / Créé par l'utilisateur connecté
                                false            // isSynced
                        );

                        missionModel.insert(newMission);
                        Toast.makeText(this, "Mission créée avec succès !", Toast.LENGTH_SHORT).show();
                    } else {
                        Toast.makeText(this, "Le titre ne peut pas être vide", Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton("Annuler", null)
                .show();
    }

    // 10. Méthode pour déclencher l'ouverture de la caméra et le scan du QR Code
    private void startQrScan() {
        ScanOptions options = new ScanOptions();
        options.setPrompt("Scannez le QR Code de validation de la mission");
        options.setBeepEnabled(true);
        options.setOrientationLocked(true);

        barcodeLauncher.launch(options);
    }

    // 11. Mise à jour de la courbe d'évolution
    private void updateLineChart(List<MissionEntity> missions) {
        ArrayList<com.github.mikephil.charting.data.Entry> entries = new ArrayList<>();

        int completedCountSoFar = 0;
        for (int i = 0; i < missions.size(); i++) {
            if ("COMPLETED".equals(missions.get(i).getStatus())) {
                completedCountSoFar++;
            }
            entries.add(new com.github.mikephil.charting.data.Entry(i + 1, completedCountSoFar));
        }

        if (entries.isEmpty()) {
            entries.add(new com.github.mikephil.charting.data.Entry(0, 0));
        }

        com.github.mikephil.charting.data.LineDataSet dataSet = new com.github.mikephil.charting.data.LineDataSet(entries, "Évolution des missions complétées");

        dataSet.setColor(android.graphics.Color.parseColor("#4CAF50"));
        dataSet.setCircleColor(android.graphics.Color.parseColor("#4CAF50"));
        dataSet.setLineWidth(2.5f);
        dataSet.setCircleRadius(5f);
        dataSet.setDrawValues(true);
        dataSet.setValueTextColor(android.graphics.Color.DKGRAY);

        com.github.mikephil.charting.data.LineData lineData = new com.github.mikephil.charting.data.LineData(dataSet);

        binding.lineChartMissions.setData(lineData);
        binding.lineChartMissions.getDescription().setEnabled(false);
        binding.lineChartMissions.getXAxis().setGranularity(1f);
        binding.lineChartMissions.getAxisRight().setEnabled(false);
        binding.lineChartMissions.animateX(1000);
        binding.lineChartMissions.invalidate();
    }
}