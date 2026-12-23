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

/** Traces, feedback, and optimization runs. */
public class TracesActivity extends Activity {

    private LinearLayout traceList;
    private LinearLayout runsList;
    private EditText traceIdField;
    private EditText scoreField;
    private EditText benchmarkField;
    private TextView out;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        LinearLayout screen = Ui.screen(this, "Traces & Runs", true);

        LinearLayout traceCard = Ui.card(this);
        traceCard.addView(Ui.heading(this, "Recent traces"));
        traceCard.addView(Ui.button(this, "Refresh traces", true, v -> loadTraces()));
        traceList = Ui.vertical(this);
        traceList.setPadding(0, Ui.dp(this, 8), 0, 0);
        traceCard.addView(traceList);
        screen.addView(traceCard);

        LinearLayout fbCard = Ui.card(this);
        fbCard.addView(Ui.heading(this, "Feedback on a trace"));
        fbCard.addView(Ui.label(this, "Trace id"));
        traceIdField = Ui.input(this, "Trace id", false);
        fbCard.addView(traceIdField);
        fbCard.addView(Ui.label(this, "Score (0 to 5)"));
        scoreField = Ui.input(this, "5", false);
        scoreField.setText("5");
        fbCard.addView(scoreField);
        LinearLayout row = Ui.horizontal(this);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p.setMargins(0, Ui.dp(this, 10), 0, 0);
        row.addView(Ui.button(this, "Send feedback", false, v -> sendFeedback()), p);
        LinearLayout.LayoutParams p2 = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p2.setMargins(Ui.dp(this, 8), Ui.dp(this, 10), 0, 0);
        row.addView(Ui.button(this, "Feedback stats", false, v -> fetch("/v1/feedback/stats", "Feedback stats")), p2);
        fbCard.addView(row);
        screen.addView(fbCard);

        LinearLayout runsCard = Ui.card(this);
        runsCard.addView(Ui.heading(this, "Optimization runs"));
        runsCard.addView(Ui.button(this, "Refresh runs", false, v -> loadRuns()));
        runsCard.addView(Ui.label(this, "Benchmark name"));
        benchmarkField = Ui.input(this, "Benchmark", false);
        runsCard.addView(benchmarkField);
        LinearLayout.LayoutParams p3 = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p3.setMargins(0, Ui.dp(this, 10), 0, 0);
        runsCard.addView(Ui.button(this, "Start run", false, v -> startRun()), p3);
        runsList = Ui.vertical(this);
        runsList.setPadding(0, Ui.dp(this, 8), 0, 0);
        runsCard.addView(runsList);
        screen.addView(runsCard);

        LinearLayout outCard = Ui.card(this);
        outCard.addView(Ui.heading(this, "Details"));
        out = Ui.output(this);
        outCard.addView(out);
        screen.addView(outCard);

        loadTraces();
        loadRuns();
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
            return p.length() > 12000 ? p.substring(0, 12000) + "\n\u2026" : p;
        } catch (Exception e) {
            return res;
        }
    }

    private void loadTraces() {
        traceList.removeAllViews();
        traceList.addView(Ui.text(this, "Loading\u2026", 13f, Ui.MUTED, false));
        Ui.async(this, () -> Api.call(this, "GET", "/v1/traces?limit=20", null), (res, err) -> {
            traceList.removeAllViews();
            if (err != null) {
                traceList.addView(Ui.text(this, "Could not load traces.\n" + err.getMessage(), 13f, Ui.MUTED, false));
                return;
            }
            try {
                JSONArray arr = new JSONObject(res).optJSONArray("traces");
                if (arr == null || arr.length() == 0) {
                    traceList.addView(Ui.text(this, "No traces yet.", 13f, Ui.MUTED, false));
                    return;
                }
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject t = arr.optJSONObject(i);
                    if (t == null) continue;
                    final String id = t.optString("id", t.optString("trace_id", ""));
                    LinearLayout row = Ui.vertical(this);
                    row.setPadding(0, Ui.dp(this, 7), 0, Ui.dp(this, 7));
                    String q = t.optString("query", t.optString("input", ""));
                    row.addView(Ui.text(this, q.isEmpty() ? "Trace " + id : q, 14f, Ui.TEXT, true));
                    row.addView(Ui.text(this, id + "  \u00b7  " + t.optString("model", "") + "  \u00b7  "
                            + t.optLong("duration_ms", 0) + " ms", 12f, Ui.MUTED, false));
                    LinearLayout actions = Ui.horizontal(this);
                    actions.setPadding(0, Ui.dp(this, 6), 0, 0);
                    actions.addView(Ui.smallButton(this, "View", v -> fetch("/v1/traces/" + enc(id), "Trace")));
                    LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                    p.setMargins(Ui.dp(this, 8), 0, 0, 0);
                    actions.addView(Ui.smallButton(this, "Rate", v -> traceIdField.setText(id)), p);
                    row.addView(actions);
                    traceList.addView(row);
                    if (i < arr.length() - 1) traceList.addView(Ui.divider(this));
                }
            } catch (Exception e) {
                traceList.addView(Ui.text(this, "Bad trace data: " + e.getMessage(), 13f, Ui.MUTED, false));
            }
        });
    }

    private void fetch(String path, String label) {
        out.setText("Loading " + label + "\u2026");
        Ui.async(this, () -> Api.call(this, "GET", path, null), (res, err) -> {
            out.setText(err != null ? label + " failed.\n" + err.getMessage() : pretty(res));
        });
    }

    private void sendFeedback() {
        final String id = traceIdField.getText().toString().trim();
        if (id.isEmpty()) {
            Ui.toast(this, "Enter or pick a trace id.");
            return;
        }
        double score;
        try {
            score = Double.parseDouble(scoreField.getText().toString().trim());
        } catch (Exception e) {
            score = 5;
        }
        final double fscore = score;
        out.setText("Sending feedback\u2026");
        Ui.async(this, () -> {
            String body = new JSONObject().put("trace_id", id).put("score", fscore).put("source", "android").toString();
            return Api.call(this, "POST", "/v1/feedback", body);
        }, (res, err) -> {
            out.setText(err != null ? "Feedback failed.\n" + err.getMessage() : "Feedback sent.\n" + pretty(res));
        });
    }

    private void loadRuns() {
        runsList.removeAllViews();
        runsList.addView(Ui.text(this, "Loading\u2026", 13f, Ui.MUTED, false));
        Ui.async(this, () -> Api.call(this, "GET", "/v1/optimize/runs", null), (res, err) -> {
            runsList.removeAllViews();
            if (err != null) {
                runsList.addView(Ui.text(this, "Could not load runs.\n" + err.getMessage(), 13f, Ui.MUTED, false));
                return;
            }
            try {
                JSONArray arr = new JSONObject(res).optJSONArray("runs");
                if (arr == null || arr.length() == 0) {
                    runsList.addView(Ui.text(this, "No optimization runs.", 13f, Ui.MUTED, false));
                    return;
                }
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject r = arr.optJSONObject(i);
                    if (r == null) continue;
                    final String id = r.optString("run_id", r.optString("id", ""));
                    LinearLayout row = Ui.vertical(this);
                    row.setPadding(0, Ui.dp(this, 7), 0, Ui.dp(this, 7));
                    row.addView(Ui.text(this, r.optString("benchmark", id), 14f, Ui.TEXT, true));
                    row.addView(Ui.text(this, id + "  \u00b7  " + r.optString("status", "?"), 12f, Ui.MUTED, false));
                    row.addView(Ui.smallButton(this, "View", v -> fetch("/v1/optimize/runs/" + enc(id), "Run")));
                    runsList.addView(row);
                    if (i < arr.length() - 1) runsList.addView(Ui.divider(this));
                }
            } catch (Exception e) {
                runsList.addView(Ui.text(this, "Bad run data: " + e.getMessage(), 13f, Ui.MUTED, false));
            }
        });
    }

    private void startRun() {
        final String bench = benchmarkField.getText().toString().trim();
        if (bench.isEmpty()) {
            Ui.toast(this, "Enter a benchmark name.");
            return;
        }
        out.setText("Starting run\u2026");
        Ui.async(this, () -> {
            String body = new JSONObject().put("benchmark", bench).put("max_trials", 5).toString();
            return Api.call(this, "POST", "/v1/optimize/runs", body);
        }, (res, err) -> {
            out.setText(err != null ? "Start failed.\n" + err.getMessage() : pretty(res));
            loadRuns();
        });
    }
}
