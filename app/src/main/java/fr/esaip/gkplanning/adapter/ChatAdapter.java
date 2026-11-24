
package fr.esaip.gkplanning.adapter;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.google.firebase.auth.FirebaseAuth;

import java.util.List;

import fr.esaip.gkplanning.R;
import fr.esaip.gkplanning.model.Message;

public class ChatAdapter extends RecyclerView.Adapter<ChatAdapter.ChatViewHolder> {

    private final List<Message> messageList;
    private final String currentUserId;

    public ChatAdapter(List<Message> messageList) {
        this.messageList = messageList;

        if (FirebaseAuth.getInstance().getCurrentUser() != null) {
            currentUserId = FirebaseAuth.getInstance()
                    .getCurrentUser().getUid();
        } else {
            currentUserId = "";
        }
    }

    @NonNull
    @Override
    public ChatViewHolder onCreateViewHolder(
            @NonNull ViewGroup parent,
            int viewType) {

        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_message, parent, false);

        return new ChatViewHolder(view);
    }

    @Override
    public void onBindViewHolder(
            @NonNull ChatViewHolder holder,
            int position) {

        Message message = messageList.get(position);

        boolean isMine = currentUserId.equals(message.getSenderId());

        holder.tvSenderName.setText(
                isMine ? "Moi" :
                        (message.getSenderName() != null
                         ? message.getSenderName()
                         : "Utilisateur")
        );

        holder.tvMessageText.setText(
                message.getMessageText() != null
                        ? message.getMessageText()
                        : ""
        );

        // Alignement des bulles
        androidx.constraintlayout.widget.ConstraintLayout.LayoutParams params =
                (androidx.constraintlayout.widget.ConstraintLayout.LayoutParams)
                        holder.messageContainer.getLayoutParams();

        if (isMine) {
            params.horizontalBias = 1.0f;
        } else {
            params.horizontalBias = 0.0f;
        }

        holder.messageContainer.setLayoutParams(params);
    }

    @Override
    public int getItemCount() {
        return messageList.size();
    }

    public static class ChatViewHolder extends RecyclerView.ViewHolder {

        TextView tvSenderName;
        TextView tvMessageText;
        View messageContainer;

        public ChatViewHolder(@NonNull View itemView) {
            super(itemView);

            tvSenderName = itemView.findViewById(R.id.tvSenderName);
            tvMessageText = itemView.findViewById(R.id.tvMessageText);
            messageContainer = itemView.findViewById(R.id.messageContainer);
        }
    }
}