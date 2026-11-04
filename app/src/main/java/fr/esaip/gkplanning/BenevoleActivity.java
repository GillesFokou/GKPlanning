package fr.esaip.gkplanning;

import android.app.DatePickerDialog;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import fr.esaip.gkplanning.ChatActivity;
import fr.esaip.gkplanning.R;
import fr.esaip.gkplanning.adapter.MissionAdapter;
import fr.esaip.gkplanning.data.local.MissionEntity;
import fr.esaip.gkplanning.model.MissionModel;

public class BenevoleActivity extends AppCompatActivity {

    private TextView tvBenevoleName, tvBenevoleCity;
    private Button btnDisponibilite, btnBenevoleChat;
    private RecyclerView rvBenevoleTasks, rvBenevoleCompletedTasks;

    private MissionModel missionModel;
    private MissionAdapter upcomingAdapter, completedAdapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_benevole);

        // 1. Liaison des vues
        tvBenevoleName = findViewById(R.id.tvBenevoleName);
        tvBenevoleCity = findViewById(R.id.tvBenevoleCity);
        btnDisponibilite = findViewById(R.id.btnDisponibilite);
        btnBenevoleChat = findViewById(R.id.btnBenevoleChat);
        rvBenevoleTasks = findViewById(R.id.rvBenevoleTasks);
        rvBenevoleCompletedTasks = findViewById(R.id.rvBenevoleCompletedTasks);

        // 2. Chargement des informations du profil bénévole depuis SharedPreferences
        loadBenevoleProfileInfo();

        // 3. Configuration des listes (RecyclerViews)
        upcomingAdapter = new MissionAdapter();
        rvBenevoleTasks.setLayoutManager(new LinearLayoutManager(this));
        rvBenevoleTasks.setAdapter(upcomingAdapter);

        completedAdapter = new MissionAdapter();
        rvBenevoleCompletedTasks.setLayoutManager(new LinearLayoutManager(this));
        rvBenevoleCompletedTasks.setAdapter(completedAdapter);

        // 4. Liaison avec le ViewModel pour récupérer, filtrer et séparer les tâches
        missionModel = new ViewModelProvider(this).get(MissionModel.class);
        missionModel.getAllMissions().observe(this, missions -> {
            if (missions != null) {
                List<MissionEntity> upcomingList = new ArrayList<>();
                List<MissionEntity> completedList = new ArrayList<>();

                for (MissionEntity mission : missions) {
                    if ("COMPLETED".equals(mission.getStatus())) {
                        completedList.add(mission);
                    } else {
                        upcomingList.add(mission); // PENDING ou autres statuts
                    }
                }

                // Alimentation des deux adaptateurs distincts
                upcomingAdapter.setMissions(upcomingList);
                completedAdapter.setMissions(completedList);
            }
        });

        // 5. Action du bouton Disponibilité (Ouvre le sélecteur de date)
        btnDisponibilite.setOnClickListener(v -> showAvailabilityDialog());

        // 6. Action du bouton Messagerie (Ouvre le Chat)
        btnBenevoleChat.setOnClickListener(v -> {
            Intent intent = new Intent(BenevoleActivity.this, ChatActivity.class);
            startActivity(intent);
        });
    }

    private void loadBenevoleProfileInfo() {
        SharedPreferences prefs = getSharedPreferences("UserPrefs", Context.MODE_PRIVATE);
        String firstName = prefs.getString("USER_FIRSTNAME", "Bénévole");
        String lastName = prefs.getString("USER_LASTNAME", "");
        String city = prefs.getString("USER_CITY", "Ville non renseignée");

        tvBenevoleName.setText("Nom : " + lastName + " " + firstName);
        tvBenevoleCity.setText("Ville : " + city);
    }

    /**
     * Ouvre une boîte de dialogue avec un calendrier natif pour choisir sa disponibilité
     */
    private void showAvailabilityDialog() {
        final Calendar calendar = Calendar.getInstance();
        int year = calendar.get(Calendar.YEAR);
        int month = calendar.get(Calendar.MONTH);
        int day = calendar.get(Calendar.DAY_OF_MONTH);

        DatePickerDialog datePickerDialog = new DatePickerDialog(
                this,
                (view, selectedYear, selectedMonth, selectedDay) -> {
                    // Format de la date (ex: 15/06/2026)
                    String selectedDate = selectedDay + "/" + (selectedMonth + 1) + "/" + selectedYear;

                    // Enregistrement dans Firestore
                    saveAvailabilityToFirestore(selectedDate);
                },
                year, month, day
        );

        datePickerDialog.setTitle("Sélectionnez votre date de disponibilité");
        datePickerDialog.show();
    }

    /**
     * Enregistre la disponibilité sélectionnée dans la collection Firestore "availabilities"
     */
    private void saveAvailabilityToFirestore(String date) {
        if (FirebaseAuth.getInstance().getCurrentUser() == null) {
            Toast.makeText(this, "Utilisateur non connecté", Toast.LENGTH_SHORT).show();
            return;
        }

        String userId = FirebaseAuth.getInstance().getCurrentUser().getUid();

        SharedPreferences prefs = getSharedPreferences("UserPrefs", Context.MODE_PRIVATE);
        String firstName = prefs.getString("USER_FIRSTNAME", "Bénévole");
        String lastName = prefs.getString("USER_LASTNAME", "");
        String benevoleName = firstName + " " + lastName;

        Map<String, Object> availabilityData = new HashMap<>();
        availabilityData.put("userId", userId);
        availabilityData.put("benevoleName", benevoleName);
        availabilityData.put("date", date);
        availabilityData.put("timestamp", System.currentTimeMillis());

        FirebaseFirestore.getInstance().collection("availabilities")
                .add(availabilityData)
                .addOnSuccessListener(documentReference ->
                        Toast.makeText(this, "Disponibilité enregistrée pour le " + date, Toast.LENGTH_LONG).show()
                )
                .addOnFailureListener(e ->
                        Toast.makeText(this, "Erreur d'enregistrement : " + e.getMessage(), Toast.LENGTH_LONG).show()
                );
    }
}