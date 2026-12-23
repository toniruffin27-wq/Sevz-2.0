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

/** Skills list and the server's install/remove actions. */
public class SkillsActivity extends Activity {

    private LinearLayout list;
    private EditText nameField;
    private TextView out;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        LinearLayout screen = Ui.screen(this, "Skills", true);

        LinearLayout listCard = Ui.card(this);
        listCard.addView(Ui.heading(this, "Installed skills"));
        list = Ui.vertical(this);
        listCard.addView(list);
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rp.setMargins(0, Ui.dp(this, 10), 0, 0);
        listCard.addView(Ui.button(this, "Refresh", true, v -> refresh()), rp);
        screen.addView(listCard);

        LinearLayout actionCard = Ui.card(this);
        actionCard.addView(Ui.heading(this, "Install or enable a skill"));
        actionCard.addView(Ui.text(this, "The OpenJarvis server API lists skills, but its install and remove endpoints are placeholders. This screen sends the request and shows the real server answer. To add a skill, put a TOML file in ~/.openjarvis/skills on the tablet and restart the server.", 12.5f, Ui.MUTED, false));
        nameField = Ui.input(this, "Skill name", false);
        LinearLayout.LayoutParams fp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        fp.setMargins(0, Ui.dp(this, 10), 0, 0);
        actionCard.addView(nameField, fp);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p.setMargins(0, Ui.dp(this, 10), 0, 0);
        actionCard.addView(Ui.button(this, "Install / enable", false, v -> install()), p);
        screen.addView(actionCard);

        LinearLayout outCard = Ui.card(this);
        outCard.addView(Ui.heading(this, "Result"));
        out = Ui.output(this);
        outCard.addView(out);
        screen.addView(outCard);

        refresh();
    }

    private String enc(String s) {
        try {
            return URLEncoder.encode(s, "UTF-8").replace("+", "%20");
        } catch (Exception e) {
            return s;
        }
    }

    private void refresh() {
        list.removeAllViews();
        list.addView(Ui.text(this, "Loading\u2026", 13f, Ui.MUTED, false));
        Ui.async(this, () -> Api.call(this, "GET", "/v1/skills", null), (res, err) -> {
            list.removeAllViews();
            if (err != null) {
                list.addView(Ui.text(this, "Could not load skills.\n" + err.getMessage(), 13.5f, Ui.MUTED, false));
                return;
            }
            try {
                JSONArray arr = new JSONObject(res).optJSONArray("skills");
                if (arr == null || arr.length() == 0) {
                    list.addView(Ui.text(this, "No skills installed.", 13.5f, Ui.MUTED, false));
                    return;
                }
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject s = arr.optJSONObject(i);
                    final String name = s == null ? arr.optString(i, "") : s.optString("name", s.optString("id", String.valueOf(s)));
                    if (name.isEmpty()) continue;
                    LinearLayout row = Ui.horizontal(this);
                    row.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 8));
                    TextView t = Ui.text(this, name, 14.5f, Ui.TEXT, true);
                    row.addView(t, Ui.lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                    row.addView(Ui.smallButton(this, "Remove", v -> remove(name)));
                    list.addView(row);
                    if (i < arr.length() - 1) list.addView(Ui.divider(this));
                }
            } catch (Exception e) {
                list.addView(Ui.text(this, "Bad skill data: " + e.getMessage(), 13.5f, Ui.MUTED, false));
            }
        });
    }

    private void install() {
        final String name = nameField.getText().toString().trim();
        if (name.isEmpty()) {
            Ui.toast(this, "Enter a skill name.");
            return;
        }
        out.setText("Sending install request\u2026");
        Ui.async(this, () -> Api.call(this, "POST", "/v1/skills",
                new JSONObject().put("name", name).toString()), (res, err) -> {
            if (err != null) out.setText("Install request failed.\n" + err.getMessage());
            else out.setText("Server answer:\n" + res);
        });
    }

    private void remove(final String name) {
        Ui.confirm(this, "Remove skill", "Ask the server to remove " + name + "?", () -> {
            out.setText("Sending remove request\u2026");
            Ui.async(this, () -> Api.call(this, "DELETE", "/v1/skills/" + enc(name), null), (res, err) -> {
                if (err != null) out.setText("Remove request failed.\n" + err.getMessage());
                else {
                    out.setText("Server answer:\n" + res);
                    refresh();
                }
            });
        });
    }
}
