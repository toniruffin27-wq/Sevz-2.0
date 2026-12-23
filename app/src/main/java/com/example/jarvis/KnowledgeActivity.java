package com.example.jarvis;

import android.app.Activity;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.provider.OpenableColumns;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.nio.charset.StandardCharsets;

/** Knowledge upload, memory search, and streaming Deep Research. */
public class KnowledgeActivity extends Activity {

    private static final int REQ_FILE = 201;

    private EditText titleField;
    private EditText pasteField;
    private TextView fileLabel;
    private byte[] fileBytes;
    private String fileName = "";
    private EditText searchField;
    private EditText researchField;
    private TextView researchOut;
    private TextView out;

    private volatile boolean researching = false;
    private volatile boolean stopResearch = false;
    private volatile HttpURLConnection researchConn;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        LinearLayout screen = Ui.screen(this, "Knowledge & Research", true);

        LinearLayout pasteCard = Ui.card(this);
        pasteCard.addView(Ui.heading(this, "Add text to knowledge"));
        titleField = Ui.input(this, "Title (optional)", false);
        pasteCard.addView(titleField);
        pasteField = Ui.input(this, "Paste notes or text here", true);
        LinearLayout.LayoutParams fp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        fp.setMargins(0, Ui.dp(this, 8), 0, 0);
        pasteCard.addView(pasteField, fp);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p.setMargins(0, Ui.dp(this, 10), 0, 0);
        pasteCard.addView(Ui.button(this, "Add to knowledge", true, v -> ingestPaste()), p);
        screen.addView(pasteCard);

        LinearLayout uploadCard = Ui.card(this);
        uploadCard.addView(Ui.heading(this, "Upload a document"));
        uploadCard.addView(Ui.text(this, "Server accepts .txt, .md, .csv, .pdf and .docx files.", 12.5f, Ui.MUTED, false));
        fileLabel = Ui.text(this, "No file chosen", 13f, Ui.TEXT, false);
        fileLabel.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 8));
        uploadCard.addView(fileLabel);
        LinearLayout urow = Ui.horizontal(this);
        urow.addView(Ui.button(this, "Choose file", false, v -> chooseFile()));
        LinearLayout.LayoutParams up = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        up.setMargins(Ui.dp(this, 8), 0, 0, 0);
        urow.addView(Ui.button(this, "Upload", false, v -> uploadFile()), up);
        uploadCard.addView(urow);
        screen.addView(uploadCard);

        LinearLayout searchCard = Ui.card(this);
        searchCard.addView(Ui.heading(this, "Knowledge search"));
        searchCard.addView(Ui.text(this, "The server has no separate knowledge-search route. This search uses memory search. Deep Research below searches the uploaded knowledge store.", 12.5f, Ui.MUTED, false));
        searchField = Ui.input(this, "Search words", false);
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        sp.setMargins(0, Ui.dp(this, 10), 0, 0);
        searchCard.addView(searchField, sp);
        LinearLayout.LayoutParams sp2 = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        sp2.setMargins(0, Ui.dp(this, 10), 0, 0);
        searchCard.addView(Ui.button(this, "Search memory", false, v -> searchMemory()), sp2);
        screen.addView(searchCard);

        LinearLayout researchCard = Ui.card(this);
        researchCard.addView(Ui.heading(this, "Deep Research"));
        researchCard.addView(Ui.text(this, "The server research agent searches your knowledge, then writes an answer. It can be slow on a small model.", 12.5f, Ui.MUTED, false));
        researchField = Ui.input(this, "Research question", false);
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rp.setMargins(0, Ui.dp(this, 10), 0, 0);
        researchCard.addView(researchField, rp);
        LinearLayout rrow = Ui.horizontal(this);
        LinearLayout.LayoutParams rp2 = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rp2.setMargins(0, Ui.dp(this, 10), 0, 0);
        rrow.addView(Ui.button(this, "Start research", true, v -> startResearch()), rp2);
        LinearLayout.LayoutParams rp3 = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rp3.setMargins(Ui.dp(this, 8), Ui.dp(this, 10), 0, 0);
        rrow.addView(Ui.button(this, "Stop", false, v -> stopResearch()), rp3);
        researchCard.addView(rrow);
        researchOut = Ui.output(this);
        LinearLayout.LayoutParams rop = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rop.setMargins(0, Ui.dp(this, 10), 0, 0);
        researchCard.addView(researchOut, rop);
        screen.addView(researchCard);

        LinearLayout outCard = Ui.card(this);
        outCard.addView(Ui.heading(this, "Result"));
        out = Ui.output(this);
        outCard.addView(out);
        screen.addView(outCard);
    }

    private void ingestPaste() {
        final String content = pasteField.getText().toString().trim();
        final String title = titleField.getText().toString().trim();
        if (content.isEmpty()) {
            Ui.toast(this, "Paste some text first.");
            return;
        }
        out.setText("Adding text\u2026");
        Ui.async(this, () -> {
            String body = new JSONObject().put("title", title).put("content", content).toString();
            return Api.call(this, "POST", "/v1/connectors/upload/ingest", body, 120000);
        }, (res, err) -> {
            if (err != null) out.setText("Add failed.\n" + err.getMessage());
            else {
                out.setText("Added.\n" + res);
                pasteField.setText("");
                titleField.setText("");
            }
        });
    }

    private void chooseFile() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("*/*");
        i.putExtra(Intent.EXTRA_MIME_TYPES, new String[]{
                "text/plain", "text/markdown", "text/csv", "application/pdf",
                "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
        });
        try {
            startActivityForResult(i, REQ_FILE);
        } catch (Exception e) {
            Ui.toast(this, "No file picker found.");
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_FILE && resultCode == RESULT_OK && data != null && data.getData() != null) {
            Uri uri = data.getData();
            try {
                fileName = displayName(uri);
                if (fileName == null || fileName.isEmpty()) fileName = "document.txt";
                try (InputStream is = getContentResolver().openInputStream(uri)) {
                    ByteArrayOutputStream outBytes = new ByteArrayOutputStream();
                    byte[] buf = new byte[8192];
                    int n;
                    while (is != null && (n = is.read(buf)) != -1) outBytes.write(buf, 0, n);
                    fileBytes = outBytes.toByteArray();
                }
                fileLabel.setText(fileName + "  \u00b7  " + fileBytes.length + " bytes");
            } catch (Exception e) {
                fileBytes = null;
                fileLabel.setText("Could not read file: " + e.getMessage());
            }
        }
    }

    private String displayName(Uri uri) {
        try (Cursor c = getContentResolver().query(uri, null, null, null, null)) {
            if (c != null && c.moveToFirst()) {
                int idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                if (idx >= 0) return c.getString(idx);
            }
        } catch (Exception ignored) {
        }
        String p = uri.getLastPathSegment();
        return p == null ? "" : p;
    }

    private void uploadFile() {
        if (fileBytes == null || fileBytes.length == 0) {
            Ui.toast(this, "Choose a file first.");
            return;
        }
        out.setText("Uploading " + fileName + "\u2026");
        final String fname = fileName;
        final byte[] bytes = fileBytes;
        final String title = titleField.getText().toString().trim();
        Ui.async(this, () -> Api.upload(this, "/v1/connectors/upload/ingest/files",
                "files", fname, bytes, title.isEmpty() ? null : title, 300000), (res, err) -> {
            if (err != null) out.setText("Upload failed.\n" + err.getMessage());
            else out.setText("Uploaded " + fname + ".\n" + res);
        });
    }

    private void searchMemory() {
        final String q = searchField.getText().toString().trim();
        if (q.isEmpty()) {
            Ui.toast(this, "Enter search words.");
            return;
        }
        out.setText("Searching\u2026");
        Ui.async(this, () -> Api.call(this, "POST", "/v1/memory/search",
                new JSONObject().put("query", q).put("top_k", 8).toString(), 60000), (res, err) -> {
            if (err != null) {
                out.setText("Search failed.\n" + err.getMessage());
                return;
            }
            try {
                JSONArray arr = new JSONObject(res).optJSONArray("results");
                if (arr == null || arr.length() == 0) {
                    out.setText("No results.");
                    return;
                }
                StringBuilder sb = new StringBuilder();
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject r = arr.optJSONObject(i);
                    if (r == null) continue;
                    sb.append(i + 1).append(". ").append(r.optString("content", "")).append("\n   score: ")
                            .append(r.optDouble("score", 0)).append("\n\n");
                }
                out.setText(sb.toString().trim());
            } catch (Exception e) {
                out.setText(res);
            }
        });
    }

    private void startResearch() {
        if (researching) return;
        final String q = researchField.getText().toString().trim();
        if (q.isEmpty()) {
            Ui.toast(this, "Enter a research question.");
            return;
        }
        researching = true;
        stopResearch = false;
        researchOut.setText("Starting research\u2026\n");
        final StringBuilder acc = new StringBuilder();
        new Thread(() -> {
            HttpURLConnection conn = null;
            try {
                JSONObject payload = new JSONObject().put("query", q);
                String model = Prefs.getModel(this);
                if (!model.isEmpty()) payload.put("model", model);
                conn = Api.open(this, "POST", "/api/research", Api.CHAT_TIMEOUT);
                researchConn = conn;
                conn.setDoOutput(true);
                conn.setRequestProperty("Content-Type", "application/json; charset=utf-8");
                try (OutputStream os = conn.getOutputStream()) {
                    os.write(payload.toString().getBytes(StandardCharsets.UTF_8));
                }
                int code = conn.getResponseCode();
                if (code >= 400) {
                    String err = Api.readAll(conn.getErrorStream());
                    throw new Api.ApiException(code, Api.friendly(code, err));
                }
                try (BufferedReader br = new BufferedReader(
                        new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = br.readLine()) != null) {
                        if (stopResearch) break;
                        line = line.trim();
                        if (!line.startsWith("data:")) continue;
                        String data = line.substring(5).trim();
                        if (data.isEmpty()) continue;
                        try {
                            JSONObject ev = new JSONObject(data);
                            String type = ev.optString("type", "");
                            if ("search_call".equals(type)) {
                                JSONObject args = ev.optJSONObject("args");
                                String qq = args == null ? ev.optString("query", "") : args.optString("query", ev.toString());
                                acc.append("\nSearching: ").append(qq).append("\n");
                            } else if ("search_result".equals(type)) {
                                acc.append("Hits: ").append(ev.optInt("num_hits", 0)).append("\n");
                            } else if ("synthesis".equals(type)) {
                                acc.append(ev.optString("text", ""));
                            } else if ("final_sources".equals(type)) {
                                JSONArray src = ev.optJSONArray("sources");
                                if (src != null && src.length() > 0) {
                                    acc.append("\n\nSources:\n");
                                    for (int i = 0; i < src.length(); i++) {
                                        acc.append("  - ").append(src.optString(i, String.valueOf(src.opt(i)))).append("\n");
                                    }
                                }
                            } else if ("done".equals(type)) {
                                acc.append("\n\n[Done]");
                            } else if ("error".equals(type)) {
                                acc.append("\nError: ").append(ev.optString("message", ev.optString("detail", "unknown")));
                            }
                        } catch (Exception ignored) {
                        }
                        final String soFar = acc.toString();
                        runOnUiThread(() -> {
                            if (!isFinishing()) researchOut.setText(soFar);
                        });
                    }
                }
                if (stopResearch) acc.append("\n\n[Stopped]");
                final String finalText = acc.toString();
                runOnUiThread(() -> {
                    if (!isFinishing()) researchOut.setText(finalText);
                    researching = false;
                    researchConn = null;
                });
            } catch (Exception e) {
                if (stopResearch) {
                    final String finalText = acc.toString() + "\n\n[Stopped]";
                    runOnUiThread(() -> {
                        if (!isFinishing()) researchOut.setText(finalText);
                        researching = false;
                        researchConn = null;
                    });
                } else {
                    final String finalText = acc.toString() + "\n\nResearch failed: " + e.getMessage();
                    runOnUiThread(() -> {
                        if (!isFinishing()) researchOut.setText(finalText);
                        researching = false;
                        researchConn = null;
                    });
                }
            } finally {
                if (conn != null) {
                    try {
                        conn.disconnect();
                    } catch (Exception ignored) {
                    }
                }
                researching = false;
                researchConn = null;
            }
        }, "sevz-research").start();
    }

    private void stopResearch() {
        if (!researching) return;
        stopResearch = true;
        final HttpURLConnection c = researchConn;
        if (c != null) {
            new Thread(() -> {
                try {
                    c.disconnect();
                } catch (Exception ignored) {
                }
            }).start();
        }
    }
}
