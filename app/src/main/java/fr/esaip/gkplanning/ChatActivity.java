package fr.esaip.gkplanning;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.QuerySnapshot;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import fr.esaip.gkplanning.adapter.ChatAdapter;
import fr.esaip.gkplanning.model.Message;

public class ChatActivity extends AppCompatActivity {

    // Identifiant du salon général (messages envoyés à tout le monde)
    private static final String GLOBAL_ID = "ALL";

    private EditText etMessageInput;
    private Button btnSendMessage;
    private RecyclerView rvChatMessages;
    private Spinner spRecipients;

    private FirebaseFirestore db;
    private FirebaseAuth mAuth;

    private List<Message> messageList;
    private ChatAdapter chatAdapter;

    private final List<UserProfile> recipients = new ArrayList<>();
    private final List<String> recipientNames = new ArrayList<>();

    // Nombre de messages non lus, par expéditeur
    private final Map<String, Integer> unreadBySender = new HashMap<>();
    private ArrayAdapter<String> recipientsAdapter;
    private TextView tvUnreadInfo;

    private final Map<String, Message> conversationMessages = new HashMap<>();

    private ListenerRegistration sentMessagesListener;
    private ListenerRegistration receivedMessagesListener;
    private ListenerRegistration recipientsListener;
    private ListenerRegistration unreadListener;

    // Messages du salon général reçus des autres (leurs dates)
    private final List<Long> globalTimes = new ArrayList<>();
    private int globalUnread = 0;
    private ListenerRegistration globalUnreadListener;

    private String currentUserId;
    private String currentUserName;
    private String selectedReceiverId;
    private String selectedReceiverName;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_chat);

        mAuth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();

        if (mAuth.getCurrentUser() == null) {
            finish();
            return;
        }

        currentUserId = mAuth.getCurrentUser().getUid();

        SharedPreferences prefs = getSharedPreferences(
                "UserPrefs", Context.MODE_PRIVATE);

        String firstName = prefs.getString("USER_FIRSTNAME", "Utilisateur");
        String lastName = prefs.getString("USER_LASTNAME", "");

        currentUserName = (firstName + " " + lastName).trim();

        etMessageInput = findViewById(R.id.etMessageInput);
        btnSendMessage = findViewById(R.id.btnSendMessage);
        rvChatMessages = findViewById(R.id.rvChatMessages);
        spRecipients = findViewById(R.id.spRecipients);
        tvUnreadInfo = findViewById(R.id.tvUnreadInfo);

        messageList = new ArrayList<>();

        LinearLayoutManager layoutManager =
                new LinearLayoutManager(this);

        layoutManager.setStackFromEnd(true);

        rvChatMessages.setLayoutManager(layoutManager);

        chatAdapter = new ChatAdapter(messageList);
        rvChatMessages.setAdapter(chatAdapter);

        // Liste des destinataires : adaptateur créé une seule fois
        recipientsAdapter = new ArrayAdapter<>(
                this,
                android.R.layout.simple_spinner_item,
                recipientNames
        );
        recipientsAdapter.setDropDownViewResource(
                android.R.layout.simple_spinner_dropdown_item
        );
        spRecipients.setAdapter(recipientsAdapter);

        // Le choix du destinataire est écouté une seule fois
        spRecipients.setOnItemSelectedListener(
                new AdapterView.OnItemSelectedListener() {

                    @Override
                    public void onItemSelected(
                            AdapterView<?> parent,
                            View view,
                            int position,
                            long id) {

                        if (position >= 0 && position < recipients.size()) {
                            openConversation(recipients.get(position));
                        }
                    }

                    @Override
                    public void onNothingSelected(AdapterView<?> parent) {
                    }
                });

        // Rendre l'utilisateur visible dans la liste des autres
        PublicProfileHelper.save(this);

        loadRecipients();
        listenUnreadBySender();
        listenGlobalUnread();

        btnSendMessage.setOnClickListener(v -> {
            String text = etMessageInput.getText().toString().trim();

            if (text.isEmpty()) {
                Toast.makeText(this,
                        "Écrivez un message.",
                        Toast.LENGTH_SHORT).show();
                return;
            }

            if (selectedReceiverId == null) {
                Toast.makeText(this,
                        "Sélectionnez un destinataire.",
                        Toast.LENGTH_SHORT).show();
                return;
            }

            sendMessage(text);
        });
    }

    private void loadRecipients() {

        recipientsListener = db.collection("publicProfiles")
                .addSnapshotListener((value, error) -> {

                    if (error != null) {
                        Toast.makeText(this,
                                "Erreur de chargement des utilisateurs : "
                                        + error.getMessage(),
                                Toast.LENGTH_LONG).show();
                        return;
                    }

                    if (value == null) return;

                    String previouslySelectedId = selectedReceiverId;

                    recipients.clear();
                    recipientNames.clear();

                    // Premier choix : discussion générale
                    recipients.add(new UserProfile(GLOBAL_ID, "Tout le monde", ""));

                    for (DocumentSnapshot doc : value.getDocuments()) {

                        String uid = doc.getId();

                        if (uid.equals(currentUserId)) {
                            continue;
                        }

                        String firstName =
                                doc.getString("firstName");

                        String lastName =
                                doc.getString("lastName");

                        String role =
                                doc.getString("role");

                        if (firstName == null) firstName = "";
                        if (lastName == null) lastName = "";
                        if (role == null) role = "";

                        String fullName =
                                (firstName + " " + lastName).trim();

                        if (fullName.isEmpty()) {
                            fullName = "Utilisateur";
                        }

                        String roleLabel = role.equals("chef")
                                ? "Chef"
                                : role.equals("benevole")
                                  ? "Bénévole"
                                  : role;

                        UserProfile profile = new UserProfile(
                                uid,
                                fullName,
                                roleLabel
                        );

                        recipients.add(profile);
                    }

                    refreshRecipientNames();

                    int selectedPosition = 0;

                    if (previouslySelectedId != null) {
                        for (int i = 0; i < recipients.size(); i++) {
                            if (recipients.get(i).uid.equals(
                                    previouslySelectedId)) {
                                selectedPosition = i;
                                break;
                            }
                        }
                    }

                    // Déclenche onItemSelected, qui ouvre la conversation
                    spRecipients.setSelection(selectedPosition);
                });
    }

    // Reconstruit les noms de la liste, avec la bulle des messages non lus
    private void refreshRecipientNames() {

        recipientNames.clear();

        for (UserProfile p : recipients) {

            if (GLOBAL_ID.equals(p.uid)) {

                String labelGlobal = "Tout le monde (discussion générale)";

                // Bulle : nouveaux messages dans le salon général
                if (globalUnread > 0 && !GLOBAL_ID.equals(selectedReceiverId)) {
                    labelGlobal = "\u25CF " + globalUnread + "  " + labelGlobal;
                }

                recipientNames.add(labelGlobal);
                continue;
            }

            String label = p.name + " (" + p.role + ")";

            Integer n = unreadBySender.get(p.uid);

            // La bulle reste tant que la discussion n'est pas ouverte
            if (n != null && n > 0 && !p.uid.equals(selectedReceiverId)) {
                label = "\u25CF " + n + "  " + label;
            }

            recipientNames.add(label);
        }

        recipientsAdapter.notifyDataSetChanged();
    }

    // Bandeau rouge : qui m'a écrit et combien de messages
    private void updateUnreadInfo() {

        int total = 0;
        StringBuilder noms = new StringBuilder();

        // Messages du salon général non lus
        if (globalUnread > 0 && !GLOBAL_ID.equals(selectedReceiverId)) {
            total += globalUnread;
            noms.append("Tout le monde (").append(globalUnread).append(")");
        }

        for (UserProfile p : recipients) {

            if (GLOBAL_ID.equals(p.uid) || p.uid.equals(selectedReceiverId)) {
                continue;
            }

            Integer n = unreadBySender.get(p.uid);

            if (n == null || n <= 0) continue;

            total += n;

            if (noms.length() > 0) noms.append(", ");
            noms.append(p.name).append(" (").append(n).append(")");
        }

        if (total == 0) {
            tvUnreadInfo.setVisibility(View.GONE);
        } else {
            tvUnreadInfo.setText(
                    total + (total > 1 ? " nouveaux messages : " : " nouveau message : ")
                            + noms);
            tvUnreadInfo.setVisibility(View.VISIBLE);
        }
    }

    // Écoute les messages non lus reçus, regroupés par expéditeur
    private void listenUnreadBySender() {

        unreadListener = db.collection("messages")
                .whereEqualTo("receiverId", currentUserId)
                .whereEqualTo("read", false)
                .addSnapshotListener((value, error) -> {

                    if (error != null || value == null) return;

                    unreadBySender.clear();

                    for (DocumentSnapshot doc : value.getDocuments()) {

                        String sender = doc.getString("senderId");

                        if (sender == null) continue;

                        Integer n = unreadBySender.get(sender);
                        unreadBySender.put(sender, n == null ? 1 : n + 1);
                    }

                    refreshRecipientNames();
                    updateUnreadInfo();
                });
    }

    // Écoute les messages du salon général pour afficher la bulle
    private void listenGlobalUnread() {

        globalUnreadListener = db.collection("messages")
                .whereEqualTo("receiverId", GLOBAL_ID)
                .addSnapshotListener((value, error) -> {

                    if (error != null || value == null) return;

                    globalTimes.clear();

                    for (DocumentSnapshot doc : value.getDocuments()) {

                        String sender = doc.getString("senderId");
                        Long t = doc.getLong("timestamp");

                        if (t == null || currentUserId.equals(sender)) continue;

                        globalTimes.add(t);
                    }

                    recomputeGlobalUnread();
                    refreshRecipientNames();
                    updateUnreadInfo();
                });
    }

    private void recomputeGlobalUnread() {

        int n = 0;

        if (!GLOBAL_ID.equals(selectedReceiverId)) {

            long vu = UnreadBadgeHelper.lastGlobalSeen(this);

            for (Long t : globalTimes) {
                if (t > vu) n++;
            }
        }

        globalUnread = n;
    }

    private void openConversation(UserProfile recipient) {

        if (recipient.uid.equals(selectedReceiverId)) {
            return;
        }

        selectedReceiverId = recipient.uid;
        selectedReceiverName = recipient.name;

        // La discussion est ouverte : sa bulle disparaît
        recomputeGlobalUnread();
        refreshRecipientNames();
        updateUnreadInfo();

        stopConversationListeners();

        conversationMessages.clear();
        messageList.clear();
        chatAdapter.notifyDataSetChanged();

        listenToConversation();
    }

    private void listenToConversation() {

        if (selectedReceiverId == null) return;

        // Salon général : tous les messages envoyés à "ALL"
        if (GLOBAL_ID.equals(selectedReceiverId)) {

            sentMessagesListener = db.collection("messages")
                    .whereEqualTo("receiverId", GLOBAL_ID)
                    .addSnapshotListener((value, error) -> {

                        if (error != null) {
                            showConversationError(error.getMessage());
                            return;
                        }

                        updateConversation(value, false);
                    });

            return;
        }

        // Messages envoyés par l'utilisateur connecté
        // (pas de orderBy : le tri est fait plus bas, donc pas d'index à créer)
        sentMessagesListener = db.collection("messages")
                .whereEqualTo("senderId", currentUserId)
                .whereEqualTo("receiverId", selectedReceiverId)
                .addSnapshotListener((value, error) -> {

                    if (error != null) {
                        showConversationError(error.getMessage());
                        return;
                    }

                    updateConversation(value, false);
                });

        // Messages reçus de l'autre utilisateur
        receivedMessagesListener = db.collection("messages")
                .whereEqualTo("senderId", selectedReceiverId)
                .whereEqualTo("receiverId", currentUserId)
                .addSnapshotListener((value, error) -> {

                    if (error != null) {
                        showConversationError(error.getMessage());
                        return;
                    }

                    updateConversation(value, true);
                });
    }

    private void updateConversation(
            QuerySnapshot value,
            boolean incoming) {

        if (value == null) return;

        for (DocumentSnapshot doc : value.getDocuments()) {

            Message message = doc.toObject(Message.class);

            if (message == null) continue;

            conversationMessages.put(doc.getId(), message);

            // Marquer comme lu uniquement les messages reçus
            if (incoming
                    && currentUserId.equals(message.getReceiverId())
                    && !message.isRead()) {

                db.collection("messages")
                        .document(doc.getId())
                        .update("read", true);
            }
        }

        messageList.clear();
        messageList.addAll(conversationMessages.values());

        Collections.sort(messageList,
                Comparator.comparingLong(Message::getTimestamp));

        chatAdapter.notifyDataSetChanged();

        // Salon général affiché : ses messages sont considérés comme lus
        if (GLOBAL_ID.equals(selectedReceiverId)) {

            long dernier = System.currentTimeMillis();

            for (Message m : messageList) {
                dernier = Math.max(dernier, m.getTimestamp());
            }

            UnreadBadgeHelper.markGlobalSeen(this, dernier);
        }

        if (!messageList.isEmpty()) {
            rvChatMessages.scrollToPosition(messageList.size() - 1);
        }
    }

    private void sendMessage(String text) {

        if (currentUserId == null || selectedReceiverId == null) {
            return;
        }

        Message message = new Message(
                currentUserId,
                selectedReceiverId,
                currentUserName,
                text,
                System.currentTimeMillis(),
                false
        );

        btnSendMessage.setEnabled(false);

        db.collection("messages")
                .add(message)
                .addOnSuccessListener(documentReference -> {

                    etMessageInput.setText("");
                    btnSendMessage.setEnabled(true);

                })
                .addOnFailureListener(e -> {

                    btnSendMessage.setEnabled(true);

                    Toast.makeText(this,
                            "Erreur d'envoi : " + e.getMessage(),
                            Toast.LENGTH_LONG).show();
                });
    }

    private void showConversationError(String error) {

        Toast.makeText(this,
                "Erreur de chargement des messages : " + error,
                Toast.LENGTH_LONG).show();
    }

    private void stopConversationListeners() {

        if (sentMessagesListener != null) {
            sentMessagesListener.remove();
            sentMessagesListener = null;
        }

        if (receivedMessagesListener != null) {
            receivedMessagesListener.remove();
            receivedMessagesListener = null;
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();

        stopConversationListeners();

        if (recipientsListener != null) {
            recipientsListener.remove();
            recipientsListener = null;
        }

        if (unreadListener != null) {
            unreadListener.remove();
            unreadListener = null;
        }

        if (globalUnreadListener != null) {
            globalUnreadListener.remove();
            globalUnreadListener = null;
        }
    }

    private static class UserProfile {

        String uid;
        String name;
        String role;

        UserProfile(String uid, String name, String role) {
            this.uid = uid;
            this.name = name;
            this.role = role;
        }
    }
}