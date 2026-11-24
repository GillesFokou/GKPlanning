package fr.esaip.gkplanning;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.journeyapps.barcodescanner.ScanContract;
import com.journeyapps.barcodescanner.ScanOptions;

import com.google.android.material.datepicker.MaterialDatePicker;
import com.google.android.material.datepicker.CalendarConstraints;
import com.google.android.material.datepicker.DateValidatorPointForward;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;
import androidx.core.util.Pair;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import fr.esaip.gkplanning.adapter.MissionAdapter;
import fr.esaip.gkplanning.authentification.LoginActivity;
import fr.esaip.gkplanning.data.ParticipationRepository;
import fr.esaip.gkplanning.data.local.MissionEntity;
import fr.esaip.gkplanning.model.MissionModel;

public class BenevoleActivity extends AppCompatActivity {

    private TextView tvBenevoleName, tvBenevolePrenom, tvBenevoleCity;
    private Button btnIndisponibilite, btnBenevoleChat, btnLogout;
    private RecyclerView rvBenevoleTasks, rvBenevoleCompletedTasks;

    private MissionModel missionModel;
    private MissionAdapter upcomingAdapter, completedAdapter;

    private ParticipationRepository participationRepository;

    // Écoute des messages non lus (pastille du bouton Messagerie)
    private ListenerRegistration unreadListener;

    private MissionEntity missionEnCoursDeScan;

    private final ActivityResultLauncher<ScanOptions> barcodeLauncher =
            registerForActivityResult(new ScanContract(), result -> {
                if (result.getContents() == null) {
                    Toast.makeText(this, "Scan annulé", Toast.LENGTH_SHORT).show();
                } else if (missionEnCoursDeScan != null
                        && result.getContents().equals(missionEnCoursDeScan.getId())) {
                    missionModel.updateStatus(missionEnCoursDeScan.getId(), "COMPLETED");
                    Toast.makeText(this, "Mission validée avec succès !", Toast.LENGTH_LONG).show();
                } else {
                    Toast.makeText(this, "Ce QR Code ne correspond pas à cette mission", Toast.LENGTH_LONG).show();
                }
                missionEnCoursDeScan = null;
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        if (FirebaseAuth.getInstance().getCurrentUser() == null) {
            goToLogin();
            return;
        }

        String role = getSharedPreferences("UserPrefs", MODE_PRIVATE)
                .getString("USER_ROLE", "benevole");

        if ("chef".equalsIgnoreCase(role)) {
            startActivity(new Intent(this, MainActivity.class));
            finish();
            return;
        }

        setContentView(R.layout.activity_benevole);

        tvBenevoleName = findViewById(R.id.tvBenevoleName);
        tvBenevolePrenom = findViewById(R.id.tvBenevolePrenom);
        tvBenevoleCity = findViewById(R.id.tvBenevoleCity);
        btnIndisponibilite = findViewById(R.id.btnIndisponibilite);
        btnBenevoleChat = findViewById(R.id.btnBenevoleChat);
        btnLogout = findViewById(R.id.btnLogout);
        rvBenevoleTasks = findViewById(R.id.rvBenevoleTasks);
        rvBenevoleCompletedTasks = findViewById(R.id.rvBenevoleCompletedTasks);

        loadBenevoleProfileInfo();

        // Rendre le bénévole visible dans la messagerie des autres
        PublicProfileHelper.save(this);

        // Pastille : nombre de messages non lus sur le bouton Messagerie
        unreadListener = UnreadBadgeHelper.listen(findViewById(R.id.tvBadgeMessages));

        participationRepository = new ParticipationRepository();

        upcomingAdapter = new MissionAdapter(false);
        upcomingAdapter.setOnMissionActionListener(new MissionAdapter.OnMissionActionListener() {

            @Override
            public void onChoiceChanged(MissionEntity mission, boolean checked) {

                SharedPreferences prefs = getSharedPreferences(
                        "UserPrefs",
                        Context.MODE_PRIVATE
                );

                String firstName = prefs.getString("USER_FIRSTNAME", "Bénévole");
                String lastName = prefs.getString("USER_LASTNAME", "");

                String benevoleName = (firstName + " " + lastName).trim();

                if (checked) {

                    participationRepository.participer(
                            mission.getId(),
                            benevoleName
                    ).addOnSuccessListener(unused -> {

                        Toast.makeText(
                                BenevoleActivity.this,
                                "Participation enregistrée !",
                                Toast.LENGTH_SHORT
                        ).show();

                    }).addOnFailureListener(e -> {

                        upcomingAdapter.setParticipationState(
                                mission.getId(),
                                false
                        );

                        Toast.makeText(
                                BenevoleActivity.this,
                                "Impossible de participer : " + e.getMessage(),
                                Toast.LENGTH_LONG
                        ).show();

                    });

                } else {

                    participationRepository.annulerParticipation(
                            mission.getId()
                    ).addOnSuccessListener(unused -> {

                        Toast.makeText(
                                BenevoleActivity.this,
                                "Participation annulée",
                                Toast.LENGTH_SHORT
                        ).show();

                    }).addOnFailureListener(e -> {

                        upcomingAdapter.setParticipationState(
                                mission.getId(),
                                true
                        );

                        Toast.makeText(
                                BenevoleActivity.this,
                                "Impossible d'annuler : " + e.getMessage(),
                                Toast.LENGTH_LONG
                        ).show();

                    });
                }
            }

            @Override
            public void onScanClicked(MissionEntity mission) {
                missionEnCoursDeScan = mission;
                startQrScan();
            }

            @Override
            public void onCancelParticipation(MissionEntity mission) {

                participationRepository.annulerParticipation(
                        mission.getId()
                ).addOnSuccessListener(unused -> {

                    upcomingAdapter.setParticipationState(
                            mission.getId(),
                            false
                    );

                    Toast.makeText(
                            BenevoleActivity.this,
                            "Participation annulée",
                            Toast.LENGTH_SHORT
                    ).show();

                }).addOnFailureListener(e -> {

                    Toast.makeText(
                            BenevoleActivity.this,
                            "Erreur : " + e.getMessage(),
                            Toast.LENGTH_LONG
                    ).show();

                });
            }

            @Override
            public void onDeleteMission(MissionEntity mission) {
                // La suppression globale est réservée au chef.
            }
        });

        rvBenevoleTasks.setLayoutManager(new LinearLayoutManager(this));
        rvBenevoleTasks.setAdapter(upcomingAdapter);

        completedAdapter = new MissionAdapter(true);
        rvBenevoleCompletedTasks.setLayoutManager(new LinearLayoutManager(this));
        rvBenevoleCompletedTasks.setAdapter(completedAdapter);

        String userId = FirebaseAuth.getInstance().getCurrentUser().getUid();

        missionModel = new ViewModelProvider(this).get(MissionModel.class);

        missionModel.fetchMissionsFromServer(userId);

        missionModel.getMissionsForUser(userId).observe(this, missions -> {

            if (missions != null) {

                List<MissionEntity> upcomingList = new ArrayList<>();
                List<MissionEntity> completedList = new ArrayList<>();

                for (MissionEntity mission : missions) {

                    if ("COMPLETED".equalsIgnoreCase(mission.getStatus())) {
                        completedList.add(mission);
                    } else {
                        upcomingList.add(mission);
                    }
                }

                upcomingAdapter.setMissions(upcomingList);
                completedAdapter.setMissions(completedList);
            }
        });

        // Écouter les participations du bénévole connecté
        participationRepository.ecouterMesParticipations().observe(this, participations -> {

            if (participations != null && upcomingAdapter != null) {
                upcomingAdapter.setParticipations(participations);
            }
        });

        missionModel.getSyncError().observe(this, message ->
                Toast.makeText(this, message, Toast.LENGTH_LONG).show());

        btnIndisponibilite.setOnClickListener(v -> showAvailabilityDialog());

        btnBenevoleChat.setOnClickListener(v ->
                startActivity(new Intent(BenevoleActivity.this, ChatActivity.class)));

        if (btnLogout != null) {
            btnLogout.setOnClickListener(v -> {
                FirebaseAuth.getInstance().signOut();
                getSharedPreferences("UserPrefs", MODE_PRIVATE).edit().clear().apply();
                goToLogin();
            });
        }
    }

    private void startQrScan() {
        ScanOptions options = new ScanOptions();
        options.setPrompt("Scannez le QR Code de la mission pour la valider");
        options.setBeepEnabled(true);
        options.setOrientationLocked(true);
        barcodeLauncher.launch(options);
    }

    private void goToLogin() {
        Intent i = new Intent(this, LoginActivity.class);
        i.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(i);
        finish();
    }

    private void loadBenevoleProfileInfo() {
        SharedPreferences prefs = getSharedPreferences("UserPrefs", Context.MODE_PRIVATE);

        String firstName = prefs.getString("USER_FIRSTNAME", "Bénévole");
        String lastName = prefs.getString("USER_LASTNAME", "");
        String city = prefs.getString("USER_CITY", "Ville non renseignée");

        if (tvBenevolePrenom != null) {
            tvBenevoleName.setText("Nom : " + lastName);
            tvBenevolePrenom.setText("Prénom : " + firstName);
        } else {
            tvBenevoleName.setText("Nom : " + lastName + " " + firstName);
        }

        tvBenevoleCity.setText("Ville : " + city);
    }

    private void showAvailabilityDialog() {

        // Récupérer la date actuelle en UTC
        Calendar calendar = Calendar.getInstance(
                TimeZone.getTimeZone("UTC")
        );

        calendar.set(Calendar.HOUR_OF_DAY, 0);
        calendar.set(Calendar.MINUTE, 0);
        calendar.set(Calendar.SECOND, 0);
        calendar.set(Calendar.MILLISECOND, 0);

        long today = calendar.getTimeInMillis();

        CalendarConstraints constraints =
                new CalendarConstraints.Builder()
                        .setValidator(
                                DateValidatorPointForward.from(today)
                        )
                        .build();

        MaterialDatePicker.Builder<Pair<Long, Long>> builder =
                MaterialDatePicker.Builder.dateRangePicker();

        builder.setTitleText("Sélectionnez votre période d'indisponibilité");

        builder.setCalendarConstraints(constraints);

        MaterialDatePicker<Pair<Long, Long>> datePicker =
                builder.build();

        // Récupérer les deux dates sélectionnées
        datePicker.addOnPositiveButtonClickListener(selection -> {

            if (selection.first != null && selection.second != null) {

                SimpleDateFormat format =
                        new SimpleDateFormat("dd/MM/yyyy", Locale.FRANCE);

                format.setTimeZone(TimeZone.getTimeZone("UTC"));

                String dateDebut = format.format(
                        new Date(selection.first)
                );

                String dateFin = format.format(
                        new Date(selection.second)
                );

                saveAvailabilityToFirestore(dateDebut, dateFin);
            }
        });

        datePicker.show(
                getSupportFragmentManager(),
                "AVAILABILITY_DATE_RANGE"
        );
    }

    private void saveAvailabilityToFirestore(
            String dateDebut,
            String dateFin) {

        if (FirebaseAuth.getInstance().getCurrentUser() == null) {
            Toast.makeText(
                    this,
                    "Utilisateur non connecté",
                    Toast.LENGTH_SHORT
            ).show();
            return;
        }

        String userId = FirebaseAuth.getInstance()
                .getCurrentUser().getUid();

        SharedPreferences prefs = getSharedPreferences(
                "UserPrefs",
                Context.MODE_PRIVATE
        );

        String firstName = prefs.getString("USER_FIRSTNAME", "Bénévole");
        String lastName = prefs.getString("USER_LASTNAME", "");

        String benevoleName = firstName + " " + lastName;

        // Préparer les données Firestore
        Map<String, Object> availabilityData = new HashMap<>();

        availabilityData.put("userId", userId);
        availabilityData.put("benevoleName", benevoleName);

        availabilityData.put("dateDebut", dateDebut);
        availabilityData.put("dateFin", dateFin);

        // Conserver le champ date pour compatibilité avec l'ancien code
        availabilityData.put("date", dateDebut);

        availabilityData.put("timestamp", System.currentTimeMillis());

        // Enregistrer dans Firebase
        FirebaseFirestore.getInstance()
                .collection("availabilities")
                .add(availabilityData)

                .addOnSuccessListener(documentReference -> {

                    Toast.makeText(
                            this,
                            "Indisponibilité enregistrée du "
                                    + dateDebut + " au " + dateFin,
                            Toast.LENGTH_LONG
                    ).show();

                })

                .addOnFailureListener(e -> {

                    Toast.makeText(
                            this,
                            "Erreur d'enregistrement : " + e.getMessage(),
                            Toast.LENGTH_LONG
                    ).show();

                });
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();

        if (unreadListener != null) {
            unreadListener.remove();
        }

        if (participationRepository != null) {
            participationRepository.stopEcouterMesParticipations();
        }
    }
}