package com.example.jarvis;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.net.URLEncoder;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** Local saved conversations plus read-only server sessions. */
public class ConversationsActivity extends Activity {

    private LinearLayout localList;
    private LinearLayout sessionList;
    private TextView out;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        LinearLayout content = Ui.screen(this, "Chats", true);

        content.addView(Ui.button(this, "New chat", true, v -> {
            JSONObject c = Prefs.newConversation(this);
            openChat(c.optString("id"));
        }));

        LinearLayout localCard = Ui.card(this);
        localCard.addView(Ui.heading(this, "Saved chats on this device"));
        localList = Ui.vertical(this);
        localCard.addView(localList);
        content.addView(localCard);

        LinearLayout serverCard = Ui.card(this);
        serverCard.addView(Ui.heading(this, "Server sessions"));
        serverCard.addView(Ui.text(this, "Sessions from channels on the server. They are read only. You can import one as a local chat.", 12.5f, Ui.MUTED, false));
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        bp.setMargins(0, Ui.dp(this, 10), 0, Ui.dp(this, 8));
        serverCard.addView(Ui.button(this, "Load server sessions", false, v -> loadSessions()), bp);
        sessionList = Ui.vertical(this);
        serverCard.addView(sessionList);
        out = Ui.output(this);
        LinearLayout.LayoutParams op = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        op.setMargins(0, Ui.dp(this, 10), 0, 0);
        serverCard.addView(out, op);
        content.addView(serverCard);

        refreshLocal();
        loadSessions();
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshLocal();
    }

    private void refreshLocal() {
        localList.removeAllViews();
        JSONArray items = Prefs.items(this);
        if (items == null || items.length() == 0) {
            localList.addView(Ui.text(this, "No saved chats yet.", 13.5f, Ui.MUTED, false));
            return;
        }
        SimpleDateFormat fmt = new SimpleDateFormat("MMM d, HH:mm", Locale.getDefault());
        for (int i = 0; i < items.length(); i++) {
            final JSONObject c = items.optJSONObject(i);
            if (c == null) continue;
            LinearLayout row = Ui.vertical(this);
            row.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 8));
            String title = c.optString("title", "New chat");
            TextView t = Ui.text(this, title, 15f, Ui.TEXT, true);
            t.setOnClickListener(v -> openChat(c.optString("id")));
            row.addView(t);
            JSONArray msgs = c.optJSONArray("messages");
            int count = msgs == null ? 0 : msgs.length();
            String when = fmt.format(new Date(c.optLong("updated", System.currentTimeMillis())));
            row.addView(Ui.text(this, when + "  \u00b7  " + count + " messages", 12f, Ui.MUTED, false));

            LinearLayout actions = Ui.horizontal(this);
            actions.setPadding(0, Ui.dp(this, 6), 0, 0);
            final String id = c.optString("id");
            actions.addView(Ui.smallButton(this, "Open", v -> openChat(id)));
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            p.setMargins(Ui.dp(this, 8), 0, 0, 0);
            actions.addView(Ui.smallButton(this, "Rename", v -> Ui.prompt(
                    ConversationsActivity.this, "Rename chat", "Chat name", c.optString("title", ""), false, false,
                    value -> {
                        Prefs.renameConversation(ConversationsActivity.this, id, value);
                        refreshLocal();
                    })), p);
            LinearLayout.LayoutParams p2 = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            p2.setMargins(Ui.dp(this, 8), 0, 0, 0);
            actions.addView(Ui.smallButton(this, "Delete", v -> Ui.confirm(
                    ConversationsActivity.this, "Delete chat",
                    "Delete \"" + title + "\" from this device?",
                    () -> {
                        Prefs.deleteConversation(ConversationsActivity.this, id);
                        if (id.equals(Prefs.currentConversationId(ConversationsActivity.this))) {
                            Prefs.setCurrentConversationId(ConversationsActivity.this, "");
                        }
                        refreshLocal();
                    })), p2);
            row.addView(actions);
            localList.addView(row);
            if (i < items.length() - 1) localList.addView(Ui.divider(this));
        }
    }

    private void openChat(String id) {
        if (id == null || id.isEmpty()) return;
        Prefs.setCurrentConversationId(this, id);
        Intent i = new Intent(this, MainActivity.class);
        i.putExtra("conv_id", id);
        i.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        startActivity(i);
        finish();
    }

    private String enc(String s) {
        try {
            return URLEncoder.encode(s, "UTF-8").replace("+", "%20");
        } catch (Exception e) {
            return s;
        }
    }

    private void loadSessions() {
        sessionList.removeAllViews();
        sessionList.addView(Ui.text(this, "Loading\u2026", 13f, Ui.MUTED, false));
        out.setText("");
        Ui.async(this, () -> Api.call(this, "GET", "/v1/sessions?limit=30", null), (res, err) -> {
            sessionList.removeAllViews();
            if (err != null) {
                sessionList.addView(Ui.text(this, "Could not load sessions.\n" + err.getMessage(), 13f, Ui.MUTED, false));
                return;
            }
            try {
                JSONObject root = new JSONObject(res);
                if (root.has("error")) {
                    sessionList.addView(Ui.text(this, "Server error: " + root.optString("error"), 13f, Ui.MUTED, false));
                }
                JSONArray arr = root.optJSONArray("sessions");
                if (arr == null || arr.length() == 0) {
                    sessionList.addView(Ui.text(this, "No server sessions.", 13f, Ui.MUTED, false));
                    return;
                }
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject s = arr.optJSONObject(i);
                    if (s == null) {
                        String str = arr.optString(i, "");
                        if (!str.isEmpty()) sessionList.addView(Ui.text(this, str, 13f, Ui.TEXT, false));
                        continue;
                    }
                    final String sid = s.optString("session_id", s.optString("id", s.optString("sender_id", "")));
                    String label = s.optString("display_name", s.optString("sender_id", sid));
                    if (label.isEmpty()) label = sid.isEmpty() ? "Session " + (i + 1) : sid;
                    LinearLayout row = Ui.vertical(this);
                    row.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 8));
                    row.addView(Ui.text(this, label, 14.5f, Ui.TEXT, true));
                    row.addView(Ui.text(this, "id: " + sid + "  \u00b7  " + s.optString("channel_type", s.optString("channel", "")), 12f, Ui.MUTED, false));
                    if (!sid.isEmpty()) {
                        LinearLayout actions = Ui.horizontal(this);
                        actions.addView(Ui.smallButton(this, "Open", v -> openSession(sid)));
                        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                        p.setMargins(Ui.dp(this, 8), 0, 0, 0);
                        actions.addView(Ui.smallButton(this, "Import as chat", v -> importSession(sid)), p);
                        row.addView(actions);
                    }
                    sessionList.addView(row);
                    if (i < arr.length() - 1) sessionList.addView(Ui.divider(this));
                }
            } catch (Exception e) {
                sessionList.addView(Ui.text(this, "Bad session data: " + e.getMessage(), 13f, Ui.MUTED, false));
            }
        });
    }

    private void openSession(String sid) {
        out.setText("Loading session\u2026");
        Ui.async(this, () -> Api.call(this, "GET", "/v1/sessions/" + enc(sid), null), (res, err) -> {
            if (err != null) {
                out.setText("Could not open session.\n" + err.getMessage());
                return;
            }
            pretty(res);
        });
    }

    private void importSession(final String sid) {
        out.setText("Importing\u2026");
        Ui.async(this, () -> Api.call(this, "GET", "/v1/sessions/" + enc(sid), null), (res, err) -> {
            if (err != null) {
                out.setText("Import failed.\n" + err.getMessage());
                return;
            }
            try {
                JSONObject s = new JSONObject(res);
                JSONArray msgs = s.optJSONArray("messages");
                if (msgs == null) msgs = s.optJSONArray("conversation_history");
                JSONObject conv = Prefs.newConversation(ConversationsActivity.this);
                JSONArray outMsgs = new JSONArray();
                if (msgs != null) {
                    for (int i = 0; i < msgs.length(); i++) {
                        Object item = msgs.opt(i);
                        if (item instanceof JSONObject) {
                            JSONObject m = (JSONObject) item;
                            String role = m.optString("role", "user");
                            if ("system".equals(role)) continue;
                            outMsgs.put(new JSONObject().put("role", "user".equals(role) ? "user" : "assistant")
                                    .put("content", m.optString("content", "")));
                        } else if (item != null) {
                            outMsgs.put(new JSONObject().put("role", "user").put("content", String.valueOf(item)));
                        }
                    }
                }
                if (outMsgs.length() == 0) {
                    outMsgs.put(new JSONObject().put("role", "assistant")
                            .put("content", "Imported server session " + sid + "\n\n" + res));
                }
                conv.put("messages", outMsgs);
                conv.put("title", Prefs.titleFrom(s.optString("display_name", "Session " + sid)));
                Prefs.put(ConversationsActivity.this, conv);
                refreshLocal();
                out.setText("Imported " + outMsgs.length() + " messages into a local chat.");
            } catch (Exception e) {
                out.setText("Could not import: " + e.getMessage());
            }
        });
    }

    private void pretty(String res) {
        try {
            String p = new JSONObject(res).toString(2);
            out.setText(p.length() > 12000 ? p.substring(0, 12000) + "\n\u2026" : p);
        } catch (Exception e) {
            out.setText(res);
        }
    }
}
