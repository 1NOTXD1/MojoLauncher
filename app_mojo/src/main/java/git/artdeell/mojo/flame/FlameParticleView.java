package git.artdeell.mojo.flame;

import android.app.ActivityManager;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.Rect;
import android.graphics.RectF;
import android.os.SystemClock;
import android.util.AttributeSet;
import android.view.View;

import git.artdeell.mojo.R;

import java.util.Random;

/**
 * Ember background: drifting fog glows, hot embers with halos that cool as they rise,
 * twinkling sparkles and slow dust. Sprite based, no allocations while drawing,
 * ~30 FPS cap, pauses when hidden, lighter on low-RAM devices.
 */
public class FlameParticleView extends View {
    private static final long FRAME_MS = 33;
    private static final int[] COLORS = {0xFF8A2B, 0xFFC24D, 0xFF4D2E, 0xFFA040, 0xFFE9A8};
    private static final int FOG = 0, EMBER = 1, STAR = 2, DUST = 3;

    private final int total;
    private final int[] type, color;
    private final float[] x, y, vy, vx, size, phase, base;
    private final PorterDuffColorFilter[] filters = new PorterDuffColorFilter[COLORS.length];
    private final PorterDuffColorFilter white = new PorterDuffColorFilter(0xFFFFFFFF, PorterDuff.Mode.SRC_IN);
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Rect src = new Rect();
    private final RectF dst = new RectF();
    private final Random random = new Random();
    private final float density;
    private final Bitmap glow, star;
    private long last;
    private boolean running;

    public FlameParticleView(Context c) { this(c, null); }

    public FlameParticleView(Context c, AttributeSet a) {
        super(c, a);
        ActivityManager am = (ActivityManager) c.getSystemService(Context.ACTIVITY_SERVICE);
        boolean low = am != null && am.isLowRamDevice();
        density = c.getResources().getDisplayMetrics().density;
        int[] counts = low ? new int[]{2, 9, 4, 8} : new int[]{3, 22, 10, 16};
        int t = 0;
        for (int n : counts) t += n;
        total = t;
        type = new int[total]; color = new int[total];
        int k = 0;
        for (int ty = 0; ty < 4; ty++) for (int j = 0; j < counts[ty]; j++) type[k++] = ty;
        x = new float[total]; y = new float[total]; vy = new float[total]; vx = new float[total];
        size = new float[total]; phase = new float[total]; base = new float[total];
        for (int i = 0; i < COLORS.length; i++)
            filters[i] = new PorterDuffColorFilter(COLORS[i] | 0xFF000000, PorterDuff.Mode.SRC_IN);
        glow = BitmapFactory.decodeResource(c.getResources(), R.drawable.fx_glow);
        star = BitmapFactory.decodeResource(c.getResources(), R.drawable.fx_star);
        setWillNotDraw(false);
    }

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        for (int i = 0; i < total; i++) respawn(i, true);
    }

    private void respawn(int i, boolean anywhere) {
        int w = Math.max(getWidth(), 1), h = Math.max(getHeight(), 1);
        x[i] = random.nextFloat() * w;
        y[i] = anywhere ? random.nextFloat() * h : h + random.nextFloat() * 60f;
        phase[i] = random.nextFloat() * 6.28f;
        color[i] = random.nextInt(COLORS.length);
        switch (type[i]) {
            case FOG:
                vy[i] = h * (0.006f + random.nextFloat() * 0.010f);
                vx[i] = (random.nextFloat() - 0.3f) * w * 0.01f;
                size[i] = (60f + random.nextFloat() * 90f) * density;
                base[i] = 0.07f + random.nextFloat() * 0.07f;
                break;
            case EMBER:
                vy[i] = h * (0.05f + random.nextFloat() * 0.09f);
                vx[i] = (random.nextFloat() - 0.4f) * 14f * density;
                size[i] = (1.6f + random.nextFloat() * 2.6f) * density;
                base[i] = 1f;
                break;
            case STAR:
                vy[i] = h * (0.004f + random.nextFloat() * 0.008f);
                vx[i] = 0f;
                size[i] = (4f + random.nextFloat() * 7f) * density;
                base[i] = 0.5f + random.nextFloat() * 0.5f;
                break;
            default:
                vy[i] = h * (0.012f + random.nextFloat() * 0.02f);
                vx[i] = (random.nextFloat() - 0.5f) * 8f * density;
                size[i] = (0.8f + random.nextFloat() * 1.2f) * density;
                base[i] = 0.25f + random.nextFloat() * 0.3f;
        }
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
            x[i] += vx[i] * dt;
            float k = Math.max(0f, Math.min(1f, y[i] / h)); // 1 bottom -> 0 top
            switch (type[i]) {
                case FOG: {
                    paint.setColorFilter(filters[color[i]]);
                    paint.setAlpha((int) (255 * base[i] * (0.7f + 0.3f * (float) Math.sin(t * 0.5f + phase[i]))));
                    float s = size[i];
                    src.set(0, 0, glow.getWidth(), glow.getHeight());
                    dst.set(x[i] - s, y[i] - s, x[i] + s, y[i] + s);
                    canvas.drawBitmap(glow, src, dst, paint);
                    if (y[i] < -s || x[i] < -s || x[i] > getWidth() + s) respawn(i, false);
                    break;
                }
                case EMBER: {
                    // turbulent path, shrinking and cooling (white-hot -> orange -> dark) as it rises
                    float turb = (float) Math.sin(t * 1.3f + phase[i]) * 14f * density
                            + (float) Math.sin(t * 2.9f + phase[i] * 2f) * 5f * density;
                    float px = x[i] + turb;
                    float life = 1f - k;                                  // 0 at bottom, 1 at top
                    float flicker = 0.75f + 0.25f * (float) Math.sin(t * 9f + phase[i] * 3f);
                    float a = (1f - life * life) * flicker;
                    if (a < 0f) a = 0f;
                    float s = size[i] * (1.15f - 0.55f * life);
                    paint.setColorFilter(filters[color[i]]);
                    paint.setAlpha((int) (200 * a));
                    src.set(0, 0, glow.getWidth(), glow.getHeight());
                    dst.set(px - s * 4.2f, y[i] - s * 4.2f, px + s * 4.2f, y[i] + s * 4.2f);
                    canvas.drawBitmap(glow, src, dst, paint);               // halo
                    paint.setColorFilter(white);
                    paint.setAlpha((int) (255 * a * (1f - life * 0.7f)));
                    dst.set(px - s, y[i] - s, px + s, y[i] + s);
                    canvas.drawBitmap(glow, src, dst, paint);               // hot core
                    if (y[i] < -20f) respawn(i, false);
                    break;
                }
                case STAR: {
                    float tw = 0.5f + 0.5f * (float) Math.sin(t * 2.2f + phase[i]);
                    paint.setColorFilter(filters[color[i]]);
                    paint.setAlpha((int) (255 * base[i] * tw));
                    float s = size[i] * (0.55f + 0.45f * tw);
                    src.set(0, 0, star.getWidth(), star.getHeight());
                    dst.set(x[i] - s, y[i] - s, x[i] + s, y[i] + s);
                    canvas.drawBitmap(star, src, dst, paint);
                    if (y[i] < -s) respawn(i, false);
                    break;
                }
                default: {
                    paint.setColorFilter(filters[color[i]]);
                    paint.setAlpha((int) (255 * base[i] * (0.6f + 0.4f * (float) Math.sin(t * 1.1f + phase[i]))));
                    float s = size[i] * 2.2f;
                    src.set(0, 0, glow.getWidth(), glow.getHeight());
                    dst.set(x[i] - s, y[i] - s, x[i] + s, y[i] + s);
                    canvas.drawBitmap(glow, src, dst, paint);
                    if (y[i] < -s) respawn(i, false);
                }
            }
        }
        paint.setColorFilter(null);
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
