package fr.esaip.gkplanning;

import android.content.Context;
import android.content.SharedPreferences;
import android.widget.Toast;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

public class PublicProfileHelper {

    public static void save(Context context) {

        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();

        if (user == null) {
            return;
        }

        SharedPreferences prefs = context.getSharedPreferences(
                "UserPrefs", Context.MODE_PRIVATE);

        Map<String, Object> profile = new HashMap<>();
        profile.put("firstName", prefs.getString("USER_FIRSTNAME", ""));
        profile.put("lastName", prefs.getString("USER_LASTNAME", ""));
        profile.put("role", prefs.getString("USER_ROLE", "benevole")
                .toLowerCase(Locale.ROOT));

        FirebaseFirestore.getInstance()
                .collection("publicProfiles")
                .document(user.getUid())
                .set(profile)
                .addOnFailureListener(e ->
                        Toast.makeText(context,
                                "Profil public non enregistré : " + e.getMessage(),
                                Toast.LENGTH_LONG).show());
    }
}