package fr.esaip.gkplanning;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentChange;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Query;

import java.util.ArrayList;
import java.util.List;

import fr.esaip.gkplanning.model.Message;

public class ChatActivity extends AppCompatActivity {

    private EditText etMessageInput;
    private Button btnSendMessage;
    private RecyclerView rvChatMessages;

    private FirebaseFirestore db;
    private FirebaseAuth mAuth;
    private List<Message> messageList;
    // Note: Vous créerez un ChatAdapter similaire à vos autres adaptateurs pour afficher les bulles de messages
    // private ChatAdapter chatAdapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_chat);

        mAuth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();

        etMessageInput = findViewById(R.id.etMessageInput);
        btnSendMessage = findViewById(R.id.btnSendMessage);
        rvChatMessages = findViewById(R.id.rvChatMessages);

        messageList = new ArrayList<>();
        LinearLayoutManager layoutManager = new LinearLayoutManager(this);
        layoutManager.setStackFromEnd(true); // Fait défiler automatiquement vers les derniers messages
        rvChatMessages.setLayoutManager(layoutManager);

        // Charger les messages depuis Firestore en temps réel
        loadMessages();

        btnSendMessage.setOnClickListener(v -> {
            String text = etMessageInput.getText().toString().trim();
            if (!text.isEmpty()) {
                sendMessage(text);
            }
        });
    }

    private void sendMessage(String text) {
        if (mAuth.getCurrentUser() == null) return;

        String senderId = mAuth.getCurrentUser().getUid();

        // Récupérer le nom de l'utilisateur depuis les SharedPreferences enregistrées à l'inscription
        SharedPreferences prefs = getSharedPreferences("UserPrefs", Context.MODE_PRIVATE);
        String firstName = prefs.getString("USER_FIRSTNAME", "Utilisateur");
        String lastName = prefs.getString("USER_LASTNAME", "");
        String senderName = firstName + " " + lastName;

        Message message = new Message(senderId, senderName, text, System.currentTimeMillis());

        // Envoi dans la collection Firestore "messages"
        db.collection("messages")
                .add(message)
                .addOnSuccessListener(documentReference -> {
                    etMessageInput.setText(""); // Vider le champ de saisie
                })
                .addOnFailureListener(e -> {
                    Toast.makeText(ChatActivity.this, "Erreur d'envoi : " + e.getMessage(), Toast.LENGTH_SHORT).show();
                });
    }

    private void loadMessages() {
        db.collection("messages")
                .orderBy("timestamp", Query.Direction.ASCENDING)
                .addSnapshotListener((value, error) -> {
                    if (error != null) {
                        return;
                    }

                    if (value != null) {
                        messageList.clear();
                        for (com.google.firebase.firestore.DocumentSnapshot doc : value.getDocuments()) {
                            Message msg = doc.toObject(Message.class);
                            if (msg != null) {
                                messageList.add(msg);
                            }
                        }
                        // Mettre à jour votre adaptateur de chat ici
                        // chatAdapter.notifyDataSetChanged();
                        if (!messageList.isEmpty()) {
                            rvChatMessages.scrollToPosition(messageList.size() - 1);
                        }
                    }
                });
    }
}