package com.example.jarvis;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

/** Connection settings: server URL, API key, model, and connection test. */
public class SettingsActivity extends Activity {

    private EditText urlField;
    private EditText keyField;
    private TextView modelValue;
    private TextView out;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        LinearLayout content = Ui.screen(this, "Settings", true);

        LinearLayout conn = Ui.card(this);
        conn.addView(Ui.heading(this, "Connection"));
        conn.addView(Ui.label(this, "Server URL"));
        urlField = Ui.input(this, "http://127.0.0.1:8000", false);
        urlField.setText(Prefs.getUrl(this).isEmpty() ? "http://127.0.0.1:8000" : Prefs.getUrl(this));
        conn.addView(urlField);
        conn.addView(Ui.label(this, "API key"));
        keyField = Ui.input(this, "API key", false);
        keyField.setInputType(android.text.InputType.TYPE_CLASS_TEXT
                | android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);
        keyField.setText(Prefs.getKey(this));
        conn.addView(keyField);
        TextView note = Ui.text(this, "The key stays on this tablet. Cleartext HTTP is allowed so the app can reach 127.0.0.1.", 12.5f, Ui.MUTED, false);
        note.setPadding(0, Ui.dp(this, 8), 0, 0);
        conn.addView(note);

        LinearLayout modelCard = Ui.card(this);
        modelCard.addView(Ui.heading(this, "Model"));
        modelValue = Ui.text(this, modelLabel(), 14f, Ui.TEXT, false);
        modelValue.setPadding(0, 0, 0, Ui.dp(this, 10));
        modelCard.addView(modelValue);
        LinearLayout row = Ui.horizontal(this);
        row.addView(Ui.button(this, "Choose model", false, v -> startActivity(new Intent(this, ModelsActivity.class))));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p.setMargins(Ui.dp(this, 10), 0, 0, 0);
        row.addView(Ui.button(this, "Use server default", false, v -> {
            Prefs.setModel(this, "");
            modelValue.setText(modelLabel());
        }), p);
        modelCard.addView(row);
        TextView mnote = Ui.text(this, "Empty means the server picks the model. The model you pick here is sent with each chat message.", 12.5f, Ui.MUTED, false);
        mnote.setPadding(0, Ui.dp(this, 10), 0, 0);
        modelCard.addView(mnote);

        LinearLayout actions = Ui.card(this);
        LinearLayout row2 = Ui.horizontal(this);
        row2.addView(Ui.button(this, "Save", true, v -> save()));
        LinearLayout.LayoutParams p2 = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p2.setMargins(Ui.dp(this, 10), 0, 0, 0);
        row2.addView(Ui.button(this, "Test connection", false, v -> test()), p2);
        actions.addView(row2);
        out = Ui.output(this);
        out.setPadding(Ui.dp(this, 12), Ui.dp(this, 10), Ui.dp(this, 12), Ui.dp(this, 10));
        LinearLayout.LayoutParams op = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        op.setMargins(0, Ui.dp(this, 12), 0, 0);
        actions.addView(out, op);

        content.addView(conn);
        content.addView(modelCard);
        content.addView(actions);
    }

    private String modelLabel() {
        String m = Prefs.getModel(this);
        return m.isEmpty() ? "Model: server default" : "Model: " + m;
    }

    private void save() {
        Prefs.setUrl(this, urlField.getText().toString());
        Prefs.setKey(this, keyField.getText().toString());
        modelValue.setText(modelLabel());
        Ui.toast(this, "Saved");
    }

    private void test() {
        Prefs.setUrl(this, urlField.getText().toString());
        Prefs.setKey(this, keyField.getText().toString());
        out.setText("Testing\u2026");
        Ui.async(this, () -> {
            StringBuilder sb = new StringBuilder();
            String health = Api.call(SettingsActivity.this, "GET", "/health", null, 15000);
            sb.append("Health: ").append(health.trim()).append("\n");
            try {
                JSONObject info = new JSONObject(Api.call(SettingsActivity.this, "GET", "/v1/info", null, 15000));
                sb.append("Model: ").append(info.optString("model", "?")).append("\n");
                sb.append("Agent: ").append(info.optString("agent", "?")).append("\n");
                sb.append("Engine: ").append(info.optString("engine", "?")).append("\n");
            } catch (Exception e) {
                sb.append("Info: ").append(e.getMessage()).append("\n");
            }
            try {
                JSONArray data = new JSONObject(Api.call(SettingsActivity.this, "GET", "/v1/models", null, 30000))
                        .optJSONArray("data");
                int n = data == null ? 0 : data.length();
                sb.append("Models: ").append(n);
                if (n > 0) {
                    sb.append("\n");
                    for (int i = 0; i < Math.min(n, 8); i++) {
                        sb.append("  - ").append(data.optJSONObject(i).optString("id", "?")).append("\n");
                    }
                }
            } catch (Exception e) {
                sb.append("Models: ").append(e.getMessage());
            }
            return sb.toString().trim();
        }, (res, err) -> {
            if (err != null) {
                out.setText("Connection failed.\n" + err.getMessage());
            } else {
                out.setText("Connection OK.\n\n" + res);
            }
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (modelValue != null) modelValue.setText(modelLabel());
    }
}
