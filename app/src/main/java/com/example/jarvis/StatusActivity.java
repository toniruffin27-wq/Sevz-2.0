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

/** Server health, telemetry, budget, learning, channels, analytics, approvals. */
public class StatusActivity extends Activity {

    private TextView out;
    private EditText budgetTokens;
    private EditText budgetReqs;
    private EditText channelField;
    private EditText channelContent;
    private LinearLayout approvalsList;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        LinearLayout screen = Ui.screen(this, "Server Status", true);

        LinearLayout outCard = Ui.card(this);
        outCard.addView(Ui.heading(this, "Output"));
        out = Ui.output(this);
        outCard.addView(out);
        screen.addView(outCard);

        LinearLayout healthCard = Ui.card(this);
        healthCard.addView(Ui.heading(this, "Server"));
        addRow(healthCard,
                new String[]{"Health", "Server info"},
                new Runnable[]{
                        () -> fetch("Health", "/health", 15000),
                        () -> fetch("Server info", "/v1/info", 15000)
                });
        addRow(healthCard,
                new String[]{"Savings", "Security scan"},
                new Runnable[]{
                        () -> fetch("Savings", "/v1/savings", 30000),
                        () -> fetch("Security scan", "/v1/security/scan", 120000)
                });
        screen.addView(healthCard);

        LinearLayout telemetryCard = Ui.card(this);
        telemetryCard.addView(Ui.heading(this, "Telemetry"));
        addRow(telemetryCard,
                new String[]{"Stats", "Energy"},
                new Runnable[]{
                        () -> fetch("Telemetry stats", "/v1/telemetry/stats", 30000),
                        () -> fetch("Energy", "/v1/telemetry/energy", 30000)
                });
        addRow(telemetryCard,
                new String[]{"Prometheus metrics", "Reset"},
                new Runnable[]{
                        () -> fetch("Metrics", "/metrics", 30000),
                        () -> Ui.confirm(this, "Reset telemetry", "Clear telemetry records on the server?", () -> post("Reset telemetry", "/v1/telemetry/reset", "{}"))
                });
        screen.addView(telemetryCard);

        LinearLayout budgetCard = Ui.card(this);
        budgetCard.addView(Ui.heading(this, "Budget"));
        budgetCard.addView(Ui.label(this, "Max tokens per day"));
        budgetTokens = Ui.input(this, "No limit", false);
        budgetCard.addView(budgetTokens);
        budgetCard.addView(Ui.label(this, "Max requests per hour"));
        budgetReqs = Ui.input(this, "No limit", false);
        budgetCard.addView(budgetReqs);
        addRow(budgetCard,
                new String[]{"Show budget", "Set limits"},
                new Runnable[]{
                        () -> fetch("Budget", "/v1/budget", 20000),
                        this::setBudget
                });
        screen.addView(budgetCard);

        LinearLayout learningCard = Ui.card(this);
        learningCard.addView(Ui.heading(this, "Learning"));
        addRow(learningCard,
                new String[]{"Learning stats", "Routing policy"},
                new Runnable[]{
                        () -> fetch("Learning stats", "/v1/learning/stats", 30000),
                        () -> fetch("Learning policy", "/v1/learning/policy", 30000)
                });
        screen.addView(learningCard);

        LinearLayout analyticsCard = Ui.card(this);
        analyticsCard.addView(Ui.heading(this, "Analytics sharing"));
        analyticsCard.addView(Ui.text(this, "The analytics preference saves your sharing choice on the server.", 12.5f, Ui.MUTED, false));
        addRow(analyticsCard,
                new String[]{"Identity", "Sharing on"},
                new Runnable[]{
                        () -> fetch("Analytics identity", "/v1/analytics/identity", 20000),
                        () -> post("Sharing on", "/v1/analytics/preference", "{\"enabled\":true}")
                });
        addRow(analyticsCard,
                new String[]{"Sharing off", "Refresh"},
                new Runnable[]{
                        () -> post("Sharing off", "/v1/analytics/preference", "{\"enabled\":false}"),
                        () -> fetch("Analytics identity", "/v1/analytics/identity", 20000)
                });
        screen.addView(analyticsCard);

        LinearLayout channelsCard = Ui.card(this);
        channelsCard.addView(Ui.heading(this, "Channels"));
        addRow(channelsCard,
                new String[]{"Channels", "Status"},
                new Runnable[]{
                        () -> fetch("Channels", "/v1/channels", 20000),
                        () -> fetch("Channel status", "/v1/channels/status", 20000)
                });
        channelsCard.addView(Ui.label(this, "Channel name"));
        channelField = Ui.input(this, "whatsapp, telegram\u2026", false);
        channelsCard.addView(channelField);
        channelsCard.addView(Ui.label(this, "Message"));
        channelContent = Ui.input(this, "Message text", true);
        channelsCard.addView(channelContent);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p.setMargins(0, Ui.dp(this, 10), 0, 0);
        channelsCard.addView(Ui.button(this, "Send to channel", false, v -> sendChannel()), p);
        screen.addView(channelsCard);

        LinearLayout approvalsCard = Ui.card(this);
        approvalsCard.addView(Ui.heading(this, "Approvals"));
        approvalsCard.addView(Ui.text(this, "Actions the server is holding for your permission.", 12.5f, Ui.MUTED, false));
        LinearLayout.LayoutParams ap = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ap.setMargins(0, Ui.dp(this, 10), 0, Ui.dp(this, 8));
        approvalsCard.addView(Ui.button(this, "Load pending approvals", false, v -> loadApprovals()), ap);
        approvalsList = Ui.vertical(this);
        approvalsCard.addView(approvalsList);
        screen.addView(approvalsCard);

        fetch("Health", "/health", 15000);
        loadApprovals();
    }

    private void addRow(LinearLayout card, String[] labels, Runnable[] actions) {
        LinearLayout row = Ui.horizontal(this);
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rp.setMargins(0, Ui.dp(this, 8), 0, 0);
        card.addView(row, rp);
        for (int i = 0; i < labels.length; i++) {
            final Runnable action = actions[i];
            android.widget.Button b = Ui.smallButton(this, labels[i], v -> action.run());
            LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            if (i > 0) bp.setMargins(Ui.dp(this, 8), 0, 0, 0);
            row.addView(b, bp);
        }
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

    private void fetch(String label, String path, int timeout) {
        out.setText("Loading " + label + "\u2026");
        Ui.async(this, () -> Api.call(this, "GET", path, null, timeout), (res, err) -> {
            if (err != null) out.setText(label + " failed.\n" + err.getMessage());
            else out.setText(label + ":\n" + pretty(res));
        });
    }

    private void post(String label, String path, String body) {
        out.setText(label + "\u2026");
        Ui.async(this, () -> Api.call(this, "POST", path, body, 60000), (res, err) -> {
            if (err != null) out.setText(label + " failed.\n" + err.getMessage());
            else out.setText(label + ":\n" + pretty(res));
        });
    }

    private void setBudget() {
        try {
            JSONObject body = new JSONObject();
            String t = budgetTokens.getText().toString().trim();
            String r = budgetReqs.getText().toString().trim();
            if (!t.isEmpty()) body.put("max_tokens_per_day", Long.parseLong(t));
            if (!r.isEmpty()) body.put("max_requests_per_hour", Long.parseLong(r));
            out.setText("Setting budget limits\u2026");
            Ui.async(this, () -> Api.call(this, "PUT", "/v1/budget/limits", body.toString(), 30000), (res, err) -> {
                if (err != null) out.setText("Set limits failed.\n" + err.getMessage());
                else out.setText("Budget limits:\n" + pretty(res));
            });
        } catch (Exception e) {
            out.setText("Enter whole numbers only.");
        }
    }

    private void sendChannel() {
        final String ch = channelField.getText().toString().trim();
        final String msg = channelContent.getText().toString().trim();
        if (ch.isEmpty() || msg.isEmpty()) {
            Ui.toast(this, "Enter a channel and a message.");
            return;
        }
        out.setText("Sending to " + ch + "\u2026");
        Ui.async(this, () -> {
            String body = new JSONObject().put("channel", ch).put("content", msg).toString();
            return Api.call(this, "POST", "/v1/channels/send", body, 60000);
        }, (res, err) -> {
            if (err != null) out.setText("Send failed.\n" + err.getMessage());
            else {
                out.setText("Sent.\n" + pretty(res));
                channelContent.setText("");
            }
        });
    }

    private void loadApprovals() {
        approvalsList.removeAllViews();
        approvalsList.addView(Ui.text(this, "Loading\u2026", 13f, Ui.MUTED, false));
        Ui.async(this, () -> Api.call(this, "GET", "/v1/approvals/pending", null), (res, err) -> {
            approvalsList.removeAllViews();
            if (err != null) {
                approvalsList.addView(Ui.text(this, "Could not load approvals.\n" + err.getMessage(), 13f, Ui.MUTED, false));
                return;
            }
            try {
                JSONArray arr = new JSONObject(res).optJSONArray("actions");
                if (arr == null || arr.length() == 0) {
                    approvalsList.addView(Ui.text(this, "No pending approvals.", 13f, Ui.MUTED, false));
                    return;
                }
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject a = arr.optJSONObject(i);
                    if (a == null) continue;
                    final String id = a.optString("id", "");
                    LinearLayout row = Ui.vertical(this);
                    row.setPadding(0, Ui.dp(this, 7), 0, Ui.dp(this, 7));
                    row.addView(Ui.text(this, a.optString("action_type", "Action"), 14f, Ui.TEXT, true));
                    row.addView(Ui.text(this, a.optString("description", ""), 12.5f, Ui.MUTED, false));
                    row.addView(Ui.text(this, "id: " + id + "  \u00b7  tier: " + a.optString("tier", "?"), 11.5f, Ui.MUTED, false));
                    LinearLayout actions = Ui.horizontal(this);
                    actions.setPadding(0, Ui.dp(this, 6), 0, 0);
                    actions.addView(Ui.smallButton(this, "Approve", v -> {
                        out.setText("Approving\u2026");
                        Ui.async(this, () -> Api.call(this, "POST", "/v1/approvals/" + enc(id) + "/approve", "{}"), (r2, e2) -> {
                            out.setText(e2 != null ? "Approve failed.\n" + e2.getMessage() : "Approved.\n" + pretty(r2));
                            loadApprovals();
                        });
                    }));
                    LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                    p.setMargins(Ui.dp(this, 8), 0, 0, 0);
                    actions.addView(Ui.smallButton(this, "Deny", v -> {
                        out.setText("Denying\u2026");
                        Ui.async(this, () -> Api.call(this, "POST", "/v1/approvals/" + enc(id) + "/deny", "{}"), (r2, e2) -> {
                            out.setText(e2 != null ? "Deny failed.\n" + e2.getMessage() : "Denied.\n" + pretty(r2));
                            loadApprovals();
                        });
                    }), p);
                    row.addView(actions);
                    approvalsList.addView(row);
                    if (i < arr.length() - 1) approvalsList.addView(Ui.divider(this));
                }
            } catch (Exception e) {
                approvalsList.addView(Ui.text(this, "Bad approval data: " + e.getMessage(), 13f, Ui.MUTED, false));
            }
        });
    }
}
