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

/** Agent types, running agents, managed agents, and templates. */
public class AgentsActivity extends Activity {

    private TextView activeView;
    private LinearLayout typesList;
    private LinearLayout runningList;
    private LinearLayout managedList;
    private LinearLayout templatesList;
    private EditText agentTypeField;
    private EditText agentIdField;
    private EditText managedName;
    private EditText managedType;
    private TextView out;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        LinearLayout content = Ui.screen(this, "Agents", true);

        LinearLayout activeCard = Ui.card(this);
        activeCard.addView(Ui.heading(this, "Server chat agent"));
        activeView = Ui.text(this, "Loading\u2026", 14f, Ui.TEXT, false);
        activeView.setPadding(0, 0, 0, Ui.dp(this, 8));
        activeCard.addView(activeView);
        activeCard.addView(Ui.text(this, "OpenJarvis fixes the chat agent when the server starts. This app cannot switch it over the API. To change it, stop the server and run the command shown for the agent type you want.", 12.5f, Ui.MUTED, false));
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rp.setMargins(0, Ui.dp(this, 10), 0, 0);
        activeCard.addView(Ui.button(this, "Refresh", true, v -> refresh()), rp);
        content.addView(activeCard);

        LinearLayout typesCard = Ui.card(this);
        typesCard.addView(Ui.heading(this, "Agent types on the server"));
        typesList = Ui.vertical(this);
        typesCard.addView(typesList);
        content.addView(typesCard);

        LinearLayout runningCard = Ui.card(this);
        runningCard.addView(Ui.heading(this, "Running agents"));
        runningCard.addView(Ui.label(this, "Agent type"));
        agentTypeField = Ui.input(this, "simple, orchestrator, react, openhands\u2026", false);
        runningCard.addView(agentTypeField);
        runningCard.addView(Ui.label(this, "Agent id (optional)"));
        agentIdField = Ui.input(this, "Leave empty for an automatic id", false);
        runningCard.addView(agentIdField);
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        sp.setMargins(0, Ui.dp(this, 10), 0, 0);
        runningCard.addView(Ui.button(this, "Spawn agent", false, v -> spawnAgent()), sp);
        runningList = Ui.vertical(this);
        runningList.setPadding(0, Ui.dp(this, 8), 0, 0);
        runningCard.addView(runningList);
        content.addView(runningCard);

        LinearLayout statusCard = Ui.card(this);
        statusCard.addView(Ui.heading(this, "Agent status"));
        LinearLayout row = Ui.horizontal(this);
        row.addView(Ui.button(this, "Health", false, v -> fetch("/v1/agents/health", "Agent health")));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p.setMargins(Ui.dp(this, 8), 0, 0, 0);
        row.addView(Ui.button(this, "Errors", false, v -> fetch("/v1/agents/errors", "Agent errors")), p);
        statusCard.addView(row);
        content.addView(statusCard);

        LinearLayout managedCard = Ui.card(this);
        managedCard.addView(Ui.heading(this, "Managed agents"));
        managedCard.addView(Ui.text(this, "Background agents with tasks, run state, and a history. These exist only if the server has the agent manager enabled.", 12.5f, Ui.MUTED, false));
        managedCard.addView(Ui.label(this, "Name"));
        managedName = Ui.input(this, "My agent", false);
        managedCard.addView(managedName);
        managedCard.addView(Ui.label(this, "Agent type"));
        managedType = Ui.input(this, "monitor_operative", false);
        managedCard.addView(managedType);
        LinearLayout mrow = Ui.horizontal(this);
        mrow.addView(Ui.button(this, "Create", false, v -> createManaged()));
        LinearLayout.LayoutParams mp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        mp.setMargins(Ui.dp(this, 8), 0, 0, 0);
        mrow.addView(Ui.button(this, "Refresh", true, v -> loadManaged()), mp);
        LinearLayout.LayoutParams mrp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        mrp.setMargins(0, Ui.dp(this, 10), 0, 0);
        managedCard.addView(mrow, mrp);
        managedList = Ui.vertical(this);
        managedList.setPadding(0, Ui.dp(this, 8), 0, 0);
        managedCard.addView(managedList);
        content.addView(managedCard);

        LinearLayout templatesCard = Ui.card(this);
        templatesCard.addView(Ui.heading(this, "Agent templates"));
        templatesCard.addView(Ui.button(this, "Load templates", false, v -> loadTemplates()));
        templatesList = Ui.vertical(this);
        templatesList.setPadding(0, Ui.dp(this, 8), 0, 0);
        templatesCard.addView(templatesList);
        content.addView(templatesCard);

        out = Ui.output(this);
        content.addView(out);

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
        typesList.removeAllViews();
        typesList.addView(Ui.text(this, "Loading\u2026", 13f, Ui.MUTED, false));
        runningList.removeAllViews();
        Ui.async(this, () -> {
            String info;
            try {
                info = Api.call(this, "GET", "/v1/info", null, 15000);
            } catch (Exception e) {
                info = "";
            }
            String agents = Api.call(this, "GET", "/v1/agents", null, 20000);
            return new JSONObject().put("info", info).put("agents", agents).toString();
        }, (res, err) -> {
            typesList.removeAllViews();
            if (err != null) {
                typesList.addView(Ui.text(this, "Could not load agents.\n" + err.getMessage(), 13.5f, Ui.MUTED, false));
                return;
            }
            try {
                JSONObject bundle = new JSONObject(res);
                String infoRaw = bundle.optString("info", "");
                String serverModel = "";
                String agent = "";
                if (!infoRaw.isEmpty()) {
                    JSONObject info = new JSONObject(infoRaw);
                    serverModel = info.optString("model", "");
                    agent = info.optString("agent", "");
                }
                activeView.setText("Current agent: " + (agent.isEmpty() ? "unknown" : agent)
                        + (serverModel.isEmpty() ? "" : "   \u00b7   Model: " + serverModel));

                JSONObject root = new JSONObject(bundle.optString("agents", "{}"));
                JSONArray registered = root.optJSONArray("registered");
                if (registered == null || registered.length() == 0) {
                    typesList.addView(Ui.text(this, "No agent types were reported by the server.", 13.5f, Ui.MUTED, false));
                } else {
                    for (int i = 0; i < registered.length(); i++) {
                        JSONObject a = registered.optJSONObject(i);
                        if (a == null) continue;
                        final String key = a.optString("key", "");
                        boolean current = key.equals(agent);
                        boolean tools = a.optBoolean("accepts_tools", false);
                        LinearLayout row = Ui.vertical(this);
                        row.setPadding(0, Ui.dp(this, 7), 0, Ui.dp(this, 7));
                        row.addView(Ui.text(this, key + (current ? "  \u00b7 ACTIVE" : ""), 14.5f, Ui.TEXT, true));
                        row.addView(Ui.text(this, a.optString("class", "") + (tools ? "  \u00b7 accepts tools" : ""), 12f, Ui.MUTED, false));
                        LinearLayout actions = Ui.horizontal(this);
                        actions.setPadding(0, Ui.dp(this, 6), 0, 0);
                        actions.addView(Ui.smallButton(this, "Copy start command", v -> {
                            Ui.copy(this, "command", "jarvis serve --agent " + key);
                        }));
                        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                        p.setMargins(Ui.dp(this, 8), 0, 0, 0);
                        actions.addView(Ui.smallButton(this, "Spawn", v -> {
                            agentTypeField.setText(key);
                            spawnAgent();
                        }), p);
                        row.addView(actions);
                        typesList.addView(row);
                        if (i < registered.length() - 1) typesList.addView(Ui.divider(this));
                    }
                }

                JSONArray running = root.optJSONArray("running");
                runningList.removeAllViews();
                if (running == null || running.length() == 0) {
                    runningList.addView(Ui.text(this, "No spawned agents are running.", 13f, Ui.MUTED, false));
                } else {
                    for (int i = 0; i < running.length(); i++) {
                        JSONObject a = running.optJSONObject(i);
                        if (a == null) continue;
                        final String id = a.optString("id", a.optString("agent_id", ""));
                        LinearLayout row = Ui.vertical(this);
                        row.setPadding(0, Ui.dp(this, 7), 0, Ui.dp(this, 7));
                        row.addView(Ui.text(this, id, 14f, Ui.TEXT, true));
                        row.addView(Ui.text(this, a.optString("agent_type", "?") + "  \u00b7  " + a.optString("status", "?"), 12f, Ui.MUTED, false));
                        LinearLayout actions = Ui.horizontal(this);
                        actions.setPadding(0, Ui.dp(this, 6), 0, 0);
                        actions.addView(Ui.smallButton(this, "Message", v -> Ui.prompt(this, "Message agent " + id, "Message", "", true, false, text -> {
                            if (text.trim().isEmpty()) return;
                            try {
                                post("/v1/agents/" + enc(id) + "/message", new JSONObject().put("message", text).toString(), "Message sent");
                            } catch (Exception e) {
                                out.setText(e.getMessage());
                            }
                        })));
                        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                        p.setMargins(Ui.dp(this, 8), 0, 0, 0);
                        actions.addView(Ui.smallButton(this, "Stop", v -> delete("/v1/agents/" + enc(id), "Stop agent")), p);
                        row.addView(actions);
                        runningList.addView(row);
                        if (i < running.length() - 1) runningList.addView(Ui.divider(this));
                    }
                }
            } catch (Exception e) {
                typesList.addView(Ui.text(this, "Bad agent data: " + e.getMessage(), 13.5f, Ui.MUTED, false));
            }
        });
    }

    private void spawnAgent() {
        String type = agentTypeField.getText().toString().trim();
        if (type.isEmpty()) {
            Ui.toast(this, "Enter an agent type.");
            return;
        }
        String id = agentIdField.getText().toString().trim();
        try {
            JSONObject body = new JSONObject().put("agent_type", type);
            if (!id.isEmpty()) body.put("agent_id", id);
            out.setText("Spawning " + type + "\u2026");
            Ui.async(this, () -> Api.call(this, "POST", "/v1/agents", body.toString()), (res, err) -> {
                if (err != null) {
                    out.setText("Spawn failed.\n" + err.getMessage());
                } else {
                    out.setText("Spawned.\n" + res);
                    refresh();
                }
            });
        } catch (Exception e) {
            out.setText(e.getMessage());
        }
    }

    private void fetch(String path, String label) {
        out.setText("Loading " + label + "\u2026");
        Ui.async(this, () -> Api.call(this, "GET", path, null), (res, err) -> {
            out.setText(err != null ? label + " failed.\n" + err.getMessage() : label + ":\n" + pretty(res));
        });
    }

    private void post(String path, String body, String label) {
        out.setText(label + "\u2026");
        Ui.async(this, () -> Api.call(this, "POST", path, body), (res, err) -> {
            out.setText(err != null ? label + " failed.\n" + err.getMessage() : label + ".\n" + pretty(res));
            refresh();
        });
    }

    private void delete(String path, String label) {
        out.setText(label + "\u2026");
        Ui.async(this, () -> Api.call(this, "DELETE", path, null), (res, err) -> {
            out.setText(err != null ? label + " failed.\n" + err.getMessage() : label + " done.\n" + pretty(res));
            refresh();
        });
    }

    private String pretty(String res) {
        try {
            String p = new JSONObject(res).toString(2);
            return p.length() > 8000 ? p.substring(0, 8000) + "\n\u2026" : p;
        } catch (Exception e) {
            return res;
        }
    }

    private void loadManaged() {
        managedList.removeAllViews();
        managedList.addView(Ui.text(this, "Loading\u2026", 13f, Ui.MUTED, false));
        Ui.async(this, () -> Api.call(this, "GET", "/v1/managed-agents", null), (res, err) -> {
            managedList.removeAllViews();
            if (err != null) {
                managedList.addView(Ui.text(this, "Managed agents are not available.\n" + err.getMessage(), 13f, Ui.MUTED, false));
                return;
            }
            try {
                JSONArray arr = new JSONObject(res).optJSONArray("agents");
                if (arr == null || arr.length() == 0) {
                    managedList.addView(Ui.text(this, "No managed agents.", 13f, Ui.MUTED, false));
                    return;
                }
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject a = arr.optJSONObject(i);
                    if (a == null) continue;
                    final String id = a.optString("id", a.optString("agent_id", ""));
                    LinearLayout row = Ui.vertical(this);
                    row.setPadding(0, Ui.dp(this, 7), 0, Ui.dp(this, 7));
                    row.addView(Ui.text(this, a.optString("name", id), 14.5f, Ui.TEXT, true));
                    row.addView(Ui.text(this, id + "  \u00b7  " + a.optString("agent_type", "?") + "  \u00b7  " + a.optString("status", "?"), 12f, Ui.MUTED, false));
                    LinearLayout actions = Ui.horizontal(this);
                    actions.setPadding(0, Ui.dp(this, 6), 0, 0);
                    actions.addView(Ui.smallButton(this, "Run", v -> post("/v1/managed-agents/" + enc(id) + "/run", "{}", "Run agent")));
                    addBtn(actions, "Pause", () -> post("/v1/managed-agents/" + enc(id) + "/pause", "{}", "Pause agent"));
                    addBtn(actions, "Resume", () -> post("/v1/managed-agents/" + enc(id) + "/resume", "{}", "Resume agent"));
                    addBtn(actions, "Tasks", () -> fetch("/v1/managed-agents/" + enc(id) + "/tasks", "Agent tasks"));
                    addBtn(actions, "Messages", () -> fetch("/v1/managed-agents/" + enc(id) + "/messages", "Agent messages"));
                    addBtn(actions, "Delete", () -> delete("/v1/managed-agents/" + enc(id), "Delete agent"));
                    row.addView(actions);
                    managedList.addView(row);
                    if (i < arr.length() - 1) managedList.addView(Ui.divider(this));
                }
            } catch (Exception e) {
                managedList.addView(Ui.text(this, "Bad managed agent data: " + e.getMessage(), 13f, Ui.MUTED, false));
            }
        });
    }

    private void addBtn(LinearLayout actions, String label, Runnable action) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p.setMargins(Ui.dp(this, 6), 0, 0, 0);
        actions.addView(Ui.smallButton(this, label, v -> action.run()), p);
    }

    private void createManaged() {
        String name = managedName.getText().toString().trim();
        String type = managedType.getText().toString().trim();
        if (name.isEmpty()) {
            Ui.toast(this, "Enter a name.");
            return;
        }
        if (type.isEmpty()) type = "monitor_operative";
        try {
            String body = new JSONObject().put("name", name).put("agent_type", type).toString();
            out.setText("Creating managed agent\u2026");
            Ui.async(this, () -> Api.call(this, "POST", "/v1/managed-agents", body), (res, err) -> {
                out.setText(err != null ? "Create failed.\n" + err.getMessage() : "Created.\n" + pretty(res));
                loadManaged();
            });
        } catch (Exception e) {
            out.setText(e.getMessage());
        }
    }

    private void loadTemplates() {
        templatesList.removeAllViews();
        templatesList.addView(Ui.text(this, "Loading\u2026", 13f, Ui.MUTED, false));
        Ui.async(this, () -> Api.call(this, "GET", "/v1/templates", null), (res, err) -> {
            templatesList.removeAllViews();
            if (err != null) {
                templatesList.addView(Ui.text(this, "Templates are not available.\n" + err.getMessage(), 13f, Ui.MUTED, false));
                return;
            }
            try {
                JSONArray arr = new JSONObject(res).optJSONArray("templates");
                if (arr == null || arr.length() == 0) {
                    templatesList.addView(Ui.text(this, "No templates.", 13f, Ui.MUTED, false));
                    return;
                }
                for (int i = 0; i < arr.length(); i++) {
                    Object item = arr.opt(i);
                    JSONObject t = item instanceof JSONObject ? (JSONObject) item : new JSONObject();
                    final String id = t.optString("id", t.optString("template_id", String.valueOf(item)));
                    String name = t.optString("name", id);
                    LinearLayout row = Ui.vertical(this);
                    row.setPadding(0, Ui.dp(this, 7), 0, Ui.dp(this, 7));
                    row.addView(Ui.text(this, name, 14f, Ui.TEXT, true));
                    String desc = t.optString("description", "");
                    if (!desc.isEmpty()) row.addView(Ui.text(this, desc, 12f, Ui.MUTED, false));
                    row.addView(Ui.smallButton(this, "Instantiate", v -> Ui.prompt(this, "New agent from " + name, "Agent name", name, false, false, value -> {
                        if (value.trim().isEmpty()) return;
                        try {
                            String body = new JSONObject().put("name", value.trim()).put("template_id", id).toString();
                            post("/v1/templates/" + enc(id) + "/instantiate", body, "Instantiate template");
                        } catch (Exception e) {
                            out.setText(e.getMessage());
                        }
                    })));
                    templatesList.addView(row);
                    if (i < arr.length() - 1) templatesList.addView(Ui.divider(this));
                }
            } catch (Exception e) {
                templatesList.addView(Ui.text(this, "Bad template data: " + e.getMessage(), 13f, Ui.MUTED, false));
            }
        });
    }
}
