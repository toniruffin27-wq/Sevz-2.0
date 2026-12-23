package com.example.jarvis;

import android.app.Activity;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Bundle;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;

/** Morning digest: today, generate, history, schedule, audio playback. */
public class DigestActivity extends Activity {

    private TextView out;
    private EditText cronField;
    private MediaPlayer player;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        LinearLayout screen = Ui.screen(this, "Digest", true);

        LinearLayout outCard = Ui.card(this);
        outCard.addView(Ui.heading(this, "Digest"));
        out = Ui.output(this);
        outCard.addView(out);
        screen.addView(outCard);

        LinearLayout actionsCard = Ui.card(this);
        actionsCard.addView(Ui.heading(this, "Actions"));
        LinearLayout row1 = Ui.horizontal(this);
        row1.addView(Ui.button(this, "Load today", true, v -> load()), weighted());
        row1.addView(Ui.button(this, "History", false, v -> history()), weightedWithGap());
        actionsCard.addView(row1);
        LinearLayout row2 = Ui.horizontal(this);
        row2.addView(Ui.button(this, "Generate", false, v -> generate()), weighted());
        row2.addView(Ui.button(this, "Play audio", false, v -> playAudio()), weightedWithGap());
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rp.setMargins(0, Ui.dp(this, 8), 0, 0);
        actionsCard.addView(row2, rp);
        actionsCard.addView(Ui.button(this, "Stop audio", false, v -> stopAudio()));
        screen.addView(actionsCard);

        LinearLayout scheduleCard = Ui.card(this);
        scheduleCard.addView(Ui.heading(this, "Schedule"));
        scheduleCard.addView(Ui.label(this, "Cron time"));
        cronField = Ui.input(this, "0 7 * * *", false);
        scheduleCard.addView(cronField);
        LinearLayout row3 = Ui.horizontal(this);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p.setMargins(0, Ui.dp(this, 10), 0, 0);
        row3.addView(Ui.button(this, "Show schedule", false, v -> showSchedule()), p);
        LinearLayout.LayoutParams p2 = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p2.setMargins(Ui.dp(this, 8), Ui.dp(this, 10), 0, 0);
        row3.addView(Ui.button(this, "Enable", false, v -> setSchedule(true)), p2);
        LinearLayout.LayoutParams p3 = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p3.setMargins(Ui.dp(this, 8), Ui.dp(this, 10), 0, 0);
        row3.addView(Ui.button(this, "Disable", false, v -> setSchedule(false)), p3);
        scheduleCard.addView(row3);
        screen.addView(scheduleCard);

        showSchedule();
    }

    private LinearLayout.LayoutParams weighted() {
        return new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
    }

    private LinearLayout.LayoutParams weightedWithGap() {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        p.setMargins(Ui.dp(this, 8), 0, 0, 0);
        return p;
    }

    private String pretty(String res) {
        try {
            String p = new JSONObject(res).toString(2);
            return p.length() > 12000 ? p.substring(0, 12000) + "\n\u2026" : p;
        } catch (Exception e) {
            return res;
        }
    }

    private void load() {
        out.setText("Loading today's digest\u2026");
        Ui.async(this, () -> Api.call(this, "GET", "/api/digest", null, 30000), (res, err) -> {
            if (err != null) out.setText("Digest failed.\n" + err.getMessage());
            else {
                try {
                    JSONObject d = new JSONObject(res);
                    StringBuilder sb = new StringBuilder();
                    sb.append("Generated: ").append(d.optString("generated_at", "?")).append("\n");
                    sb.append("Model: ").append(d.optString("model_used", "?")).append("\n\n");
                    sb.append(d.optString("text", ""));
                    JSONArray sections = d.optJSONArray("sections");
                    if (sections != null && sections.length() > 0) {
                        sb.append("\n\nSections:\n").append(sections.toString(2));
                    }
                    out.setText(sb.toString());
                } catch (Exception e) {
                    out.setText(pretty(res));
                }
            }
        });
    }

    private void generate() {
        out.setText("Generating a digest. This can take minutes\u2026");
        Ui.async(this, () -> Api.call(this, "POST", "/api/digest/generate", "{}", 900000), (res, err) -> {
            if (err != null) out.setText("Generate failed.\n" + err.getMessage());
            else out.setText("Generated.\n" + pretty(res));
        });
    }

    private void history() {
        out.setText("Loading digest history\u2026");
        Ui.async(this, () -> Api.call(this, "GET", "/api/digest/history", null, 30000), (res, err) -> {
            if (err != null) out.setText("History failed.\n" + err.getMessage());
            else out.setText("Digest history:\n" + pretty(res));
        });
    }

    private void showSchedule() {
        Ui.async(this, () -> Api.call(this, "GET", "/api/digest/schedule", null, 20000), (res, err) -> {
            if (err != null) {
                out.setText("Schedule failed.\n" + err.getMessage());
                return;
            }
            try {
                JSONObject s = new JSONObject(res);
                if (s.optString("cron", "").length() > 0) cronField.setText(s.optString("cron"));
                out.setText("Digest schedule:\n" + pretty(res));
            } catch (Exception e) {
                out.setText(pretty(res));
            }
        });
    }

    private void setSchedule(boolean enabled) {
        final String cron = cronField.getText().toString().trim();
        out.setText(enabled ? "Enabling schedule\u2026" : "Disabling schedule\u2026");
        Ui.async(this, () -> {
            String body = new JSONObject().put("enabled", enabled).
                    put("cron", cron.isEmpty() ? JSONObject.NULL : cron).toString();
            return Api.call(this, "POST", "/api/digest/schedule", body, 30000);
        }, (res, err) -> {
            if (err != null) out.setText("Schedule update failed.\n" + err.getMessage());
            else out.setText("Schedule updated.\n" + pretty(res));
        });
    }

    private void playAudio() {
        stopAudio();
        out.setText("Downloading digest audio\u2026");
        Ui.async(this, () -> {
            byte[] bytes = Api.download(this, "/api/digest/audio", 120000);
            File f = new File(getCacheDir(), "digest_audio.mp3");
            try (FileOutputStream fo = new FileOutputStream(f)) {
                fo.write(bytes);
            }
            return f.getAbsolutePath() + "\n" + bytes.length + " bytes";
        }, (res, err) -> {
            if (err != null) {
                out.setText("Audio failed.\n" + err.getMessage());
                return;
            }
            String path = res.split("\n")[0];
            try {
                player = MediaPlayer.create(this, Uri.fromFile(new File(path)));
                if (player == null) {
                    out.setText("Could not play the audio file.");
                    return;
                }
                player.setOnCompletionListener(mp -> {
                    stopAudio();
                    out.setText("Audio finished.");
                });
                player.start();
                out.setText("Playing digest audio.\n" + res);
            } catch (Exception e) {
                out.setText("Play failed: " + e.getMessage());
            }
        });
    }

    private void stopAudio() {
        if (player != null) {
            try {
                if (player.isPlaying()) player.stop();
            } catch (Exception ignored) {
            }
            try {
                player.release();
            } catch (Exception ignored) {
            }
            player = null;
        }
    }

    @Override
    protected void onDestroy() {
        stopAudio();
        super.onDestroy();
    }
}
