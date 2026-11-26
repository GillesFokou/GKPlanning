package fr.esaip.gkplanning.adapter;

import android.content.Context;
import android.content.SharedPreferences;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;

// Tâches effectuées du bénévole, stockées en local sur le téléphone.
// 10 au maximum : quand une nouvelle arrive, la plus ancienne est supprimée.
public class LocalCompletedStore {

    public static final int MAX = 10;

    public static class Item {
        public final String id;
        public final String title;
        public final long completedAt;

        public Item(String id, String title, long completedAt) {
            this.id = id;
            this.title = title;
            this.completedAt = completedAt;
        }
    }

    private static SharedPreferences prefs(Context context) {
        return context.getApplicationContext()
                .getSharedPreferences("CompletedMissions", Context.MODE_PRIVATE);
    }

    // Une liste par compte, au cas où plusieurs personnes utilisent le téléphone
    private static String key() {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        return "list_" + (user != null ? user.getUid() : "anonyme");
    }

    // Liste des missions effectuées, la plus récente en premier
    public static List<Item> load(Context context) {

        List<Item> items = new ArrayList<>();

        try {
            JSONArray array = new JSONArray(prefs(context).getString(key(), "[]"));

            for (int i = 0; i < array.length(); i++) {
                JSONObject o = array.getJSONObject(i);
                items.add(new Item(
                        o.optString("id"),
                        o.optString("title"),
                        o.optLong("at")
                ));
            }
        } catch (JSONException e) {
            // liste illisible : on repart d'une liste vide
        }

        Collections.sort(items, (a, b) -> Long.compare(b.completedAt, a.completedAt));

        return items;
    }

    public static Set<String> ids(Context context) {

        Set<String> ids = new HashSet<>();

        for (Item item : load(context)) {
            ids.add(item.id);
        }

        return ids;
    }

    public static void add(Context context, String id, String title) {

        if (id == null || id.isEmpty()) {
            return;
        }

        List<Item> items = load(context);

        // Éviter les doublons
        for (Iterator<Item> it = items.iterator(); it.hasNext(); ) {
            if (it.next().id.equals(id)) {
                it.remove();
            }
        }

        items.add(0, new Item(id, title != null ? title : "", System.currentTimeMillis()));

        // 10 maximum : la plus ancienne est supprimée automatiquement
        while (items.size() > MAX) {
            items.remove(items.size() - 1);
        }

        save(context, items);
    }

    private static void save(Context context, List<Item> items) {

        JSONArray array = new JSONArray();

        try {
            for (Item item : items) {
                JSONObject o = new JSONObject();
                o.put("id", item.id);
                o.put("title", item.title);
                o.put("at", item.completedAt);
                array.put(o);
            }
        } catch (JSONException e) {
            return;
        }

        prefs(context).edit().putString(key(), array.toString()).apply();
    }
}