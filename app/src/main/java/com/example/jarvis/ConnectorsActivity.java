package com.example.jarvis;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.net.URLEncoder;

/** Connectors, OAuth links, sync, and tool credentials. */
public class ConnectorsActivity extends Activity {

    private LinearLayout connectorList;
    private LinearLayout toolsList;
    private TextView out;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        LinearLayout screen = Ui.screen(this, "Connectors & Tools", true);

        LinearLayout outCard = Ui.card(this);
        outCard.addView(Ui.heading(this, "Output"));
        out = Ui.output(this);
        outCard.addView(out);
        screen.addView(outCard);

        LinearLayout connCard = Ui.card(this);
        connCard.addView(Ui.heading(this, "Connectors"));
        connCard.addView(Ui.text(this, "Connectors bring outside data into the server knowledge store. OAuth links open in the browser. Connect needs a JSON body with the connector credentials.", 12.5f, Ui.MUTED, false));
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rp.setMargins(0, Ui.dp(this, 10), 0, Ui.dp(this, 8));
        connCard.addView(Ui.button(this, "Refresh connectors", true, v -> loadConnectors()), rp);
        connectorList = Ui.vertical(this);
        connCard.addView(connectorList);
        screen.addView(connCard);

        LinearLayout toolsCard = Ui.card(this);
        toolsCard.addView(Ui.heading(this, "Tool credentials"));
        toolsCard.addView(Ui.text(this, "Some tools need keys or tokens. Credentials are sent to your server and are not saved in this app.", 12.5f, Ui.MUTED, false));
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tp.setMargins(0, Ui.dp(this, 10), 0, Ui.dp(this, 8));
        toolsCard.addView(Ui.button(this, "Load tools", false, v -> loadTools()), tp);
        toolsList = Ui.vertical(this);
        toolsCard.addView(toolsList);
        screen.addView(toolsCard);

        loadConnectors();
    }

    private String enc(String s) {
        try {
            return URLEncoder.encode(s, "UTF-8").replace("+", "%20");
        } catch (Exception e) {
            return s;
        }
    }

    private String pretty(String res) {
        try {
            String p = new JSONObject(res).toString(2);
            return p.length() > 10000 ? p.substring(0, 10000) + "\n\u2026" : p;
        } catch (Exception e) {
            return res;
        }
    }

    private void get(String label, String path) {
        out.setText("Loading " + label + "\u2026");
        Ui.async(this, () -> Api.call(this, "GET", path, null), (res, err) -> {
            if (err != null) out.setText(label + " failed.\n" + err.getMessage());
            else {
                out.setText(label + ":\n" + pretty(res));
                if ("OAuth start".equals(label)) openAuthUrl(res);
            }
        });
    }

    private void post(String label, String path, String body, boolean reloadConnectors) {
        out.setText(label + "\u2026");
        Ui.async(this, () -> Api.call(this, "POST", path, body, 120000), (res, err) -> {
            if (err != null) out.setText(label + " failed.\n" + err.getMessage());
            else {
                out.setText(label + ":\n" + pretty(res));
                if (reloadConnectors) loadConnectors();
            }
        });
    }

    private void openAuthUrl(String res) {
        try {
            JSONObject o = new JSONObject(res);
            String url = o.optString("auth_url", o.optString("authorization_url", o.optString("url", "")));
            if (url.startsWith("http://") || url.startsWith("https://")) {
                Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
                startActivity(i);
            }
        } catch (Exception ignored) {
        }
    }

    private void loadConnectors() {
        connectorList.removeAllViews();
        connectorList.addView(Ui.text(this, "Loading\u2026", 13f, Ui.MUTED, false));
        Ui.async(this, () -> Api.call(this, "GET", "/v1/connectors", null), (res, err) -> {
            connectorList.removeAllViews();
            if (err != null) {
                connectorList.addView(Ui.text(this, "Could not load connectors.\n" + err.getMessage(), 13f, Ui.MUTED, false));
                return;
            }
            try {
                JSONArray arr = new JSONObject(res).optJSONArray("connectors");
                if (arr == null || arr.length() == 0) {
                    connectorList.addView(Ui.text(this, "No connectors on this server.", 13f, Ui.MUTED, false));
                    return;
                }
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject c = arr.optJSONObject(i);
                    if (c == null) continue;
                    final String id = c.optString("connector_id", c.optString("id", ""));
                    if (id.isEmpty()) continue;
                    LinearLayout row = Ui.vertical(this);
                    row.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 8));
                    String state = c.optBoolean("connected", false) ? "CONNECTED" : "not connected";
                    row.addView(Ui.text(this, c.optString("display_name", id), 14.5f, Ui.TEXT, true));
                    row.addView(Ui.text(this, id + "  \u00b7  " + c.optString("auth_type", "?") + "  \u00b7  " + state
                            + (c.has("chunks") ? "  \u00b7  " + c.optInt("chunks", 0) + " chunks" : ""), 12f, Ui.MUTED, false));
                    LinearLayout r1 = Ui.horizontal(this);
                    r1.setPadding(0, Ui.dp(this, 6), 0, 0);
                    r1.addView(Ui.smallButton(this, "Detail", v -> get("Connector detail", "/v1/connectors/" + enc(id))));
                    addBtn(r1, "Connect", v -> Ui.prompt(this, "Connect " + id, "Credentials JSON", "{}", true, false, value -> {
                        String body = value.trim().isEmpty() ? "{}" : value.trim();
                        post("Connect " + id, "/v1/connectors/" + enc(id) + "/connect", body, true);
                    }));
                    addBtn(r1, "OAuth link", v -> get("OAuth start", "/v1/connectors/" + enc(id) + "/oauth/start"));
                    row.addView(r1);
                    LinearLayout r2 = Ui.horizontal(this);
                    r2.setPadding(0, Ui.dp(this, 6), 0, 0);
                    r2.addView(Ui.smallButton(this, "Sync", v -> post("Sync " + id, "/v1/connectors/" + enc(id) + "/sync", "{}", false)));
                    addBtn(r2, "Sync status", v -> get("Sync status", "/v1/connectors/" + enc(id) + "/sync"));
                    addBtn(r2, "Disconnect", v -> Ui.confirm(this, "Disconnect " + id, "Disconnect " + id + " on the server?", () ->
                            post("Disconnect " + id, "/v1/connectors/" + enc(id) + "/disconnect", "{}", true)));
                    row.addView(r2);
                    connectorList.addView(row);
                    if (i < arr.length() - 1) connectorList.addView(Ui.divider(this));
                }
            } catch (Exception e) {
                connectorList.addView(Ui.text(this, "Bad connector data: " + e.getMessage(), 13f, Ui.MUTED, false));
            }
        });
    }

    private void addBtn(LinearLayout row, String label, android.view.View.OnClickListener click) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p.setMargins(Ui.dp(this, 6), 0, 0, 0);
        row.addView(Ui.smallButton(this, label, click), p);
    }

    private void loadTools() {
        toolsList.removeAllViews();
        toolsList.addView(Ui.text(this, "Loading\u2026", 13f, Ui.MUTED, false));
        Ui.async(this, () -> Api.call(this, "GET", "/v1/tools", null), (res, err) -> {
            toolsList.removeAllViews();
            if (err != null) {
                toolsList.addView(Ui.text(this, "Could not load tools.\n" + err.getMessage(), 13f, Ui.MUTED, false));
                return;
            }
            try {
                JSONArray arr = new JSONObject(res).optJSONArray("tools");
                if (arr == null || arr.length() == 0) {
                    toolsList.addView(Ui.text(this, "No tools reported.", 13f, Ui.MUTED, false));
                    return;
                }
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject t = arr.optJSONObject(i);
                    if (t == null) continue;
                    final String name = t.optString("name", "");
                    if (name.isEmpty()) continue;
                    LinearLayout row = Ui.vertical(this);
                    row.setPadding(0, Ui.dp(this, 7), 0, Ui.dp(this, 7));
                    row.addView(Ui.text(this, name, 14f, Ui.TEXT, true));
                    JSONArray keys = t.optJSONArray("credential_keys");
                    String desc = t.optString("description", "");
                    if (desc.length() > 130) desc = desc.substring(0, 130) + "\u2026";
                    row.addView(Ui.text(this, (desc.isEmpty() ? "" : desc + "\n")
                            + t.optString("category", "") + (t.optBoolean("configured", false) ? "  \u00b7 configured" : "")
                            + (keys != null && keys.length() > 0 ? "  \u00b7 keys: " + keys.toString() : ""), 12f, Ui.MUTED, false));
                    LinearLayout actions = Ui.horizontal(this);
                    actions.setPadding(0, Ui.dp(this, 6), 0, 0);
                    actions.addView(Ui.smallButton(this, "Set credential", v -> Ui.prompt(this, "Set credential on " + name, "key=value", "", false, false, value -> {
                        int eq = value.indexOf('=');
                        if (eq <= 0) {
                            Ui.toast(this, "Use key=value");
                            return;
                        }
                        try {
                            String key = value.substring(0, eq).trim();
                            String val = value.substring(eq + 1).trim();
                            String body = new JSONObject().put(key, val).toString();
                            post("Save credential", "/v1/tools/" + enc(name) + "/credentials", body, false);
                        } catch (Exception e) {
                            out.setText(e.getMessage());
                        }
                    })));
                    addBtn(actions, "Status", v -> get("Credential status", "/v1/tools/" + enc(name) + "/credentials/status"));
                    addBtn(actions, "Delete key", v -> Ui.prompt(this, "Delete credential key on " + name, "Key name", "", false, false, value -> {
                        final String key = value.trim();
                        if (key.isEmpty()) return;
                        out.setText("Deleting credential\u2026");
                        Ui.async(this, () -> Api.call(this, "DELETE", "/v1/tools/" + enc(name) + "/credentials/" + enc(key), null), (r2, e2) -> {
                            out.setText(e2 != null ? "Delete failed.\n" + e2.getMessage() : "Deleted.\n" + pretty(r2));
                        });
                    }));
                    row.addView(actions);
                    toolsList.addView(row);
                    if (i < arr.length() - 1) toolsList.addView(Ui.divider(this));
                }
            } catch (Exception e) {
                toolsList.addView(Ui.text(this, "Bad tool data: " + e.getMessage(), 13f, Ui.MUTED, false));
            }
        });
    }
}
