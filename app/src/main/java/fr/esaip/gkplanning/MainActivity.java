package fr.esaip.gkplanning;

import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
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
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.Query;
import com.google.zxing.BarcodeFormat;
import com.journeyapps.barcodescanner.BarcodeEncoder;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

import fr.esaip.gkplanning.adapter.AvailabilityAdapter;
import fr.esaip.gkplanning.adapter.MissionTableAdapter;
import fr.esaip.gkplanning.authentification.LoginActivity;
import fr.esaip.gkplanning.data.local.MissionEntity;
import fr.esaip.gkplanning.databinding.ActivityMainBinding;
import fr.esaip.gkplanning.model.MissionModel;

public class MainActivity extends AppCompatActivity {

    private ActivityMainBinding binding;

    private MissionModel missionModel;
    private MissionTableAdapter missionAdapter;
    private AvailabilityAdapter availabilityAdapter;

    private ListenerRegistration availabilitiesListener;
    private ListenerRegistration messagesListener;

    // Dernière liste de missions reçue, et missions qui existent sur le serveur
    private List<MissionEntity> lastMissions = new ArrayList<>();
    private Set<String> serverIds = null;
    private ListenerRegistration serverMissionsListener;

    // Rafraîchissement régulier : une mission expirée disparaît d'elle-même
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable ticker = new Runnable() {
        @Override
        public void run() {
            refreshMissionList();
            handler.postDelayed(this, 30000);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // Vérifier la connexion Firebase
        if (FirebaseAuth.getInstance().getCurrentUser() == null) {
            goToLogin();
            return;
        }

        // Vérifier le rôle de l'utilisateur
        String role = getSharedPreferences("UserPrefs", MODE_PRIVATE)
                .getString("USER_ROLE", "benevole");

        if (!"chef".equalsIgnoreCase(role)) {
            startActivity(new Intent(this, BenevoleActivity.class));
            finish();
            return;
        }

        EdgeToEdge.enable(this);

        binding = ActivityMainBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        ViewCompat.setOnApplyWindowInsetsListener(binding.main, (v, insets) -> {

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
        });

        // Charger les informations du chef
        loadChefProfileInfo();

        // Rendre le chef visible dans la messagerie des bénévoles
        PublicProfileHelper.save(this);
        showDateTime();

        // Initialiser la liste des missions
        missionAdapter = new MissionTableAdapter(
                mission -> showQrDialog(mission)
        );

        // Suppression d'une mission (bouton poubelle)
        missionAdapter.setOnDeleteClickListener(
                mission -> confirmDeleteMission(mission)
        );

        binding.rvMissions.setLayoutManager(
                new LinearLayoutManager(this)
        );

        binding.rvMissions.setAdapter(missionAdapter);

        // Initialiser le ViewModel
        missionModel = new ViewModelProvider(this)
                .get(MissionModel.class);

        missionModel.listenAllMissions();

        missionModel.getAllMissions().observe(this, missions -> {

            if (missions != null) {
                lastMissions = missions;
                refreshMissionList();
            }
        });

        // Les missions supprimées sur le serveur ne doivent plus s'afficher
        listenServerMissionIds();

        // Vérifier toutes les 30 secondes si une mission est arrivée à expiration
        handler.postDelayed(ticker, 30000);

        missionModel.getSyncError().observe(this, message -> {

            if (message != null) {
                Toast.makeText(
                        this,
                        message,
                        Toast.LENGTH_LONG
                ).show();
            }
        });

        // Initialiser les disponibilités des bénévoles
        availabilityAdapter = new AvailabilityAdapter();

        binding.rvAvailabilities.setLayoutManager(
                new LinearLayoutManager(this)
        );

        binding.rvAvailabilities.setAdapter(availabilityAdapter);

        loadVolunteersAvailabilities();

        // Écouter les messages non lus
        listenUnreadMessages();

        binding.btnBenevoleChat.setOnClickListener(v -> {
            Intent intent = new Intent(
                    MainActivity.this,
                    ChatActivity.class
            );

            startActivity(intent);
        });


        binding.btnCreateMission.setOnClickListener(v ->
                showAddMissionDialog()
        );

        // Déconnexion
        binding.btnLogout.setOnClickListener(v -> {

            FirebaseAuth.getInstance().signOut();

            getSharedPreferences("UserPrefs", MODE_PRIVATE)
                    .edit()
                    .clear()
                    .apply();

            goToLogin();
        });
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();

        handler.removeCallbacks(ticker);

        if (serverMissionsListener != null) {
            serverMissionsListener.remove();
        }

        if (availabilitiesListener != null) {
            availabilitiesListener.remove();
        }

        if (messagesListener != null) {
            messagesListener.remove();
        }
    }

    private void goToLogin() {

        Intent intent = new Intent(
                this,
                LoginActivity.class
        );

        intent.setFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK |
                        Intent.FLAG_ACTIVITY_CLEAR_TASK
        );

        startActivity(intent);
        finish();
    }

    private void loadChefProfileInfo() {

        SharedPreferences prefs = getSharedPreferences(
                "UserPrefs",
                Context.MODE_PRIVATE
        );

        String firstName = prefs.getString("USER_FIRSTNAME", "");
        String lastName = prefs.getString("USER_LASTNAME", "");
        String city = prefs.getString("USER_CITY", "");

        binding.tvBenevoleName.setText("Nom : " + lastName);
        binding.rvBenevoles.setText("Prénom : " + firstName);
        binding.tvBenevoleCity.setText("Ville : " + city);
        binding.tvRoleLabel.setText("Responsable");
    }

    private void showDateTime() {

        String maintenant = new SimpleDateFormat(
                "dd/MM/yyyy HH:mm",
                Locale.FRANCE
        ).format(new Date());

        binding.tvDateTime.setText(maintenant);
    }

    private void loadVolunteersAvailabilities() {

        availabilitiesListener = FirebaseFirestore.getInstance()
                .collection("availabilities")
                .orderBy("timestamp", Query.Direction.DESCENDING)
                .addSnapshotListener((value, error) -> {

                    if (error != null) {
                        Toast.makeText(
                                this,
                                "Erreur de chargement des disponibilités : "
                                        + error.getMessage(),
                                Toast.LENGTH_LONG
                        ).show();
                        return;
                    }

                    if (value == null) {
                        return;
                    }

                    List<AvailabilityAdapter.Item> items =
                            new ArrayList<>();

                    for (DocumentSnapshot doc : value.getDocuments()) {

                        String name = doc.getString("benevoleName");
                        String date = doc.getString("date");

                        if (name != null && date != null) {
                            items.add(
                                    new AvailabilityAdapter.Item(name, date)
                            );
                        }
                    }

                    availabilityAdapter.setItems(items);

                    boolean vide = items.isEmpty();

                    binding.rvAvailabilities.setVisibility(
                            vide ? View.GONE : View.VISIBLE
                    );

                    binding.tvAvailabilitiesList.setVisibility(
                            vide ? View.VISIBLE : View.GONE
                    );

                    if (vide) {
                        binding.tvAvailabilitiesList.setText(
                                "Aucune indisponibilité enregistrée."
                        );
                    }
                });
    }

    // Écoute les identifiants des missions qui existent vraiment sur le serveur
    private void listenServerMissionIds() {

        serverMissionsListener = FirebaseFirestore.getInstance()
                .collection("missions")
                .addSnapshotListener((value, error) -> {

                    if (error != null || value == null) {
                        return;
                    }

                    Set<String> ids = new HashSet<>();

                    for (DocumentSnapshot doc : value.getDocuments()) {
                        ids.add(doc.getId());
                    }

                    serverIds = ids;
                    refreshMissionList();
                });
    }

    // Liste du tableau de bord : ni terminées, ni expirées, ni supprimées.
    // Le camembert compte toutes les missions créées (même retirées de la liste).
    private void refreshMissionList() {

        long maintenant = System.currentTimeMillis();

        List<MissionEntity> enCours = new ArrayList<>();
        List<MissionEntity> pourLeGraphique = new ArrayList<>();

        for (MissionEntity mission : lastMissions) {

            // Mission supprimée sur le serveur : on l'ignore
            if (serverIds != null && !serverIds.contains(mission.getId())) {
                continue;
            }

            boolean terminee = "COMPLETED".equalsIgnoreCase(mission.getStatus());
            boolean expiree = mission.getExpirationAt() <= maintenant;

            if (!terminee && !expiree) {
                enCours.add(mission);
            }

            // Statistiques : toutes les missions comptent,
            // qu'elles soient faites, en cours ou expirées
            pourLeGraphique.add(mission);
        }

        missionAdapter.setMissions(enCours);
        updateLineChart(pourLeGraphique);
    }

    // Pastille : messages privés non lus + messages du salon général
    private void listenUnreadMessages() {
        messagesListener = UnreadBadgeHelper.listen(binding.tvBadgeMessages);
    }

    // Demander confirmation avant de supprimer une mission
    private void confirmDeleteMission(MissionEntity mission) {

        new AlertDialog.Builder(this)
                .setTitle("Supprimer la mission")
                .setMessage("Voulez-vous vraiment supprimer « "
                        + mission.getTitle() + " » ?")
                .setPositiveButton("Supprimer",
                        (dialog, which) -> deleteMission(mission))
                .setNegativeButton("Annuler", null)
                .show();
    }

    // Supprimer la mission dans Firestore (réservé au chef par les règles)
    private void deleteMission(MissionEntity mission) {

        String id = mission.getId();

        if (id == null || id.isEmpty()) {
            Toast.makeText(
                    this,
                    "Mission sans identifiant",
                    Toast.LENGTH_SHORT
            ).show();
            return;
        }

        FirebaseFirestore.getInstance()
                .collection("missions")
                .document(id)
                .delete()
                .addOnSuccessListener(unused ->
                        Toast.makeText(
                                this,
                                "Mission supprimée",
                                Toast.LENGTH_SHORT
                        ).show())
                .addOnFailureListener(e ->
                        Toast.makeText(
                                this,
                                "Suppression impossible : " + e.getMessage(),
                                Toast.LENGTH_LONG
                        ).show());
    }

    // Afficher le QR Code de la mission
    private void showQrDialog(MissionEntity mission) {

        String contenu = mission.getId();

        if (contenu == null || contenu.isEmpty()) {

            Toast.makeText(
                    this,
                    "Mission sans identifiant",
                    Toast.LENGTH_SHORT
            ).show();

            return;
        }

        try {

            Bitmap bitmap = new BarcodeEncoder().encodeBitmap(
                    contenu,
                    BarcodeFormat.QR_CODE,
                    600,
                    600
            );

            ImageView imageView = new ImageView(this);

            imageView.setImageBitmap(bitmap);
            imageView.setAdjustViewBounds(true);
            imageView.setPadding(40, 40, 40, 40);

            new AlertDialog.Builder(this)
                    .setTitle("QR Code : " + mission.getTitle())
                    .setView(imageView)
                    .setPositiveButton(
                            "Fermer",
                            (dialog, which) -> dialog.dismiss()
                    )
                    .show();

        } catch (Exception e) {

            Toast.makeText(
                    this,
                    "Erreur lors de la génération du QR Code",
                    Toast.LENGTH_SHORT
            ).show();
        }
    }

    // Créer une nouvelle mission
    private void showAddMissionDialog() {

        LinearLayout layout = new LinearLayout(this);

        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(50, 40, 50, 10);

        EditText inputTitle = new EditText(this);
        inputTitle.setHint("Titre de la mission");
        layout.addView(inputTitle);

        EditText inputDesc = new EditText(this);
        inputDesc.setHint("Description de la mission");
        layout.addView(inputDesc);

        EditText inputLocation = new EditText(this);
        inputLocation.setHint(
                "Lieu ou lien carte (ex : 12 rue de la Paix, Angers)"
        );
        layout.addView(inputLocation);

        EditText inputMaxVolunteers = new EditText(this);
        inputMaxVolunteers.setHint("Nombre maximum de bénévoles");
        inputMaxVolunteers.setInputType(InputType.TYPE_CLASS_NUMBER);
        layout.addView(inputMaxVolunteers);

        Calendar expirationCalendar = Calendar.getInstance();

        final boolean[] dateChoisie = {false};
        final boolean[] heureChoisie = {false};

        TextView tvExpirationDate = new TextView(this);
        tvExpirationDate.setText("Date d'expiration : non choisie");
        tvExpirationDate.setPadding(0, 20, 0, 10);
        layout.addView(tvExpirationDate);

        TextView tvExpirationTime = new TextView(this);
        tvExpirationTime.setText("Heure d'expiration : non choisie");
        tvExpirationTime.setPadding(0, 10, 0, 10);
        layout.addView(tvExpirationTime);

        android.widget.Button btnChooseDate =
                new android.widget.Button(this);

        btnChooseDate.setText("Choisir la date");
        layout.addView(btnChooseDate);

        btnChooseDate.setOnClickListener(v -> {

            Calendar calendar = Calendar.getInstance();

            DatePickerDialog datePicker = new DatePickerDialog(
                    this,
                    (view, year, month, dayOfMonth) -> {

                        expirationCalendar.set(Calendar.YEAR, year);
                        expirationCalendar.set(Calendar.MONTH, month);
                        expirationCalendar.set(
                                Calendar.DAY_OF_MONTH,
                                dayOfMonth
                        );

                        dateChoisie[0] = true;

                        tvExpirationDate.setText(
                                "Date d'expiration : " +
                                        String.format(
                                                Locale.FRANCE,
                                                "%02d/%02d/%04d",
                                                dayOfMonth,
                                                month + 1,
                                                year
                                        )
                        );
                    },
                    calendar.get(Calendar.YEAR),
                    calendar.get(Calendar.MONTH),
                    calendar.get(Calendar.DAY_OF_MONTH)
            );

            datePicker.show();
        });

        android.widget.Button btnChooseTime =
                new android.widget.Button(this);

        btnChooseTime.setText("Choisir l'heure");
        layout.addView(btnChooseTime);

        btnChooseTime.setOnClickListener(v -> {

            Calendar calendar = Calendar.getInstance();

            TimePickerDialog timePicker = new TimePickerDialog(
                    this,
                    (view, hourOfDay, minute) -> {

                        expirationCalendar.set(
                                Calendar.HOUR_OF_DAY,
                                hourOfDay
                        );

                        expirationCalendar.set(Calendar.MINUTE, minute);
                        expirationCalendar.set(Calendar.SECOND, 0);
                        expirationCalendar.set(Calendar.MILLISECOND, 0);

                        heureChoisie[0] = true;

                        tvExpirationTime.setText(
                                "Heure d'expiration : " +
                                        String.format(
                                                Locale.FRANCE,
                                                "%02d:%02d",
                                                hourOfDay,
                                                minute
                                        )
                        );
                    },
                    calendar.get(Calendar.HOUR_OF_DAY),
                    calendar.get(Calendar.MINUTE),
                    true
            );

            timePicker.show();
        });

        new AlertDialog.Builder(this)
                .setTitle("Créer une nouvelle mission")
                .setView(layout)
                .setPositiveButton("Créer", (dialog, which) -> {

                    String title = inputTitle.getText()
                            .toString().trim();

                    String description = inputDesc.getText()
                            .toString().trim();

                    String location = inputLocation.getText()
                            .toString().trim();

                    String maxText = inputMaxVolunteers.getText()
                            .toString().trim();

                    if (title.isEmpty()) {

                        Toast.makeText(
                                this,
                                "Le titre ne peut pas être vide",
                                Toast.LENGTH_SHORT
                        ).show();

                        return;
                    }

                    int maxVolunteers;

                    try {
                        maxVolunteers = Integer.parseInt(maxText);
                    } catch (NumberFormatException e) {
                        maxVolunteers = 0;
                    }

                    if (maxVolunteers <= 0) {

                        Toast.makeText(
                                this,
                                "Indique un nombre de bénévoles supérieur à zéro",
                                Toast.LENGTH_SHORT
                        ).show();

                        return;
                    }

                    if (!dateChoisie[0] || !heureChoisie[0]) {

                        Toast.makeText(
                                this,
                                "Choisis la date et l'heure d'expiration",
                                Toast.LENGTH_SHORT
                        ).show();

                        return;
                    }

                    long expirationAt =
                            expirationCalendar.getTimeInMillis();

                    if (expirationAt <= System.currentTimeMillis()) {

                        Toast.makeText(
                                this,
                                "La date d'expiration doit être dans le futur",
                                Toast.LENGTH_SHORT
                        ).show();

                        return;
                    }

                    if (FirebaseAuth.getInstance().getCurrentUser() == null) {

                        Toast.makeText(
                                this,
                                "Utilisateur non connecté",
                                Toast.LENGTH_SHORT
                        ).show();

                        return;
                    }

                    String currentUserId = FirebaseAuth.getInstance()
                            .getCurrentUser()
                            .getUid();

                    SharedPreferences prefs = getSharedPreferences(
                            "UserPrefs",
                            Context.MODE_PRIVATE
                    );

                    String firstName = prefs.getString(
                            "USER_FIRSTNAME",
                            ""
                    );

                    String lastName = prefs.getString(
                            "USER_LASTNAME",
                            ""
                    );

                    String createdByName =
                            (firstName + " " + lastName).trim();

                    String missionId = UUID.randomUUID().toString();

                    // Le statut doit être "PENDING" : les règles Firestore
                    // n'autorisent la participation que sur une mission PENDING
                    MissionEntity newMission = new MissionEntity(
                            missionId,
                            title,
                            description,
                            "PENDING",
                            "",
                            currentUserId,
                            createdByName,
                            maxVolunteers,
                            expirationAt,
                            false
                    );

                    newMission.setLocation(location);

                    missionModel.insert(newMission);

                    Toast.makeText(
                            this,
                            "Mission créée avec succès !",
                            Toast.LENGTH_SHORT
                    ).show();
                })
                .setNegativeButton("Annuler", null)
                .show();
    }

    private void updateLineChart(List<MissionEntity> missions) {

        int faites = 0;

        for (MissionEntity mission : missions) {

            if ("COMPLETED".equalsIgnoreCase(mission.getStatus())) {
                faites++;
            }
        }

        GraphiqueHelper.afficher(
                binding.pieChartMissions,
                faites,
                missions.size() - faites
        );
    }
}