package com.example.jarvis;

import android.Manifest;
import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.media.MediaPlayer;
import android.net.Uri;
import android.graphics.Typeface;
import android.os.Bundle;
import android.speech.RecognizerIntent;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Locale;

/** Main chat screen: streaming replies, stop, voice input, model and agent chips. */
public class MainActivity extends Activity {

    private static final int REQ_VOICE = 101;
    private static final int REQ_MIC_PERM = 102;

    private LinearLayout messagesBox;
    private ScrollView scroll;
    private EditText input;
    private Button sendBtn;
    private TextView modelChip;
    private TextView agentChip;
    private TextView statusLine;
    private OrbView orb;
    private MediaPlayer speechPlayer;
    private boolean speaking = false;
    private TextToSpeech deviceTts;
    private boolean deviceTtsReady = false;
    private boolean deviceTtsFailed = false;
    private String pendingSpeech = null;
    private int ttsSeq = 0;

    private JSONObject conv;
    private JSONArray messages;

    private volatile boolean streaming = false;
    private volatile boolean stopRequested = false;
    private volatile HttpURLConnection streamConn;
    private String loadedConvId = "";
    private String serverModel = "";
    private String serverAgent = "";

    private final String[] menuLabels = {
            "New chat", "Chats", "Models", "Agents", "Memory", "Skills",
            "Knowledge & Research", "Traces & Runs", "Server status",
            "Digest", "Connectors & Tools", "Speech", "Settings"
    };

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        if (Prefs.getUrl(this).isEmpty()) {
            Prefs.setUrl(this, "http://127.0.0.1:8000");
        }
        buildUi();
        loadConversation(getIntent().getStringExtra("conv_id"));
        if (Prefs.getKey(this).isEmpty()) {
            startActivity(new Intent(this, SettingsActivity.class));
        }
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        String id = intent.getStringExtra("conv_id");
        if (id != null && !id.equals(loadedConvId)) loadConversation(id);
    }

    @Override
    protected void onResume() {
        super.onResume();
        String cur = Prefs.currentConversationId(this);
        if (!cur.isEmpty() && !cur.equals(loadedConvId)) loadConversation(cur);
        if (Prefs.getKey(this).isEmpty()) {
            statusLine.setText("No API key. Tap here to open Settings.");
        } else if ("No API key. Tap here to open Settings.".equals(statusLine.getText().toString())) {
            statusLine.setText("");
        }
        refreshInfo();
    }

    private void buildUi() {
        getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(Ui.BG));
        LinearLayout root = Ui.vertical(this);
        root.setBackgroundColor(Ui.BG);

        LinearLayout bar = Ui.horizontal(this);
        bar.setBackgroundColor(Ui.BG);
        bar.setPadding(Ui.dp(this, 14), Ui.dp(this, 8), Ui.dp(this, 8), Ui.dp(this, 8));
        bar.setMinimumHeight(Ui.dp(this, 56));
        TextView title = Ui.title(this, "SEVZ 2.0 AI");
        bar.addView(title, Ui.lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView chats = Ui.text(this, "Chats", 14f, Ui.TEXT, true);
        chats.setPadding(Ui.dp(this, 12), Ui.dp(this, 8), Ui.dp(this, 12), Ui.dp(this, 8));
        chats.setOnClickListener(v -> startActivity(new Intent(this, ConversationsActivity.class)));
        bar.addView(chats);
        TextView listen = Ui.text(this, "Listen", 13.5f, Ui.TEXT, true);
        listen.setPadding(Ui.dp(this, 10), Ui.dp(this, 8), Ui.dp(this, 10), Ui.dp(this, 8));
        listen.setOnClickListener(v -> listenToLastReply());
        bar.addView(listen);
        TextView menu = Ui.text(this, "\u2630", 22f, Ui.TEXT, false);
        menu.setPadding(Ui.dp(this, 10), Ui.dp(this, 4), Ui.dp(this, 10), Ui.dp(this, 4));
        menu.setContentDescription("Menu");
        menu.setOnClickListener(v -> Ui.menu(this, "SEVZ 2.0 AI", menuLabels, this::openMenu));
        bar.addView(menu);
        root.addView(bar);
        root.addView(Ui.divider(this));

        LinearLayout chips = Ui.horizontal(this);
        chips.setPadding(Ui.dp(this, 12), Ui.dp(this, 8), Ui.dp(this, 12), Ui.dp(this, 8));
        modelChip = Ui.text(this, "Model: server default", 12.5f, Ui.TEXT, false);
        modelChip.setBackground(Ui.box(this, Ui.SURFACE2, Ui.DIVIDER, 20));
        modelChip.setPadding(Ui.dp(this, 12), Ui.dp(this, 7), Ui.dp(this, 12), Ui.dp(this, 7));
        modelChip.setSingleLine(true);
        modelChip.setOnClickListener(v -> startActivity(new Intent(this, ModelsActivity.class)));
        chips.addView(modelChip, Ui.lp(this, 0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f, 0, 0, 6, 0));
        agentChip = Ui.text(this, "Agent: \u2026", 12.5f, Ui.TEXT, false);
        agentChip.setBackground(Ui.box(this, Ui.SURFACE2, Ui.DIVIDER, 20));
        agentChip.setPadding(Ui.dp(this, 12), Ui.dp(this, 7), Ui.dp(this, 12), Ui.dp(this, 7));
        agentChip.setSingleLine(true);
        agentChip.setOnClickListener(v -> startActivity(new Intent(this, AgentsActivity.class)));
        chips.addView(agentChip);
        root.addView(chips);
        root.addView(Ui.divider(this));

        orb = new OrbView(this);
        orb.setContentDescription("Assistant activity orb");
        root.addView(orb, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 104)));

        scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        messagesBox = Ui.vertical(this);
        messagesBox.setPadding(Ui.dp(this, 12), Ui.dp(this, 12), Ui.dp(this, 12), Ui.dp(this, 12));
        scroll.addView(messagesBox, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        statusLine = Ui.text(this, "", 12f, Ui.MUTED, false);
        statusLine.setPadding(Ui.dp(this, 16), Ui.dp(this, 0), Ui.dp(this, 16), Ui.dp(this, 4));
        statusLine.setOnClickListener(v -> startActivity(new Intent(this, SettingsActivity.class)));
        root.addView(statusLine);

        root.addView(Ui.divider(this));
        LinearLayout inputBar = Ui.horizontal(this);
        inputBar.setBackgroundColor(Ui.BG);
        inputBar.setPadding(Ui.dp(this, 10), Ui.dp(this, 8), Ui.dp(this, 10), Ui.dp(this, 10));

        Button mic = Ui.button(this, "\uD83C\uDFA4", false, v -> onMic());
        mic.setContentDescription("Voice input");
        mic.setPadding(Ui.dp(this, 10), Ui.dp(this, 8), Ui.dp(this, 10), Ui.dp(this, 8));
        inputBar.addView(mic);

        input = Ui.input(this, "Ask SEVZ", false);
        input.setImeOptions(EditorInfo.IME_ACTION_SEND);
        input.setSingleLine(false);
        input.setMaxLines(4);
        input.setInputType(android.text.InputType.TYPE_CLASS_TEXT
                | android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE
                | android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        input.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEND) {
                send();
                return true;
            }
            return false;
        });
        LinearLayout.LayoutParams inp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        inp.setMargins(Ui.dp(this, 8), 0, Ui.dp(this, 8), 0);
        inputBar.addView(input, inp);

        sendBtn = Ui.button(this, "Send", true, v -> {
            if (streaming) stopStreaming();
            else send();
        });
        inputBar.addView(sendBtn);
        root.addView(inputBar);

        setContentView(root);
        updateChips();
    }

    private void openMenu(int index) {
        switch (index) {
            case 0:
                newChat();
                break;
            case 1:
                startActivity(new Intent(this, ConversationsActivity.class));
                break;
            case 2:
                startActivity(new Intent(this, ModelsActivity.class));
                break;
            case 3:
                startActivity(new Intent(this, AgentsActivity.class));
                break;
            case 4:
                startActivity(new Intent(this, MemoryActivity.class));
                break;
            case 5:
                startActivity(new Intent(this, SkillsActivity.class));
                break;
            case 6:
                startActivity(new Intent(this, KnowledgeActivity.class));
                break;
            case 7:
                startActivity(new Intent(this, TracesActivity.class));
                break;
            case 8:
                startActivity(new Intent(this, StatusActivity.class));
                break;
            case 9:
                startActivity(new Intent(this, DigestActivity.class));
                break;
            case 10:
                startActivity(new Intent(this, ConnectorsActivity.class));
                break;
            case 11:
                startActivity(new Intent(this, SpeechActivity.class));
                break;
            case 12:
                startActivity(new Intent(this, SettingsActivity.class));
                break;
            default:
                break;
        }
    }

    private void newChat() {
        if (streaming) stopStreaming();
        JSONObject convNew = Prefs.newConversation(this);
        loadConversation(convNew.optString("id"));
    }

    private void loadConversation(String id) {
        if (streaming) stopStreaming();
        JSONObject c = null;
        if (id != null && !id.isEmpty()) c = Prefs.get(this, id);
        if (c == null) {
            String cur = Prefs.currentConversationId(this);
            if (!cur.isEmpty()) c = Prefs.get(this, cur);
        }
        if (c == null) c = Prefs.newConversation(this);
        conv = c;
        loadedConvId = conv.optString("id");
        Prefs.setCurrentConversationId(this, loadedConvId);
        messages = conv.optJSONArray("messages");
        if (messages == null) {
            messages = new JSONArray();
            try {
                conv.put("messages", messages);
            } catch (Exception ignored) {
            }
        }
        messagesBox.removeAllViews();
        if (messages.length() == 0) {
            addWelcome();
        } else {
            for (int i = 0; i < messages.length(); i++) {
                JSONObject m = messages.optJSONObject(i);
                if (m == null) continue;
                addMessageView(m.optString("role", "assistant"), m.optString("content", ""), false);
            }
        }
        scrollDown();
    }

    private void addWelcome() {
        TextView t = Ui.text(this, "Ask anything. Type below or tap the microphone.", 13f, Ui.MUTED, false);
        t.setPadding(Ui.dp(this, 4), Ui.dp(this, 8), Ui.dp(this, 4), Ui.dp(this, 8));
        messagesBox.addView(t);
    }

    private TextView addMessageView(String role, String content, boolean autoScroll) {
        boolean user = "user".equals(role);
        TextView tv = Ui.text(this, content, 15.5f, Ui.TEXT, false);
        tv.setTextIsSelectable(true);
        tv.setBackground(Ui.box(this, user ? Ui.SURFACE2 : Ui.SURFACE, Ui.DIVIDER, 14));
        tv.setPadding(Ui.dp(this, 12), Ui.dp(this, 10), Ui.dp(this, 12), Ui.dp(this, 10));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p.setMargins(user ? Ui.dp(this, 42) : 0, Ui.dp(this, 4), user ? 0 : Ui.dp(this, 42), Ui.dp(this, 6));
        tv.setLayoutParams(p);
        messagesBox.addView(tv);
        if (autoScroll) scrollDown();
        return tv;
    }

    private void scrollDown() {
        scroll.post(() -> scroll.fullScroll(View.FOCUS_DOWN));
    }

    private void refreshInfo() {
        updateChips();
        if (Api.base(this).isEmpty()) return;
        new Thread(() -> {
            String model = "";
            String agent = "";
            try {
                String raw = Api.call(MainActivity.this, "GET", "/v1/info", null, 20000);
                JSONObject o = new JSONObject(raw);
                model = o.optString("model", "");
                agent = o.optString("agent", "");
            } catch (Exception ignored) {
            }
            final String fm = model;
            final String fa = agent;
            runOnUiThread(() -> {
                if (isFinishing()) return;
                serverModel = fm;
                serverAgent = fa;
                updateChips();
            });
        }).start();
    }

    private void updateChips() {
        String selected = Prefs.getModel(this);
        String shownModel = !selected.isEmpty() ? selected : (serverModel.isEmpty() ? "server default" : serverModel);
        modelChip.setText("Model: " + shownModel);
        String agentShown = serverAgent.isEmpty() ? "\u2026" : serverAgent;
        agentChip.setText("Agent: " + agentShown);
    }

    private void send() {
        if (streaming) return;
        final String text = input.getText().toString().trim();
        if (text.isEmpty()) return;
        if (Api.base(this).isEmpty()) {
            Ui.toast(this, "Set the server URL in Settings first.");
            startActivity(new Intent(this, SettingsActivity.class));
            return;
        }
        if (Prefs.getKey(this).isEmpty()) {
            Ui.toast(this, "Enter your API key in Settings first.");
            startActivity(new Intent(this, SettingsActivity.class));
            return;
        }
        input.setText("");
        stopSpeech();
        try {
            messages.put(new JSONObject().put("role", "user").put("content", text));
            if ("New chat".equals(conv.optString("title"))) {
                conv.put("title", Prefs.titleFrom(text));
            }
            conv.put("messages", messages);
        } catch (Exception ignored) {
        }
        Prefs.put(this, conv);
        addMessageView("user", text, true);
        startStream(text);
    }

    private void startStream(final String userText) {
        final TextView bubble = addMessageView("assistant", "", false);
        bubble.setText("\u2026");
        scrollDown();
        streaming = true;
        stopRequested = false;
        if (orb != null) orb.setTalking(true);
        sendBtn.setText("Stop");
        statusLine.setText("Connecting\u2026");
        final StringBuilder full = new StringBuilder();

        Thread t = new Thread(() -> {
            HttpURLConnection conn = null;
            try {
                String model = Prefs.getModel(MainActivity.this);
                if (model.isEmpty()) model = serverModel;
                if (model.isEmpty()) {
                    try {
                        JSONObject info = new JSONObject(Api.call(MainActivity.this, "GET", "/v1/info", null, 20000));
                        model = info.optString("model", "");
                    } catch (Exception ignored) {
                    }
                }
                if (model.isEmpty()) {
                    JSONArray data = new JSONObject(Api.call(MainActivity.this, "GET", "/v1/models", null, 30000))
                            .optJSONArray("data");
                    if (data != null && data.length() > 0) {
                        model = data.optJSONObject(0).optString("id", "");
                    }
                }
                if (model.isEmpty()) {
                    throw new Api.ApiException(0, "No model is selected. Open Models and choose a model.");
                }

                JSONObject payload = new JSONObject();
                payload.put("model", model);
                JSONArray reqMessages = new JSONArray();
                int start = Math.max(0, messages.length() - 24);
                for (int i = start; i < messages.length(); i++) {
                    JSONObject m = messages.optJSONObject(i);
                    if (m == null) continue;
                    String role = m.optString("role", "user");
                    if (!"user".equals(role) && !"assistant".equals(role)) continue;
                    reqMessages.put(new JSONObject().put("role", role).put("content", m.optString("content", "")));
                }
                payload.put("messages", reqMessages);
                payload.put("stream", true);
                payload.put("max_tokens", 1024);

                final String modelName = model;
                runOnUiThread(() -> {
                    if (!isFinishing() && streaming) statusLine.setText("Waiting for " + modelName + "\u2026");
                });

                conn = Api.open(MainActivity.this, "POST", "/v1/chat/completions", Api.CHAT_TIMEOUT);
                conn.setDoOutput(true);
                conn.setRequestProperty("Content-Type", "application/json; charset=utf-8");
                streamConn = conn;
                byte[] data = payload.toString().getBytes(StandardCharsets.UTF_8);
                try (OutputStream os = conn.getOutputStream()) {
                    os.write(data);
                }
                int code = conn.getResponseCode();
                if (code >= 400) {
                    String err = Api.readAll(conn.getErrorStream());
                    throw new Api.ApiException(code, Api.friendly(code, err));
                }
                String ct = conn.getContentType() == null ? "" : conn.getContentType();
                boolean gotAny = false;
                if (ct.contains("application/json")) {
                    String raw = Api.readAll(conn.getInputStream());
                    JSONObject jo = new JSONObject(raw);
                    JSONObject msgObj = jo.optJSONArray("choices").getJSONObject(0).optJSONObject("message");
                    String reply = (msgObj == null || msgObj.isNull("content")) ? "" : msgObj.optString("content", "");
                    full.append(reply);
                    final String soFar = full.toString();
                    runOnUiThread(() -> {
                        if (!isFinishing()) bubble.setText(soFar);
                        scrollDown();
                    });
                } else {
                    try (BufferedReader br = new BufferedReader(
                            new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8))) {
                        String line;
                        while ((line = br.readLine()) != null) {
                            if (stopRequested) break;
                            line = line.trim();
                            if (!line.startsWith("data:")) continue;
                            String payloadStr = line.substring(5).trim();
                            if (payloadStr.isEmpty()) continue;
                            if ("[DONE]".equals(payloadStr)) break;
                            try {
                                JSONObject chunk = new JSONObject(payloadStr);
                                JSONArray choices = chunk.optJSONArray("choices");
                                if (choices == null || choices.length() == 0) continue;
                                JSONObject choice = choices.getJSONObject(0);
                                JSONObject delta = choice.optJSONObject("delta");
                                if (delta == null) delta = choice.optJSONObject("message");
                                if (delta == null) continue;
                                if (delta.isNull("content")) continue;
                                String piece = delta.optString("content", "");
                                if (!piece.isEmpty()) {
                                    full.append(piece);
                                    gotAny = true;
                                    final String soFar = full.toString();
                                    final boolean first = !stopRequested;
                                    runOnUiThread(() -> {
                                        if (!isFinishing()) {
                                            bubble.setText(soFar);
                                            if (first) statusLine.setText("Writing\u2026");
                                        }
                                        scrollDown();
                                    });
                                }
                            } catch (Exception ignored) {
                            }
                        }
                    }
                }
                final boolean stopped = stopRequested;
                runOnUiThread(() -> finishReply(bubble, full.toString(), stopped, null));
            } catch (Exception e) {
                final boolean stopped = stopRequested;
                runOnUiThread(() -> finishReply(bubble, full.toString(), stopped, stopped ? null : e));
            } finally {
                if (conn != null) {
                    try {
                        conn.disconnect();
                    } catch (Exception ignored) {
                    }
                }
                streamConn = null;
                streaming = false;
            }
        }, "sevz-chat");
        t.start();
    }

    private void finishReply(TextView bubble, String text, boolean stopped, Exception err) {
        streaming = false;
        updateOrb();
        sendBtn.setText("Send");
        statusLine.setText("");
        if (err != null) {
            String msg = "Error: " + (err.getMessage() == null ? "Unknown error" : err.getMessage());
            if (text.isEmpty()) {
                bubble.setText(msg);
                bubble.setTextColor(Ui.MUTED);
            } else {
                bubble.setText(text + "\n\n" + msg);
            }
            scrollDown();
            return;
        }
        if (text.isEmpty()) {
            bubble.setText(stopped ? "Stopped." : "The server returned an empty reply.");
            bubble.setTextColor(Ui.MUTED);
            return;
        }
        try {
            messages.put(new JSONObject().put("role", "assistant").put("content", text));
            conv.put("messages", messages);
            Prefs.put(this, conv);
        } catch (Exception ignored) {
        }
        bubble.setText(text);
        if (stopped) statusLine.setText("Stopped");
        scrollDown();
    }

    private void stopStreaming() {
        if (!streaming) return;
        stopRequested = true;
        updateOrb();
        statusLine.setText("Stopping\u2026");
        final HttpURLConnection c = streamConn;
        if (c != null) {
            new Thread(() -> {
                try {
                    c.disconnect();
                } catch (Exception ignored) {
                }
            }).start();
        }
    }

    private void updateOrb() {
        if (orb != null) orb.setTalking(streaming || speaking);
    }

    /** Reads the last assistant reply aloud with the server voice. The orb moves while it plays. */
    private void listenToLastReply() {
        if (streaming) {
            Ui.toast(this, "Wait for the reply to finish first.");
            return;
        }
        String reply = "";
        if (messages != null) {
            for (int i = messages.length() - 1; i >= 0; i--) {
                JSONObject m = messages.optJSONObject(i);
                if (m != null && "assistant".equals(m.optString("role"))) {
                    reply = m.optString("content", "");
                    break;
                }
            }
        }
        final String text = reply.trim();
        if (text.isEmpty()) {
            Ui.toast(this, "No reply to read yet.");
            return;
        }
        stopSpeech();
        statusLine.setText("Creating voice\u2026");
        final String spoken = text.length() > 5000 ? text.substring(0, 5000) : text;
        Ui.async(this, () -> {
            String body = new JSONObject().put("text", spoken).toString();
            byte[] bytes = Api.postForBytes(this, "/v1/speech/synthesize", body, 300000);
            File f = new File(getCacheDir(), "sevz_chat_tts.wav");
            try (FileOutputStream fo = new FileOutputStream(f)) {
                fo.write(bytes);
            }
            return f.getAbsolutePath();
        }, (res, err) -> {
            if (err != null) {
                statusLine.setText("");
                speakOnDevice(text);
                return;
            }
            try {
                speaking = true;
                updateOrb();
                statusLine.setText("Speaking\u2026");
                speechPlayer = MediaPlayer.create(this, Uri.fromFile(new File(res)));
                if (speechPlayer == null) {
                    stopSpeech();
                    statusLine.setText("");
                    Ui.toast(this, "Could not play the audio.");
                    return;
                }
                speechPlayer.setOnCompletionListener(mp -> {
                    stopSpeech();
                    statusLine.setText("");
                });
                speechPlayer.start();
            } catch (Exception e) {
                stopSpeech();
                statusLine.setText("");
                Ui.toast(this, "Play failed: " + e.getMessage());
            }
        });
    }

    private void stopSpeech() {
        boolean wasSpeaking = speaking;
        speaking = false;
        if (speechPlayer != null) {
            try {
                if (speechPlayer.isPlaying()) speechPlayer.stop();
            } catch (Exception ignored) {
            }
            try {
                speechPlayer.release();
            } catch (Exception ignored) {
            }
            speechPlayer = null;
        }
        if (wasSpeaking && deviceTts != null) {
            try {
                deviceTts.stop();
            } catch (Exception ignored) {
            }
        }
        updateOrb();
    }

    /** Uses the tablet voice when the server has no voice audio. */
    private void speakOnDevice(String text) {
        if (deviceTtsReady && deviceTts != null) {
            startDeviceSpeech(text);
            return;
        }
        if (deviceTtsFailed) {
            statusLine.setText("");
            Ui.alert(this, "Voice", "The server could not make voice audio, and this tablet has no voice engine. Check the server voice settings, or install a text-to-speech engine on the tablet.");
            return;
        }
        pendingSpeech = text;
        statusLine.setText("Starting tablet voice\u2026");
        if (deviceTts == null) {
            deviceTts = new TextToSpeech(this, status -> runOnUiThread(() -> {
                if (status == TextToSpeech.SUCCESS) {
                    deviceTtsReady = true;
                    deviceTts.setOnUtteranceProgressListener(new UtteranceProgressListener() {
                        @Override
                        public void onStart(String id) {
                        }

                        @Override
                        public void onDone(String id) {
                            runOnUiThread(MainActivity.this::finishDeviceSpeech);
                        }

                        @Override
                        public void onStop(String id, boolean interrupted) {
                            runOnUiThread(MainActivity.this::finishDeviceSpeech);
                        }

                        @Override
                        public void onError(String id) {
                            runOnUiThread(MainActivity.this::finishDeviceSpeech);
                        }
                    });
                    String t = pendingSpeech;
                    pendingSpeech = null;
                    if (t != null) startDeviceSpeech(t);
                } else {
                    deviceTtsFailed = true;
                    pendingSpeech = null;
                    statusLine.setText("");
                    Ui.alert(this, "Voice", "The server could not make voice audio, and this tablet has no voice engine. Check the server voice settings, or install a text-to-speech engine on the tablet.");
                }
            }));
        }
    }

    private void startDeviceSpeech(String text) {
        if (deviceTts == null || !deviceTtsReady) return;
        try {
            int lang = deviceTts.setLanguage(Locale.getDefault());
            if (lang == TextToSpeech.LANG_MISSING_DATA || lang == TextToSpeech.LANG_NOT_SUPPORTED) {
                lang = deviceTts.setLanguage(Locale.US);
            }
            if (lang == TextToSpeech.LANG_MISSING_DATA || lang == TextToSpeech.LANG_NOT_SUPPORTED) {
                deviceTtsReady = false;
                deviceTtsFailed = true;
                stopSpeech();
                statusLine.setText("");
                Ui.alert(this, "Voice", "This tablet has no voice for the reply language. Install a text-to-speech voice in the tablet settings.");
                return;
            }
            speaking = true;
            updateOrb();
            statusLine.setText("Speaking\u2026");
            int res = deviceTts.speak(text, TextToSpeech.QUEUE_FLUSH, (Bundle) null, "sevz-" + (++ttsSeq));
            if (res != TextToSpeech.SUCCESS) {
                stopSpeech();
                statusLine.setText("");
                Ui.toast(this, "The tablet voice could not speak.");
            }
        } catch (Exception e) {
            stopSpeech();
            statusLine.setText("");
            Ui.toast(this, "The tablet voice could not speak.");
        }
    }

    private void finishDeviceSpeech() {
        if (!speaking) return;
        stopSpeech();
        if (statusLine != null) statusLine.setText("");
    }

    @Override
    protected void onStop() {
        stopSpeech();
        if (statusLine != null) statusLine.setText("");
        super.onStop();
    }

    @Override
    protected void onDestroy() {
        stopSpeech();
        if (deviceTts != null) {
            try {
                deviceTts.shutdown();
            } catch (Exception ignored) {
            }
            deviceTts = null;
        }
        super.onDestroy();
    }

    private void onMic() {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, REQ_MIC_PERM);
            return;
        }
        startVoice();
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQ_MIC_PERM) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                startVoice();
            } else {
                Ui.toast(this, "Microphone permission is needed for voice input.");
            }
        }
    }

    private void startVoice() {
        Intent i = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        i.putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak to SEVZ");
        i.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1);
        try {
            startActivityForResult(i, REQ_VOICE);
        } catch (ActivityNotFoundException e) {
            Ui.alert(this, "Voice input", "No speech recognizer is available on this device. Install Google speech services or the Google app.");
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_VOICE) {
            if (resultCode == RESULT_OK && data != null) {
                ArrayList<String> results = data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);
                if (results != null && !results.isEmpty()) {
                    String spoken = results.get(0);
                    String old = input.getText().toString();
                    String merged = old.trim().isEmpty() ? spoken : old.trim() + " " + spoken;
                    input.setText(merged);
                    input.setSelection(input.getText().length());
                }
            }
        }
    }
}
