package fr.esaip.gkplanning;

import android.content.Context;
import android.content.SharedPreferences;
import android.view.View;
import android.widget.TextView;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;

import java.util.ArrayList;
import java.util.List;

// Pastille de messages non lus : messages privés + messages du salon général
public class UnreadBadgeHelper {

    public static final String GLOBAL_ID = "ALL";

    private static final String PREFS = "ChatSeen";

    private static SharedPreferences prefs(Context context) {
        return context.getApplicationContext()
                .getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    private static String seenKey() {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        return "global_seen_" + (user != null ? user.getUid() : "anonyme");
    }

    // Date de la dernière ouverture du salon général
    public static long lastGlobalSeen(Context context) {
        return prefs(context).getLong(seenKey(), 0L);
    }

    // À appeler quand le salon général est affiché
    public static void markGlobalSeen(Context context, long time) {

        SharedPreferences p = prefs(context);
        String key = seenKey();

        if (time > p.getLong(key, 0L)) {
            p.edit().putLong(key, time).apply();
        }
    }

    // Retourne l'écouteur : appeler remove() dessus dans onDestroy()
    public static ListenerRegistration listen(TextView badge) {

        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();

        if (user == null || badge == null) {
            return null;
        }

        final Context context = badge.getContext().getApplicationContext();
        final String uid = user.getUid();
        final FirebaseFirestore db = FirebaseFirestore.getInstance();
        final SharedPreferences seenPrefs = prefs(context);
        final String key = seenKey();

        // Première utilisation : seuls les messages à venir comptent
        if (!seenPrefs.contains(key)) {
            seenPrefs.edit().putLong(key, System.currentTimeMillis()).apply();
        }

        final int[] priveNonLus = {0};
        final List<Long> globauxRecus = new ArrayList<>();

        final Runnable refresh = () -> {

            long vu = seenPrefs.getLong(key, 0L);
            int globaux = 0;

            for (Long t : globauxRecus) {
                if (t > vu) {
                    globaux++;
                }
            }

            int total = priveNonLus[0] + globaux;

            if (total <= 0) {
                badge.setVisibility(View.GONE);
            } else {
                badge.setText(total > 99 ? "99+" : String.valueOf(total));
                badge.setVisibility(View.VISIBLE);
            }
        };

        // Messages privés non lus
        final ListenerRegistration prive = db.collection("messages")
                .whereEqualTo("receiverId", uid)
                .whereEqualTo("read", false)
                .addSnapshotListener((value, error) -> {

                    if (error != null || value == null) {
                        return;
                    }

                    priveNonLus[0] = value.size();
                    refresh.run();
                });

        // Messages du salon général envoyés par les autres
        final ListenerRegistration global = db.collection("messages")
                .whereEqualTo("receiverId", GLOBAL_ID)
                .addSnapshotListener((value, error) -> {

                    if (error != null || value == null) {
                        return;
                    }

                    globauxRecus.clear();

                    for (DocumentSnapshot doc : value.getDocuments()) {

                        String sender = doc.getString("senderId");
                        Long t = doc.getLong("timestamp");

                        if (t == null || uid.equals(sender)) {
                            continue;
                        }

                        globauxRecus.add(t);
                    }

                    refresh.run();
                });

        // Recalculer quand le salon général est ouvert (la date "vu" change)
        final SharedPreferences.OnSharedPreferenceChangeListener seenListener =
                (p, changedKey) -> refresh.run();

        seenPrefs.registerOnSharedPreferenceChangeListener(seenListener);

        return new ListenerRegistration() {
            @Override
            public void remove() {
                prive.remove();
                global.remove();
                seenPrefs.unregisterOnSharedPreferenceChangeListener(seenListener);
            }
        };
    }
}