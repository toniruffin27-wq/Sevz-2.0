package com.example.jarvis;

import android.app.Activity;
import android.os.Bundle;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.net.URLEncoder;

/** Model list, selection, pull, delete, and cloud reload. */
public class ModelsActivity extends Activity {

    private TextView current;
    private LinearLayout list;
    private EditText pullField;
    private TextView out;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        LinearLayout content = Ui.screen(this, "Models", true);

        LinearLayout top = Ui.card(this);
        top.addView(Ui.heading(this, "Active model"));
        current = Ui.text(this, "Loading\u2026", 14f, Ui.TEXT, false);
        current.setPadding(0, 0, 0, Ui.dp(this, 10));
        top.addView(current);
        LinearLayout row = Ui.horizontal(this);
        row.addView(Ui.button(this, "Server default", false, v -> {
            Prefs.setModel(this, "");
            refresh();
        }));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p.setMargins(Ui.dp(this, 10), 0, 0, 0);
        row.addView(Ui.button(this, "Refresh", true, v -> refresh()), p);
        top.addView(row);
        content.addView(top);

        LinearLayout listCard = Ui.card(this);
        listCard.addView(Ui.heading(this, "Models on the server"));
        list = Ui.vertical(this);
        listCard.addView(list);
        out = Ui.output(this);
        LinearLayout.LayoutParams op = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        op.setMargins(0, Ui.dp(this, 10), 0, 0);
        listCard.addView(out, op);
        content.addView(listCard);

        LinearLayout pullCard = Ui.card(this);
        pullCard.addView(Ui.heading(this, "Pull a model (Ollama)"));
        pullField = Ui.input(this, "Model name, for example qwen2.5:1.5b", false);
        pullCard.addView(pullField);
        LinearLayout prow = Ui.horizontal(this);
        LinearLayout.LayoutParams pp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        pp.setMargins(0, Ui.dp(this, 10), 0, 0);
        prow.addView(Ui.button(this, "Pull model", false, v -> pull()), pp);
        LinearLayout.LayoutParams pp2 = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        pp2.setMargins(Ui.dp(this, 10), Ui.dp(this, 10), 0, 0);
        prow.addView(Ui.button(this, "Reload cloud keys", false, v -> cloudReload()), pp2);
        pullCard.addView(prow);
        TextView note = Ui.text(this, "A pull can take a long time on the tablet. Keep the app open.", 12.5f, Ui.MUTED, false);
        note.setPadding(0, Ui.dp(this, 8), 0, 0);
        pullCard.addView(note);
        content.addView(pullCard);

        refresh();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (current != null) updateCurrentLabel();
    }

    private String enc(String s) {
        try {
            return URLEncoder.encode(s, "UTF-8").replace("+", "%20");
        } catch (Exception e) {
            return s;
        }
    }

    private void updateCurrentLabel() {
        String sel = Prefs.getModel(this);
        current.setText(sel.isEmpty() ? "Model: server default" : "Model: " + sel);
    }

    private void refresh() {
        updateCurrentLabel();
        list.removeAllViews();
        list.addView(Ui.text(this, "Loading\u2026", 13f, Ui.MUTED, false));
        out.setText("");
        Ui.async(this, () -> {
            StringBuilder sb = new StringBuilder();
            String info = null;
            try {
                info = Api.call(this, "GET", "/v1/info", null, 15000);
            } catch (Exception e) {
                sb.append("Info: ").append(e.getMessage()).append("\n");
            }
            String models = Api.call(this, "GET", "/v1/models", null, 30000);
            String rec = null;
            try {
                rec = Api.call(this, "GET", "/v1/recommended-model", null, 15000);
            } catch (Exception ignored) {
            }
            sb.append(models);
            return new JSONObject().put("info", info == null ? "" : info)
                    .put("models", models)
                    .put("rec", rec == null ? "" : rec)
                    .put("note", sb.toString()).toString();
        }, (res2, err) -> {
            list.removeAllViews();
            if (err != null) {
                list.addView(Ui.text(this, "Could not load models.\n" + err.getMessage(), 13.5f, Ui.MUTED, false));
                out.setText(String.valueOf(err.getMessage()));
                return;
            }
            try {
                JSONObject bundle = new JSONObject(res2);
                String infoRaw = bundle.optString("info", "");
                String serverModel = "";
                String serverAgent = "";
                String engine = "";
                if (!infoRaw.isEmpty()) {
                    JSONObject info = new JSONObject(infoRaw);
                    serverModel = info.optString("model", "");
                    serverAgent = info.optString("agent", "");
                    engine = info.optString("engine", "");
                }
                StringBuilder sb = new StringBuilder();
                if (!engine.isEmpty() || !serverAgent.isEmpty()) {
                    sb.append("Server model: ").append(serverModel.isEmpty() ? "?" : serverModel).append("\n");
                    sb.append("Server agent: ").append(serverAgent.isEmpty() ? "?" : serverAgent).append("\n");
                    sb.append("Engine: ").append(engine.isEmpty() ? "?" : engine).append("\n");
                }
                String recRaw = bundle.optString("rec", "");
                if (!recRaw.isEmpty()) {
                    JSONObject rec = new JSONObject(recRaw);
                    if (!rec.optString("model", "").isEmpty()) {
                        sb.append("Recommended: ").append(rec.optString("model")).append("\n");
                        if (!rec.optString("reason", "").isEmpty()) sb.append("  ").append(rec.optString("reason")).append("\n");
                    }
                }
                out.setText(sb.toString().trim());

                JSONArray data = new JSONObject(bundle.optString("models", "{}")).optJSONArray("data");
                if (data == null || data.length() == 0) {
                    list.addView(Ui.text(this, "The server returned no models. Is Ollama running?", 13.5f, Ui.MUTED, false));
                    return;
                }
                String selected = Prefs.getModel(this);
                for (int i = 0; i < data.length(); i++) {
                    final String id = data.optJSONObject(i).optString("id", "");
                    String owner = data.optJSONObject(i).optString("owned_by", "openjarvis");
                    if (id.isEmpty()) continue;
                    LinearLayout row = Ui.vertical(this);
                    row.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 8));
                    String label = id + (id.equals(selected) ? "  \u00b7 SELECTED" : (selected.isEmpty() && id.equals(serverModel) ? "  \u00b7 SERVER DEFAULT" : ""));
                    row.addView(Ui.text(this, label, 14.5f, Ui.TEXT, true));
                    row.addView(Ui.text(this, owner, 12f, Ui.MUTED, false));
                    LinearLayout actions = Ui.horizontal(this);
                    actions.setPadding(0, Ui.dp(this, 6), 0, 0);
                    actions.addView(Ui.smallButton(this, "Select", v -> {
                        Prefs.setModel(this, id);
                        updateCurrentLabel();
                        refresh();
                    }));
                    LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                    p.setMargins(Ui.dp(this, 8), 0, 0, 0);
                    actions.addView(Ui.smallButton(this, "Delete", v -> Ui.confirm(this, "Delete model",
                            "Delete " + id + " from the server?", () -> deleteModel(id))), p);
                    row.addView(actions);
                    list.addView(row);
                    if (i < data.length() - 1) list.addView(Ui.divider(this));
                }
            } catch (Exception e) {
                list.addView(Ui.text(this, "Bad model list: " + e.getMessage(), 13.5f, Ui.MUTED, false));
            }
        });
    }

    private void deleteModel(final String id) {
        out.setText("Deleting " + id + "\u2026");
        Ui.async(this, () -> Api.call(this, "DELETE", "/v1/models/" + enc(id), null), (res, err) -> {
            if (err != null) {
                out.setText("Delete failed.\n" + err.getMessage());
            } else {
                out.setText("Deleted " + id + ".\n" + res);
                if (id.equals(Prefs.getModel(this))) Prefs.setModel(this, "");
                refresh();
            }
        });
    }

    private void pull() {
        final String name = pullField.getText().toString().trim();
        if (name.isEmpty()) {
            Ui.toast(this, "Enter a model name.");
            return;
        }
        out.setText("Pulling " + name + ". This can take minutes\u2026");
        Ui.async(this, () -> Api.call(this, "POST", "/v1/models/pull",
                new JSONObject().put("model", name).toString(), Api.PULL_TIMEOUT), (res, err) -> {
            if (err != null) {
                out.setText("Pull failed.\n" + err.getMessage());
            } else {
                out.setText("Pull finished.\n" + res);
                refresh();
            }
        });
    }

    private void cloudReload() {
        out.setText("Reloading cloud keys\u2026");
        Ui.async(this, () -> Api.call(this, "POST", "/v1/cloud/reload", "{}"), (res, err) -> {
            out.setText(err != null ? "Reload failed.\n" + err.getMessage() : res);
        });
    }
}
