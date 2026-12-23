package com.example.jarvis;

import android.app.Activity;
import android.app.Dialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

/** Shared matte black and white UI helpers. */
public final class Ui {

    public static final int BG = 0xFF070707;
    public static final int SURFACE = 0xFF121212;
    public static final int SURFACE2 = 0xFF1C1C1C;
    public static final int FIELD = 0xFF161616;
    public static final int TEXT = 0xFFFFFFFF;
    public static final int MUTED = 0xFF9A9A9A;
    public static final int FAINT = 0xFF6E6E6E;
    public static final int DIVIDER = 0xFF2A2A2A;

    private Ui() {}

    public interface Task {
        String run() throws Exception;
    }

    public interface Done {
        void done(String out, Exception err);
    }

    public interface OnPick {
        void pick(int index);
    }

    public interface OnText {
        void text(String value);
    }

    public static int dp(Context c, float v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }

    public static int sp(Context c, float v) {
        return Math.round(v * c.getResources().getDisplayMetrics().scaledDensity);
    }

    public static GradientDrawable box(Context c, int fill, int stroke, float radiusDp) {
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.RECTANGLE);
        g.setColor(fill);
        g.setCornerRadius(dp(c, radiusDp));
        if (stroke != 0) g.setStroke(Math.max(1, dp(c, 1)), stroke);
        return g;
    }

    public static LinearLayout.LayoutParams lp(int w, int h, float weight) {
        return new LinearLayout.LayoutParams(w, h, weight);
    }

    public static LinearLayout.LayoutParams lp(Context c, int w, int h, float weight,
                                              int l, int t, int r, int b) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(w, h, weight);
        p.setMargins(dp(c, l), dp(c, t), dp(c, r), dp(c, b));
        return p;
    }

    public static void pad(View v, Context c, int l, int t, int r, int b) {
        v.setPadding(dp(c, l), dp(c, t), dp(c, r), dp(c, b));
    }

    public static LinearLayout vertical(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    public static LinearLayout horizontal(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    public static TextView text(Context c, String s, float sizeSp, int color, boolean bold) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(sizeSp);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setLineSpacing(0, 1.15f);
        return t;
    }

    public static TextView title(Context c, String s) {
        return text(c, s, 20f, TEXT, true);
    }

    public static TextView heading(Context c, String s) {
        TextView t = text(c, s, 15f, TEXT, true);
        t.setPadding(0, 0, 0, dp(c, 8));
        return t;
    }

    public static TextView label(Context c, String s) {
        TextView t = text(c, s, 12f, MUTED, false);
        t.setPadding(0, dp(c, 4), 0, dp(c, 4));
        return t;
    }

    public static TextView output(Context c) {
        TextView t = text(c, "", 13f, TEXT, false);
        t.setTypeface(Typeface.MONOSPACE);
        t.setTextIsSelectable(true);
        t.setBackground(box(c, FIELD, DIVIDER, 10));
        t.setPadding(dp(c, 12), dp(c, 10), dp(c, 12), dp(c, 10));
        return t;
    }

    public static EditText input(Context c, String hint, boolean multiline) {
        EditText e = new EditText(c);
        e.setHint(hint);
        e.setHintTextColor(FAINT);
        e.setTextColor(TEXT);
        e.setTextSize(15f);
        e.setBackground(box(c, FIELD, DIVIDER, 10));
        e.setPadding(dp(c, 12), dp(c, 10), dp(c, 12), dp(c, 10));
        e.setInputType(multiline
                ? (InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES)
                : InputType.TYPE_CLASS_TEXT);
        if (multiline) {
            e.setMinLines(3);
            e.setGravity(Gravity.TOP | Gravity.START);
        } else {
            e.setSingleLine(true);
        }
        return e;
    }

    public static Button button(Context c, String text, boolean primary, View.OnClickListener click) {
        Button b = new Button(c);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextSize(14f);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setTextColor(primary ? 0xFF000000 : TEXT);
        b.setBackground(box(c, primary ? 0xFFFFFFFF : SURFACE2, primary ? 0 : DIVIDER, 10));
        b.setPadding(dp(c, 14), dp(c, 10), dp(c, 14), dp(c, 10));
        b.setMinHeight(dp(c, 44));
        b.setMinimumHeight(dp(c, 44));
        b.setElevation(0);
        b.setStateListAnimator(null);
        b.setOnClickListener(click);
        return b;
    }

    public static Button smallButton(Context c, String text, View.OnClickListener click) {
        Button b = button(c, text, false, click);
        b.setTextSize(12.5f);
        b.setPadding(dp(c, 10), dp(c, 6), dp(c, 10), dp(c, 6));
        b.setMinHeight(dp(c, 36));
        b.setMinimumHeight(dp(c, 36));
        return b;
    }

    public static View divider(Context c) {
        View v = new View(c);
        v.setBackgroundColor(DIVIDER);
        v.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, dp(c, 1))));
        return v;
    }

    public static LinearLayout card(Context c) {
        LinearLayout card = vertical(c);
        card.setBackground(box(c, SURFACE, DIVIDER, 14));
        card.setPadding(dp(c, 14), dp(c, 14), dp(c, 14), dp(c, 14));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p.setMargins(0, 0, 0, dp(c, 12));
        card.setLayoutParams(p);
        return card;
    }

    public static LinearLayout toolbar(Activity a, String titleText, boolean back, String rightText, Runnable rightAction) {
        LinearLayout bar = horizontal(a);
        bar.setBackgroundColor(BG);
        bar.setPadding(dp(a, 10), dp(a, 8), dp(a, 10), dp(a, 8));
        bar.setMinimumHeight(dp(a, 56));
        if (back) {
            TextView b = text(a, "\u2190", 24f, TEXT, false);
            b.setPadding(dp(a, 8), dp(a, 4), dp(a, 12), dp(a, 4));
            b.setOnClickListener(v -> a.finish());
            bar.addView(b, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }
        TextView t = title(a, titleText);
        t.setSingleLine(true);
        bar.addView(t, lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        if (rightText != null && rightAction != null) {
            TextView r = text(a, rightText, 14f, TEXT, true);
            r.setPadding(dp(a, 12), dp(a, 8), dp(a, 8), dp(a, 8));
            r.setOnClickListener(v -> rightAction.run());
            bar.addView(r, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }
        return bar;
    }

    /** Builds a black screen with a toolbar and a scrollable content column. */
    public static LinearLayout screen(Activity a, String titleText, boolean back) {
        a.getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(BG));
        LinearLayout root = vertical(a);
        root.setBackgroundColor(BG);
        root.addView(toolbar(a, titleText, back, null, null));
        root.addView(divider(a));
        ScrollView scroll = new ScrollView(a);
        scroll.setFillViewport(true);
        LinearLayout content = vertical(a);
        content.setPadding(dp(a, 16), dp(a, 14), dp(a, 16), dp(a, 28));
        scroll.addView(content, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        a.setContentView(root);
        return content;
    }

    public static void showError(Activity a, Exception e) {
        String msg = e == null ? "Unknown error" : String.valueOf(e.getMessage());
        toast(a, msg);
    }

    public static void setOutput(TextView out, String s) {
        out.setText(s == null ? "" : s);
    }

    public static void async(Activity a, Task t, Done d) {
        new Thread(() -> {
            String out = null;
            Exception err = null;
            try {
                out = t.run();
            } catch (Exception e) {
                err = e;
            }
            final String fo = out;
            final Exception fe = err;
            a.runOnUiThread(() -> {
                if (a.isFinishing() || a.isDestroyed()) return;
                d.done(fo, fe);
            });
        }).start();
    }

    public static void toast(Activity a, String msg) {
        if (a == null || a.isFinishing()) return;
        Toast.makeText(a, msg, Toast.LENGTH_SHORT).show();
    }

    public static void copy(Activity a, String label, String text) {
        ClipboardManager cm = (ClipboardManager) a.getSystemService(Context.CLIPBOARD_SERVICE);
        if (cm != null) {
            cm.setPrimaryClip(ClipData.newPlainText(label, text));
            toast(a, "Copied");
        }
    }

    private static Dialog baseDialog(Activity a) {
        Dialog d = new Dialog(a);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        if (d.getWindow() != null) {
            d.getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(BG));
        }
        return d;
    }

    private static void sizeDialog(Dialog d) {
        if (d.getWindow() != null) {
            Window w = d.getWindow();
            w.setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.WRAP_CONTENT);
            w.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(BG));
        }
    }

    public static void alert(Activity a, String titleText, String message) {
        Dialog d = baseDialog(a);
        LinearLayout root = vertical(a);
        root.setBackground(box(a, SURFACE, DIVIDER, 16));
        root.setPadding(dp(a, 18), dp(a, 16), dp(a, 18), dp(a, 16));
        root.addView(heading(a, titleText));
        TextView m = text(a, message, 14f, TEXT, false);
        m.setTextIsSelectable(true);
        root.addView(m);
        LinearLayout row = horizontal(a);
        row.setGravity(Gravity.END);
        Button ok = button(a, "OK", true, v -> d.dismiss());
        row.addView(ok);
        root.addView(row, lp(a, ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0f, 0, 14, 0, 0));
        d.setContentView(root);
        sizeDialog(d);
        d.show();
    }

    public static void confirm(Activity a, String titleText, String message, Runnable yes) {
        Dialog d = baseDialog(a);
        LinearLayout root = vertical(a);
        root.setBackground(box(a, SURFACE, DIVIDER, 16));
        root.setPadding(dp(a, 18), dp(a, 16), dp(a, 18), dp(a, 16));
        root.addView(heading(a, titleText));
        root.addView(text(a, message, 14f, TEXT, false));
        LinearLayout row = horizontal(a);
        row.setGravity(Gravity.END);
        row.addView(smallButton(a, "Cancel", v -> d.dismiss()));
        Button ok = button(a, "Confirm", true, v -> {
            d.dismiss();
            yes.run();
        });
        LinearLayout.LayoutParams okp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        okp.setMargins(dp(a, 10), 0, 0, 0);
        row.addView(ok, okp);
        root.addView(row, lp(a, ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0f, 0, 16, 0, 0));
        d.setContentView(root);
        sizeDialog(d);
        d.show();
    }

    public static void prompt(Activity a, String titleText, String hint, String initial,
                              boolean multiline, boolean password, OnText cb) {
        Dialog d = baseDialog(a);
        LinearLayout root = vertical(a);
        root.setBackground(box(a, SURFACE, DIVIDER, 16));
        root.setPadding(dp(a, 18), dp(a, 16), dp(a, 18), dp(a, 16));
        root.addView(heading(a, titleText));
        EditText e = input(a, hint, multiline);
        if (password) {
            e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        }
        if (initial != null) {
            e.setText(initial);
            e.setSelection(e.getText().length());
        }
        root.addView(e);
        LinearLayout row = horizontal(a);
        row.setGravity(Gravity.END);
        row.addView(smallButton(a, "Cancel", v -> d.dismiss()));
        Button ok = button(a, "Save", true, v -> {
            String value = e.getText().toString();
            d.dismiss();
            cb.text(value);
        });
        LinearLayout.LayoutParams okp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        okp.setMargins(dp(a, 10), 0, 0, 0);
        row.addView(ok, okp);
        root.addView(row, lp(a, ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0f, 0, 14, 0, 0));
        d.setContentView(root);
        sizeDialog(d);
        d.show();
    }

    public static void menu(Activity a, String titleText, String[] items, OnPick pick) {
        Dialog d = baseDialog(a);
        LinearLayout root = vertical(a);
        root.setBackground(box(a, SURFACE, DIVIDER, 16));
        root.setPadding(dp(a, 6), dp(a, 12), dp(a, 6), dp(a, 12));
        TextView t = heading(a, titleText);
        t.setPadding(dp(a, 12), 0, dp(a, 12), dp(a, 8));
        root.addView(t);
        ScrollView scroll = new ScrollView(a);
        LinearLayout list = vertical(a);
        for (int i = 0; i < items.length; i++) {
            final int idx = i;
            TextView row = text(a, items[i], 16f, TEXT, false);
            row.setPadding(dp(a, 14), dp(a, 14), dp(a, 14), dp(a, 14));
            row.setOnClickListener(v -> {
                d.dismiss();
                pick.pick(idx);
            });
            list.addView(row);
            if (i < items.length - 1) list.addView(divider(a));
        }
        scroll.addView(list);
        root.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        d.setContentView(root);
        sizeDialog(d);
        d.show();
    }
}
