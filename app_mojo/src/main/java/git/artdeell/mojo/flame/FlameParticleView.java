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
 * Ember background built from small custom sprites: soft glow orbs, twinkling stars,
 * tiny rising flames and sparks with trails. No allocations while drawing, ~30 FPS cap,
 * pauses when hidden, fewer particles on low-RAM devices.
 */
public class FlameParticleView extends View {
    private static final long FRAME_MS = 33;
    private static final int[] COLORS = {0xFF8A2B, 0xFFC24D, 0xFF4D2E, 0xFFA040, 0xFFE9A8};
    private static final int ORB = 0, STAR = 1, FLAME = 2, SPARK = 3;

    private final int total;
    private final int[] type;
    private final float[] x, y, vy, size, drift, phase, base;
    private final int[] color;
    private final PorterDuffColorFilter[] filters = new PorterDuffColorFilter[COLORS.length];
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Rect src = new Rect();
    private final RectF dst = new RectF();
    private final Random random = new Random();
    private final float density;
    private final Bitmap glow, star, flame;
    private long last;
    private boolean running;

    public FlameParticleView(Context c) { this(c, null); }

    public FlameParticleView(Context c, AttributeSet a) {
        super(c, a);
        ActivityManager am = (ActivityManager) c.getSystemService(Context.ACTIVITY_SERVICE);
        boolean low = am != null && am.isLowRamDevice();
        density = c.getResources().getDisplayMetrics().density;
        int[] counts = low ? new int[]{2, 5, 3, 7} : new int[]{5, 12, 8, 18};
        int t = 0;
        for (int n : counts) t += n;
        total = t;
        type = new int[total];
        int k = 0;
        for (int ty = 0; ty < 4; ty++) for (int j = 0; j < counts[ty]; j++) type[k++] = ty;
        x = new float[total]; y = new float[total]; vy = new float[total];
        size = new float[total]; drift = new float[total]; phase = new float[total]; base = new float[total];
        color = new int[total];
        for (int i = 0; i < COLORS.length; i++)
            filters[i] = new PorterDuffColorFilter(COLORS[i] | 0xFF000000, PorterDuff.Mode.SRC_IN);
        glow = BitmapFactory.decodeResource(c.getResources(), R.drawable.fx_glow);
        star = BitmapFactory.decodeResource(c.getResources(), R.drawable.fx_star);
        flame = BitmapFactory.decodeResource(c.getResources(), R.drawable.fx_flame);
        line.setStrokeCap(Paint.Cap.ROUND);
        line.setStyle(Paint.Style.STROKE);
        setWillNotDraw(false);
    }

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        for (int i = 0; i < total; i++) respawn(i, true);
    }

    private void respawn(int i, boolean anywhere) {
        int w = Math.max(getWidth(), 1), h = Math.max(getHeight(), 1);
        x[i] = random.nextFloat() * w;
        y[i] = anywhere ? random.nextFloat() * h : h + random.nextFloat() * 80f;
        phase[i] = random.nextFloat() * 6.28f;
        color[i] = random.nextInt(COLORS.length);
        switch (type[i]) {
            case ORB:
                vy[i] = h * (0.010f + random.nextFloat() * 0.016f);
                size[i] = (34f + random.nextFloat() * 60f) * density;
                drift[i] = 24f * density; base[i] = 0.10f + random.nextFloat() * 0.12f;
                break;
            case STAR:
                vy[i] = h * (0.004f + random.nextFloat() * 0.01f);
                size[i] = (4f + random.nextFloat() * 8f) * density;
                drift[i] = 6f * density; base[i] = 0.5f + random.nextFloat() * 0.5f;
                break;
            case FLAME:
                vy[i] = h * (0.05f + random.nextFloat() * 0.07f);
                size[i] = (6f + random.nextFloat() * 8f) * density;
                drift[i] = (8f + random.nextFloat() * 14f) * density; base[i] = 1f;
                break;
            default:
                vy[i] = h * (0.08f + random.nextFloat() * 0.14f);
                size[i] = (1f + random.nextFloat() * 2f) * density;
                drift[i] = (5f + random.nextFloat() * 14f) * density; base[i] = 1f;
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
            float k = Math.max(0f, Math.min(1f, y[i] / h)); // 1 bottom -> 0 top
            float sway = (float) Math.sin(t * (type[i] == ORB ? 0.35f : 0.9f) + phase[i]) * drift[i];
            float px = x[i] + sway;
            int col = COLORS[color[i]] & 0xFFFFFF;
            switch (type[i]) {
                case ORB: {
                    paint.setColorFilter(filters[color[i]]);
                    paint.setAlpha((int) (255 * base[i] * (0.7f + 0.3f * (float) Math.sin(t * 0.7f + phase[i]))));
                    src.set(0, 0, glow.getWidth(), glow.getHeight());
                    dst.set(px - size[i], y[i] - size[i], px + size[i], y[i] + size[i]);
                    canvas.drawBitmap(glow, src, dst, paint);
                    if (y[i] < -size[i]) respawn(i, false);
                    break;
                }
                case STAR: {
                    float tw = 0.5f + 0.5f * (float) Math.sin(t * 2.2f + phase[i]);
                    paint.setColorFilter(filters[color[i]]);
                    paint.setAlpha((int) (255 * base[i] * tw));
                    float s = size[i] * (0.6f + 0.4f * tw);
                    src.set(0, 0, star.getWidth(), star.getHeight());
                    dst.set(px - s, y[i] - s, px + s, y[i] + s);
                    canvas.drawBitmap(star, src, dst, paint);
                    if (y[i] < -s) respawn(i, false);
                    break;
                }
                case FLAME: {
                    float fade = 1f - Math.abs(k - 0.45f) * 1.5f;
                    if (fade < 0f) fade = 0f;
                    paint.setColorFilter(filters[color[i]]);
                    paint.setAlpha((int) (235 * fade));
                    float hh = size[i], ww = size[i] * 0.75f;
                    float rot = (float) Math.sin(t * 1.4f + phase[i]) * 14f;
                    canvas.save();
                    canvas.rotate(rot, px, y[i]);
                    src.set(0, 0, flame.getWidth(), flame.getHeight());
                    dst.set(px - ww, y[i] - hh, px + ww, y[i] + hh);
                    canvas.drawBitmap(flame, src, dst, paint);
                    canvas.restore();
                    if (y[i] < -hh) respawn(i, false);
                    break;
                }
                default: {
                    int a = (int) (230 * (1f - Math.abs(k - 0.4f) * 1.3f));
                    if (a < 0) a = 0;
                    paint.setColorFilter(null);
                    paint.setStyle(Paint.Style.FILL);
                    paint.setColor(((a & 0xFF) << 24) | col);
                    canvas.drawCircle(px, y[i], size[i], paint);
                    line.setStrokeWidth(size[i] * 0.9f);
                    line.setColor(((a / 3 & 0xFF) << 24) | col);
                    canvas.drawLine(px, y[i], px - drift[i] * 0.05f, y[i] + size[i] * 7f, line);
                    if (y[i] < -20f) respawn(i, false);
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
