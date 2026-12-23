package com.example.jarvis;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.io.RandomAccessFile;
import java.nio.charset.StandardCharsets;
import java.util.UUID;

/** Settings and local conversation storage. Keys stay compatible with the old app. */
public final class Prefs {

    private static final String PREFS = "jarvis";
    private static final String CONVERSATIONS = "conversations.json";

    private Prefs() {}

    public static SharedPreferences sp(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public static String getUrl(Context c) {
        String v = sp(c).getString("url", "");
        return v == null ? "" : v.trim();
    }

    public static void setUrl(Context c, String v) {
        sp(c).edit().putString("url", v == null ? "" : v.trim()).apply();
    }

    public static String getKey(Context c) {
        String v = sp(c).getString("key", "");
        return v == null ? "" : v.trim();
    }

    public static void setKey(Context c, String v) {
        sp(c).edit().putString("key", v == null ? "" : v.trim()).apply();
    }

    /** Empty string means "use the server default model". */
    public static String getModel(Context c) {
        String v = sp(c).getString("model", "");
        return v == null ? "" : v.trim();
    }

    public static void setModel(Context c, String v) {
        sp(c).edit().putString("model", v == null ? "" : v.trim()).apply();
    }

    // ---- Local conversations ----

    private static File file(Context c) {
        return new File(c.getFilesDir(), CONVERSATIONS);
    }

    private static String read(File f) {
        try (RandomAccessFile raf = new RandomAccessFile(f, "r")) {
            byte[] b = new byte[(int) raf.length()];
            raf.readFully(b);
            return new String(b, StandardCharsets.UTF_8);
        } catch (Exception e) {
            return "";
        }
    }

    private static void write(File f, String s) {
        try (FileOutputStream out = new FileOutputStream(f)) {
            out.write(s.getBytes(StandardCharsets.UTF_8));
        } catch (Exception ignored) {
        }
    }

    public static synchronized JSONObject load(Context c) {
        String raw = read(file(c));
        if (raw.isEmpty()) {
            JSONObject root = new JSONObject();
            try {
                root.put("current", "");
                root.put("items", new JSONArray());
            } catch (Exception ignored) {
            }
            return root;
        }
        try {
            JSONObject root = new JSONObject(raw);
            if (!root.has("items")) root.put("items", new JSONArray());
            return root;
        } catch (Exception e) {
            JSONObject root = new JSONObject();
            try {
                root.put("current", "");
                root.put("items", new JSONArray());
            } catch (Exception ignored) {
            }
            return root;
        }
    }

    public static synchronized void save(Context c, JSONObject root) {
        write(file(c), root.toString());
    }

    public static synchronized JSONArray items(Context c) {
        return load(c).optJSONArray("items");
    }

    public static synchronized JSONObject get(Context c, String id) {
        JSONArray items = items(c);
        if (items == null || id == null) return null;
        for (int i = 0; i < items.length(); i++) {
            JSONObject o = items.optJSONObject(i);
            if (o != null && id.equals(o.optString("id"))) return o;
        }
        return null;
    }

    public static synchronized JSONObject newConversation(Context c) {
        JSONObject root = load(c);
        JSONArray items = root.optJSONArray("items");
        if (items == null) {
            items = new JSONArray();
            try {
                root.put("items", items);
            } catch (Exception ignored) {
            }
        }
        JSONObject conv = new JSONObject();
        String id = UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        try {
            conv.put("id", id);
            conv.put("title", "New chat");
            conv.put("updated", System.currentTimeMillis());
            conv.put("messages", new JSONArray());
            items.put(0, conv);
            root.put("current", id);
        } catch (Exception ignored) {
        }
        save(c, root);
        return conv;
    }

    public static synchronized void put(Context c, JSONObject conv) {
        if (conv == null) return;
        JSONObject root = load(c);
        JSONArray items = root.optJSONArray("items");
        if (items == null) {
            items = new JSONArray();
            try {
                root.put("items", items);
            } catch (Exception ignored) {
            }
        }
        String id = conv.optString("id");
        try {
            conv.put("updated", System.currentTimeMillis());
            boolean found = false;
            for (int i = 0; i < items.length(); i++) {
                JSONObject o = items.optJSONObject(i);
                if (o != null && id.equals(o.optString("id"))) {
                    items.put(i, conv);
                    found = true;
                    break;
                }
            }
            if (!found) items.put(0, conv);
            root.put("current", id);
        } catch (Exception ignored) {
        }
        save(c, root);
    }

    public static synchronized void deleteConversation(Context c, String id) {
        JSONObject root = load(c);
        JSONArray items = root.optJSONArray("items");
        if (items != null) {
            JSONArray next = new JSONArray();
            for (int i = 0; i < items.length(); i++) {
                JSONObject o = items.optJSONObject(i);
                if (o != null && !id.equals(o.optString("id"))) next.put(o);
            }
            try {
                root.put("items", next);
                if (id != null && id.equals(root.optString("current"))) root.put("current", "");
            } catch (Exception ignored) {
            }
            save(c, root);
        }
    }

    public static synchronized void renameConversation(Context c, String id, String title) {
        JSONObject conv = get(c, id);
        if (conv == null) return;
        try {
            conv.put("title", title.trim().isEmpty() ? "Untitled" : title.trim());
        } catch (Exception ignored) {
        }
        put(c, conv);
    }

    public static synchronized String currentConversationId(Context c) {
        return load(c).optString("current", "");
    }

    public static synchronized void setCurrentConversationId(Context c, String id) {
        JSONObject root = load(c);
        try {
            root.put("current", id == null ? "" : id);
        } catch (Exception ignored) {
        }
        save(c, root);
    }

    public static String titleFrom(String text) {
        if (text == null) return "New chat";
        String s = text.trim().replace('\n', ' ').replace('\r', ' ');
        while (s.contains("  ")) s = s.replace("  ", " ");
        if (s.isEmpty()) return "New chat";
        return s.length() > 42 ? s.substring(0, 42) + "\u2026" : s;
    }
}
