package com.example.jarvis;

import android.app.Activity;
import android.os.Bundle;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONObject;

/** Memory: stats, config, search, store, and index. */
public class MemoryActivity extends Activity {

    private TextView info;
    private EditText query;
    private EditText content;
    private EditText path;
    private TextView out;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        LinearLayout screen = Ui.screen(this, "Memory", true);

        LinearLayout infoCard = Ui.card(this);
        infoCard.addView(Ui.heading(this, "Memory status"));
        info = Ui.output(this);
        infoCard.addView(info);
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rp.setMargins(0, Ui.dp(this, 10), 0, 0);
        infoCard.addView(Ui.button(this, "Refresh", true, v -> loadInfo()), rp);
        screen.addView(infoCard);

        LinearLayout searchCard = Ui.card(this);
        searchCard.addView(Ui.heading(this, "Search memory"));
        query = Ui.input(this, "Search words", false);
        searchCard.addView(query);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p.setMargins(0, Ui.dp(this, 10), 0, 0);
        searchCard.addView(Ui.button(this, "Search", false, v -> search()), p);
        screen.addView(searchCard);

        LinearLayout storeCard = Ui.card(this);
        storeCard.addView(Ui.heading(this, "Add to memory"));
        content = Ui.input(this, "Text to remember", true);
        storeCard.addView(content);
        LinearLayout.LayoutParams p2 = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p2.setMargins(0, Ui.dp(this, 10), 0, 0);
        storeCard.addView(Ui.button(this, "Store", false, v -> store()), p2);
        screen.addView(storeCard);

        LinearLayout indexCard = Ui.card(this);
        indexCard.addView(Ui.heading(this, "Index files on the server"));
        path = Ui.input(this, "/path/on/the/tablet/notes", false);
        indexCard.addView(path);
        TextView note = Ui.text(this, "Path is on the server device. The server may limit allowed folders.", 12.5f, Ui.MUTED, false);
        note.setPadding(0, Ui.dp(this, 8), 0, 0);
        indexCard.addView(note);
        LinearLayout.LayoutParams p3 = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p3.setMargins(0, Ui.dp(this, 10), 0, 0);
        indexCard.addView(Ui.button(this, "Index path", false, v -> index()), p3);
        screen.addView(indexCard);

        LinearLayout outCard = Ui.card(this);
        outCard.addView(Ui.heading(this, "Result"));
        out = Ui.output(this);
        outCard.addView(out);
        screen.addView(outCard);

        loadInfo();
    }

    private void loadInfo() {
        info.setText("Loading\u2026");
        Ui.async(this, () -> {
            String stats;
            try {
                stats = Api.call(this, "GET", "/v1/memory/stats", null, 20000);
            } catch (Exception e) {
                stats = "Stats error: " + e.getMessage();
            }
            String config;
            try {
                config = Api.call(this, "GET", "/v1/memory/config", null, 20000);
            } catch (Exception e) {
                config = "Config error: " + e.getMessage();
            }
            StringBuilder sb = new StringBuilder();
            sb.append("Stats:\n").append(pretty(stats)).append("\n\nConfig:\n").append(pretty(config));
            return sb.toString();
        }, (res, err) -> {
            if (err != null) info.setText("Could not load memory.\n" + err.getMessage());
            else info.setText(res);
        });
    }

    private void search() {
        final String q = query.getText().toString().trim();
        if (q.isEmpty()) {
            Ui.toast(this, "Enter search words.");
            return;
        }
        out.setText("Searching\u2026");
        Ui.async(this, () -> {
            String body = new JSONObject().put("query", q).put("top_k", 8).toString();
            return Api.call(this, "POST", "/v1/memory/search", body, 60000);
        }, (res, err) -> {
            if (err != null) {
                out.setText("Search failed.\n" + err.getMessage());
                return;
            }
            try {
                org.json.JSONArray arr = new JSONObject(res).optJSONArray("results");
                if (arr == null || arr.length() == 0) {
                    out.setText("No results.");
                    return;
                }
                StringBuilder sb = new StringBuilder();
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject r = arr.optJSONObject(i);
                    if (r == null) continue;
                    sb.append(i + 1).append(". ").append(r.optString("content", "")).append("\n");
                    sb.append("   score: ").append(r.optDouble("score", 0)).append("\n\n");
                }
                out.setText(sb.toString().trim());
            } catch (Exception e) {
                out.setText(pretty(res));
            }
        });
    }

    private void store() {
        final String c = content.getText().toString().trim();
        if (c.isEmpty()) {
            Ui.toast(this, "Enter text to store.");
            return;
        }
        out.setText("Storing\u2026");
        Ui.async(this, () -> {
            String body = new JSONObject().put("content", c).toString();
            return Api.call(this, "POST", "/v1/memory/store", body, 60000);
        }, (res, err) -> {
            if (err != null) out.setText("Store failed.\n" + err.getMessage());
            else {
                out.setText("Stored.\n" + pretty(res));
                content.setText("");
                loadInfo();
            }
        });
    }

    private void index() {
        final String p = path.getText().toString().trim();
        if (p.isEmpty()) {
            Ui.toast(this, "Enter a path.");
            return;
        }
        out.setText("Indexing. This can take a while\u2026");
        Ui.async(this, () -> {
            String body = new JSONObject().put("path", p).toString();
            return Api.call(this, "POST", "/v1/memory/index", body, 300000);
        }, (res, err) -> {
            if (err != null) out.setText("Index failed.\n" + err.getMessage());
            else {
                out.setText("Index finished.\n" + pretty(res));
                loadInfo();
            }
        });
    }

    private String pretty(String res) {
        try {
            String p = new JSONObject(res).toString(2);
            return p.length() > 6000 ? p.substring(0, 6000) + "\n\u2026" : p;
        } catch (Exception e) {
            return res;
        }
    }
}
