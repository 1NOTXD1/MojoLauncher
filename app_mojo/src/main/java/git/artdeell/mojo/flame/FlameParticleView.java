package git.artdeell.mojo.flame;

import android.app.ActivityManager;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.SystemClock;
import android.util.AttributeSet;
import android.view.View;

import java.util.Random;

/**
 * Ember background: soft glowing orbs + rising sparks with short trails.
 * No allocations while drawing, capped at ~30 FPS, pauses when hidden, fewer particles on low-RAM devices.
 */
public class FlameParticleView extends View {
    private static final long FRAME_MS = 33;
    private static final int[] COLORS = {0xFF8A2B, 0xFFC24D, 0xFF4D2E, 0xFFA040};
    private final int orbs, sparks, total;
    private final float[] x, y, vy, size, drift, phase;
    private final int[] color;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Random random = new Random();
    private final float density;
    private long last;
    private boolean running;

    public FlameParticleView(Context c) { this(c, null); }

    public FlameParticleView(Context c, AttributeSet a) {
        super(c, a);
        ActivityManager am = (ActivityManager) c.getSystemService(Context.ACTIVITY_SERVICE);
        boolean low = am != null && am.isLowRamDevice();
        density = c.getResources().getDisplayMetrics().density;
        orbs = low ? 3 : 6;
        sparks = low ? 10 : 28;
        total = orbs + sparks;
        x = new float[total]; y = new float[total]; vy = new float[total];
        size = new float[total]; drift = new float[total]; phase = new float[total];
        color = new int[total];
        paint.setStrokeCap(Paint.Cap.ROUND);
        setWillNotDraw(false);
    }

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        for (int i = 0; i < total; i++) respawn(i, true);
    }

    private void respawn(int i, boolean anywhere) {
        int w = Math.max(getWidth(), 1), h = Math.max(getHeight(), 1);
        boolean orb = i < orbs;
        x[i] = random.nextFloat() * w;
        y[i] = anywhere ? random.nextFloat() * h : h + random.nextFloat() * 60f;
        if (orb) {
            vy[i] = h * (0.012f + random.nextFloat() * 0.02f);
            size[i] = (28f + random.nextFloat() * 50f) * density;
            drift[i] = 20f * density;
        } else {
            vy[i] = h * (0.07f + random.nextFloat() * 0.14f);
            size[i] = (1.1f + random.nextFloat() * 2.2f) * density;
            drift[i] = (5f + random.nextFloat() * 16f) * density;
        }
        phase[i] = random.nextFloat() * 6.28f;
        color[i] = COLORS[random.nextInt(COLORS.length)];
    }

    @Override
    protected void onDraw(Canvas canvas) {
        long now = SystemClock.uptimeMillis();
        float dt = last == 0 ? 0.033f : Math.min((now - last) / 1000f, 0.1f);
        last = now;
        int h = Math.max(getHeight(), 1);
        float t = now / 1000f;
        for (int i = 0; i < total; i++) {
            y[i] -= vy[i] * dt;
            float k = Math.max(0f, Math.min(1f, y[i] / h)); // 1 bottom -> 0 top
            float px = x[i] + (float) Math.sin(t * (i < orbs ? 0.4f : 1f) + phase[i]) * drift[i];
            if (i < orbs) {
                int a = (int) (26 * (0.6f + 0.4f * (float) Math.sin(t * 0.8f + phase[i])));
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(((a & 0xFF) << 24) | (color[i] & 0xFFFFFF));
                canvas.drawCircle(px, y[i], size[i], paint);
                if (y[i] < -size[i]) respawn(i, false);
            } else {
                int a = (int) (230 * (1f - Math.abs(k - 0.4f) * 1.3f));
                if (a < 0) a = 0;
                int col = ((a & 0xFF) << 24) | (color[i] & 0xFFFFFF);
                paint.setColor(col);
                paint.setStyle(Paint.Style.FILL);
                canvas.drawCircle(px, y[i], size[i], paint);
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(size[i] * 0.9f);
                paint.setColor(((a / 3 & 0xFF) << 24) | (color[i] & 0xFFFFFF));
                canvas.drawLine(px, y[i], px - drift[i] * 0.05f, y[i] + size[i] * 7f, paint);
                if (y[i] < -20f) respawn(i, false);
            }
        }
        if (running) postInvalidateDelayed(FRAME_MS);
    }

    private void start() {
        if (running) return;
        running = true;
        last = 0;
        postInvalidateDelayed(FRAME_MS);
    }

    private void stop() { running = false; }

    @Override protected void onAttachedToWindow() { super.onAttachedToWindow(); start(); }
    @Override protected void onDetachedFromWindow() { stop(); super.onDetachedFromWindow(); }

    @Override
    protected void onVisibilityChanged(View v, int visibility) {
        super.onVisibilityChanged(v, visibility);
        if (visibility == VISIBLE && isAttachedToWindow()) start(); else stop();
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus && isAttachedToWindow()) start(); else stop();
    }
}
