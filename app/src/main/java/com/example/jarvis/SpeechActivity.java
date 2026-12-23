package com.example.jarvis;

import android.app.Activity;
import android.content.Intent;
import android.database.Cursor;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Bundle;
import android.provider.OpenableColumns;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;

/** Server speech: health, transcribe an audio file, and text to speech playback. */
public class SpeechActivity extends Activity {

    private static final int REQ_AUDIO = 301;

    private TextView fileLabel;
    private EditText speakField;
    private TextView out;
    private byte[] audioBytes;
    private String audioName = "";
    private MediaPlayer player;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        LinearLayout screen = Ui.screen(this, "Speech", true);

        LinearLayout healthCard = Ui.card(this);
        healthCard.addView(Ui.heading(this, "Speech services"));
        LinearLayout row = Ui.horizontal(this);
        row.addView(Ui.button(this, "Speech health", false, v -> get("Speech health", "/v1/speech/health")), weighted());
        LinearLayout.LayoutParams p = weighted();
        p.setMargins(Ui.dp(this, 8), 0, 0, 0);
        row.addView(Ui.button(this, "Voice output health", false, v -> get("Voice output health", "/v1/speech/tts/health")), p);
        healthCard.addView(row);
        healthCard.addView(Ui.text(this, "Voice input in the chat uses the tablet's speech recognizer. These controls use the server's speech models.", 12.5f, Ui.MUTED, false));
        screen.addView(healthCard);

        LinearLayout transcribeCard = Ui.card(this);
        transcribeCard.addView(Ui.heading(this, "Transcribe an audio file"));
        fileLabel = Ui.text(this, "No audio file chosen", 13f, Ui.TEXT, false);
        fileLabel.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 8));
        transcribeCard.addView(fileLabel);
        LinearLayout trow = Ui.horizontal(this);
        trow.addView(Ui.button(this, "Choose audio", false, v -> chooseAudio()));
        LinearLayout.LayoutParams p2 = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p2.setMargins(Ui.dp(this, 8), 0, 0, 0);
        trow.addView(Ui.button(this, "Transcribe", false, v -> transcribe()), p2);
        transcribeCard.addView(trow);
        screen.addView(transcribeCard);

        LinearLayout ttsCard = Ui.card(this);
        ttsCard.addView(Ui.heading(this, "Speak text (server voice)"));
        speakField = Ui.input(this, "Text to speak", true);
        ttsCard.addView(speakField);
        LinearLayout srow = Ui.horizontal(this);
        LinearLayout.LayoutParams p3 = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p3.setMargins(0, Ui.dp(this, 10), 0, 0);
        srow.addView(Ui.button(this, "Speak", true, v -> speak()), p3);
        LinearLayout.LayoutParams p4 = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p4.setMargins(Ui.dp(this, 8), Ui.dp(this, 10), 0, 0);
        srow.addView(Ui.button(this, "Stop audio", false, v -> stopAudio()), p4);
        ttsCard.addView(srow);
        screen.addView(ttsCard);

        LinearLayout outCard = Ui.card(this);
        outCard.addView(Ui.heading(this, "Result"));
        out = Ui.output(this);
        outCard.addView(out);
        screen.addView(outCard);

        get("Speech health", "/v1/speech/health");
    }

    private LinearLayout.LayoutParams weighted() {
        return new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
    }

    private String pretty(String res) {
        try {
            String p = new JSONObject(res).toString(2);
            return p.length() > 8000 ? p.substring(0, 8000) + "\n\u2026" : p;
        } catch (Exception e) {
            return res;
        }
    }

    private void get(String label, String path) {
        out.setText("Loading " + label + "\u2026");
        Ui.async(this, () -> Api.call(this, "GET", path, null), (res, err) -> {
            out.setText(err != null ? label + " failed.\n" + err.getMessage() : label + ":\n" + pretty(res));
        });
    }

    private void chooseAudio() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("audio/*");
        try {
            startActivityForResult(i, REQ_AUDIO);
        } catch (Exception e) {
            Ui.toast(this, "No file picker found.");
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_AUDIO && resultCode == RESULT_OK && data != null && data.getData() != null) {
            Uri uri = data.getData();
            try {
                audioName = displayName(uri);
                if (audioName == null || audioName.isEmpty()) audioName = "audio.wav";
                try (InputStream is = getContentResolver().openInputStream(uri)) {
                    ByteArrayOutputStream bo = new ByteArrayOutputStream();
                    byte[] buf = new byte[8192];
                    int n;
                    while (is != null && (n = is.read(buf)) != -1) bo.write(buf, 0, n);
                    audioBytes = bo.toByteArray();
                }
                fileLabel.setText(audioName + "  \u00b7  " + audioBytes.length + " bytes");
            } catch (Exception e) {
                audioBytes = null;
                fileLabel.setText("Could not read audio: " + e.getMessage());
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

    private void transcribe() {
        if (audioBytes == null || audioBytes.length == 0) {
            Ui.toast(this, "Choose an audio file first.");
            return;
        }
        out.setText("Transcribing\u2026");
        final byte[] bytes = audioBytes;
        final String name = audioName;
        Ui.async(this, () -> Api.upload(this, "/v1/speech/transcribe", "file", name, bytes, null, 300000), (res, err) -> {
            if (err != null) out.setText("Transcribe failed.\n" + err.getMessage());
            else out.setText("Transcription:\n" + pretty(res));
        });
    }

    private void speak() {
        final String text = speakField.getText().toString().trim();
        if (text.isEmpty()) {
            Ui.toast(this, "Enter text to speak.");
            return;
        }
        stopAudio();
        out.setText("Creating voice audio. This can take a while on the tablet\u2026");
        Ui.async(this, () -> {
            String body = new JSONObject().put("text", text).toString();
            byte[] bytes = Api.postForBytes(this, "/v1/speech/synthesize", body, 300000);
            File f = new File(getCacheDir(), "sevz_tts.wav");
            try (FileOutputStream fo = new FileOutputStream(f)) {
                fo.write(bytes);
            }
            return f.getAbsolutePath() + "\n" + bytes.length + " bytes";
        }, (res, err) -> {
            if (err != null) {
                out.setText("Speak failed.\n" + err.getMessage());
                return;
            }
            String path = res.split("\n")[0];
            try {
                player = MediaPlayer.create(this, Uri.fromFile(new File(path)));
                if (player == null) {
                    out.setText("Could not play the audio.");
                    return;
                }
                player.setOnCompletionListener(mp -> {
                    stopAudio();
                    out.setText("Audio finished.");
                });
                player.start();
                out.setText("Playing voice audio.\n" + res);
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
