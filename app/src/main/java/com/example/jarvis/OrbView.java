package com.example.jarvis;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.view.Choreographer;
import android.view.View;

/**
 * Glowing colour orb for the chat screen. Still and calm when idle.
 * Pulses, drifts, and swirls while the assistant is talking.
 * Drawn in code with a few circles. No image files and no per-frame allocation.
 */
public class OrbView extends View implements Choreographer.FrameCallback {

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float[] hsv = new float[3];

    private boolean talking = false;
    private boolean running = false;
    private long lastFrameNs = 0L;
    private float time = 0f;
    private float energy = 0f;

    private float cx;
    private float cy;
    private float baseR;

    public OrbView(Context c) {
        super(c);
        init();
    }

    public OrbView(Context c, AttributeSet attrs) {
        super(c, attrs);
        init();
    }

    public OrbView(Context c, AttributeSet attrs, int defStyle) {
        super(c, attrs, defStyle);
        init();
    }

    private void init() {
        setWillNotDraw(false);
    }

    /** True while the app is talking (streaming a reply or playing speech). */
    public void setTalking(boolean on) {
        if (talking == on) return;
        talking = on;
        if (on) {
            updateRunning();
        } else if (running) {
            // Keep the loop alive briefly so the orb eases back to calm.
            invalidate();
        }
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        cx = w / 2f;
        cy = h / 2f;
        baseR = Math.min(w * 0.16f, h * 0.17f);
        if (baseR < 1f) baseR = 1f;
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        updateRunning();
    }

    @Override
    protected void onDetachedFromWindow() {
        stopLoop();
        super.onDetachedFromWindow();
    }

    @Override
    protected void onVisibilityChanged(View changedView, int visibility) {
        super.onVisibilityChanged(changedView, visibility);
        updateRunning();
    }

    @Override
    protected void onWindowVisibilityChanged(int visibility) {
        super.onWindowVisibilityChanged(visibility);
        updateRunning();
    }

    private void updateRunning() {
        boolean visible = isAttachedToWindow()
                && getVisibility() == VISIBLE
                && getWindowVisibility() == VISIBLE;
        if (visible && (talking || energy > 0.004f)) {
            startLoop();
        } else {
            stopLoop();
        }
    }

    private void startLoop() {
        if (running) return;
        running = true;
        lastFrameNs = 0L;
        Choreographer.getInstance().postFrameCallback(this);
    }

    private void stopLoop() {
        if (!running) return;
        running = false;
        Choreographer.getInstance().removeFrameCallback(this);
    }

    @Override
    public void doFrame(long frameTimeNanos) {
        if (!running) return;
        if (lastFrameNs == 0L) lastFrameNs = frameTimeNanos;
        float dt = (frameTimeNanos - lastFrameNs) / 1_000_000_000f;
        lastFrameNs = frameTimeNanos;
        if (dt <= 0f) dt = 0.016f;
        if (dt > 0.06f) dt = 0.06f;

        float target = talking ? 1f : 0f;
        float k = 1f - (float) Math.exp(-dt * (talking ? 6.0f : 3.2f));
        energy += (target - energy) * k;
        time += dt * (0.5f + 2.2f * energy);

        if (!talking && energy < 0.004f) {
            energy = 0f;
            running = false;
            invalidate();
            return;
        }
        invalidate();
        Choreographer.getInstance().postFrameCallback(this);
    }

    private static int withAlpha(int color, int alpha) {
        int a = alpha < 0 ? 0 : (alpha > 255 ? 255 : alpha);
        return (a << 24) | (color & 0x00FFFFFF);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        canvas.drawColor(Ui.BG);
        if (baseR <= 0f) return;

        float e = energy;
        float idleBreath = 0.012f * (float) Math.sin(time * 1.3f);
        float activePulse = e * (0.085f * (float) Math.sin(time * 6.4f)
                + 0.035f * (float) Math.sin(time * 10.7f + 1.3f));
        float radius = baseR * (1f + idleBreath + activePulse);

        float ox = cx + e * baseR * 0.62f * (float) Math.sin(time * 1.7f);
        float oy = cy + e * baseR * 0.42f * (float) Math.sin(time * 2.3f + 0.8f);

        // Android hue is in degrees (0..360). Keep it in the blue-violet range.
        float hue = 212f + 38f * (float) Math.sin(time * 0.45f)
                + 24f * e * (float) Math.sin(time * 1.9f);
        hsv[0] = hue;
        hsv[1] = 0.72f + 0.16f * e;
        hsv[2] = 0.96f;
        int color = Color.HSVToColor(hsv);
        int cr = Color.red(color);
        int cg = Color.green(color);
        int cb = Color.blue(color);

        paint.setStyle(Paint.Style.FILL);

        // Soft glow: layered translucent circles, outer to inner.
        float glowR = radius * (2.6f + 0.55f * e + 0.10f * (float) Math.sin(time * 4.1f));
        final int layers = 7;
        for (int i = 0; i < layers; i++) {
            float f = i / (float) (layers - 1);
            float r = glowR * (1f - 0.72f * f);
            int alpha = (int) (5f + e * 9f + f * (10f + e * 20f));
            paint.setColor(((alpha & 0xFF) << 24) | (cr << 16) | (cg << 8) | cb);
            canvas.drawCircle(ox, oy, r, paint);
        }

        // Swirling satellites while talking.
        if (e > 0.01f) {
            hsv[0] = hue;
            hsv[1] = 0.45f;
            hsv[2] = 1f;
            int bright = Color.HSVToColor(hsv);
            for (int i = 0; i < 3; i++) {
                float angle = time * (1.7f + i * 0.35f) + i * 2.094f;
                float orbit = radius * (1.25f + 0.28f * i) * (0.55f + 0.45f * e);
                float sx = ox + (float) Math.cos(angle) * orbit;
                float sy = oy + (float) Math.sin(angle) * orbit * 0.62f;
                float dotR = radius * (0.07f + 0.025f * i) * e;
                paint.setColor(withAlpha(bright, (int) (70f * e)));
                canvas.drawCircle(sx, sy, dotR * 2.6f, paint);
                paint.setColor(withAlpha(bright, (int) (215f * e)));
                canvas.drawCircle(sx, sy, dotR, paint);
            }
        }

        // Core orb with a soft inner light.
        paint.setColor(withAlpha(color, 240));
        canvas.drawCircle(ox, oy, radius, paint);
        hsv[0] = hue + 18f;
        hsv[1] = 0.42f;
        hsv[2] = 1f;
        int brightCore = Color.HSVToColor(hsv);
        paint.setColor(withAlpha(brightCore, 155));
        canvas.drawCircle(ox - radius * 0.16f, oy - radius * 0.18f, radius * 0.62f, paint);
        paint.setColor(withAlpha(0xFFFFFFFF, 95));
        canvas.drawCircle(ox - radius * 0.30f, oy - radius * 0.32f, radius * 0.15f, paint);
    }
}
