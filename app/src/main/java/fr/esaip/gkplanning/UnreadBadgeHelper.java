package fr.esaip.gkplanning;

import android.view.View;
import android.widget.TextView;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;

// Affiche sur une pastille le nombre de messages privés non lus
public class UnreadBadgeHelper {

    // Retourne l'écouteur : appeler remove() dessus dans onDestroy()
    public static ListenerRegistration listen(TextView badge) {

        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();

        if (user == null || badge == null) {
            return null;
        }

        return FirebaseFirestore.getInstance()
                .collection("messages")
                .whereEqualTo("receiverId", user.getUid())
                .whereEqualTo("read", false)
                .addSnapshotListener((value, error) -> {

                    if (error != null || value == null) {
                        return;
                    }

                    int count = value.size();

                    if (count <= 0) {
                        badge.setVisibility(View.GONE);
                    } else {
                        badge.setText(count > 99 ? "99+" : String.valueOf(count));
                        badge.setVisibility(View.VISIBLE);
                    }
                });
    }
}