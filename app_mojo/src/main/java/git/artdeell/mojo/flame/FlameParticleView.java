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
 * Lightweight rising-ember particle background.
 * No allocations while drawing, capped at ~30 FPS, pauses when hidden,
 * and uses fewer particles on low-RAM devices.
 */
public class FlameParticleView extends View {
    private static final long FRAME_MS = 33;
    private final int count;
    private final float[] x, y, speed, size, drift, phase;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Random random = new Random();
    private long last;
    private boolean running;

    public FlameParticleView(Context c) { this(c, null); }

    public FlameParticleView(Context c, AttributeSet a) {
        super(c, a);
        ActivityManager am = (ActivityManager) c.getSystemService(Context.ACTIVITY_SERVICE);
        boolean low = am != null && am.isLowRamDevice();
        count = low ? 10 : 24;
        x = new float[count]; y = new float[count]; speed = new float[count];
        size = new float[count]; drift = new float[count]; phase = new float[count];
        setWillNotDraw(false);
    }

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        for (int i = 0; i < count; i++) respawn(i, true);
    }

    private void respawn(int i, boolean anywhere) {
        int w = Math.max(getWidth(), 1), h = Math.max(getHeight(), 1);
        x[i] = random.nextFloat() * w;
        y[i] = anywhere ? random.nextFloat() * h : h + random.nextFloat() * 40f;
        speed[i] = h * (0.05f + random.nextFloat() * 0.10f);
        size[i] = 1.5f + random.nextFloat() * 3.5f;
        drift[i] = 6f + random.nextFloat() * 18f;
        phase[i] = random.nextFloat() * 6.28f;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        long now = SystemClock.uptimeMillis();
        float dt = last == 0 ? 0.033f : Math.min((now - last) / 1000f, 0.1f);
        last = now;
        int h = getHeight();
        float t = now / 1000f;
        for (int i = 0; i < count; i++) {
            y[i] -= speed[i] * dt;
            float px = x[i] + (float) Math.sin(t + phase[i]) * drift[i];
            float k = Math.max(0f, Math.min(1f, y[i] / h)); // 1 bottom -> 0 top
            int alpha = (int) (200 * (1f - Math.abs(k - 0.35f) * 1.2f));
            if (alpha < 0) alpha = 0;
            paint.setColor(((alpha & 0xFF) << 24) | (k > 0.5f ? 0xFF8A2B : 0xFFC24D));
            canvas.drawCircle(px, y[i], size[i], paint);
            if (y[i] < -10f) respawn(i, false);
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
