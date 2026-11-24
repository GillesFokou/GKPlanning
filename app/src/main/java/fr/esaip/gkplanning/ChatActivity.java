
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
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.Query;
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

    private final Map<String, Message> conversationMessages = new HashMap<>();

    private ListenerRegistration sentMessagesListener;
    private ListenerRegistration receivedMessagesListener;
    private ListenerRegistration recipientsListener;

    private String currentUserId;
    private String currentUserName;
    private String selectedReceiverId;
    private String selectedReceiverName;

    private boolean spinnerInitialized = false;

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

        messageList = new ArrayList<>();

        LinearLayoutManager layoutManager =
                new LinearLayoutManager(this);

        layoutManager.setStackFromEnd(true);

        rvChatMessages.setLayoutManager(layoutManager);

        chatAdapter = new ChatAdapter(messageList);
        rvChatMessages.setAdapter(chatAdapter);

        loadRecipients();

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

                        recipientNames.add(
                                fullName + " (" + roleLabel + ")"
                        );
                    }

                    ArrayAdapter<String> adapter =
                            new ArrayAdapter<>(
                                    this,
                                    android.R.layout.simple_spinner_item,
                                    recipientNames
                            );

                    adapter.setDropDownViewResource(
                            android.R.layout.simple_spinner_dropdown_item
                    );

                    spRecipients.setAdapter(adapter);

                    if (recipients.isEmpty()) {
                        selectedReceiverId = null;
                        selectedReceiverName = null;
                        stopConversationListeners();

                        messageList.clear();
                        chatAdapter.notifyDataSetChanged();

                        Toast.makeText(this,
                                "Aucun destinataire disponible.",
                                Toast.LENGTH_SHORT).show();
                        return;
                    }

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

                    spRecipients.setSelection(selectedPosition);

                    if (!spinnerInitialized) {
                        spinnerInitialized = true;

                        spRecipients.setOnItemSelectedListener(
                                new AdapterView.OnItemSelectedListener() {

                                    @Override
                                    public void onItemSelected(
                                            AdapterView<?> parent,
                                            View view,
                                            int position,
                                            long id) {

                                        if (position < recipients.size()) {
                                            UserProfile selected =
                                                    recipients.get(position);

                                            openConversation(selected);
                                        }
                                    }

                                    @Override
                                    public void onNothingSelected(
                                            AdapterView<?> parent) {
                                    }
                                });

                    } else if (selectedPosition < recipients.size()) {

                        openConversation(recipients.get(selectedPosition));
                    }
                });
    }

    private void openConversation(UserProfile recipient) {

        if (recipient.uid.equals(selectedReceiverId)) {
            return;
        }

        selectedReceiverId = recipient.uid;
        selectedReceiverName = recipient.name;

        stopConversationListeners();

        conversationMessages.clear();
        messageList.clear();
        chatAdapter.notifyDataSetChanged();

        listenToConversation();
    }

    private void listenToConversation() {

        if (selectedReceiverId == null) return;

        // Messages envoyés par l'utilisateur connecté
        sentMessagesListener = db.collection("messages")
                .whereEqualTo("senderId", currentUserId)
                .whereEqualTo("receiverId", selectedReceiverId)
                .orderBy("timestamp", Query.Direction.ASCENDING)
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
                .orderBy("timestamp", Query.Direction.ASCENDING)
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