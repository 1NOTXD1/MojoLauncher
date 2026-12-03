package git.artdeell.mojo.flame;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.os.SystemClock;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;

import androidx.core.content.res.ResourcesCompat;

import git.artdeell.mojo.R;

/**
 * Short cinematic shown while the game starts: letterbox bars, a flame logo that ignites with
 * shock rings and an ember burst, the FLAME wordmark revealing, a typed status line and a
 * shimmering progress bar. Drawn on a Canvas, no extra libraries.
 */
public class FlameLaunchOverlay extends View {
    private static final long MAX_MS = 7000;
    private static final int BURST = 44;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint ring = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Rect src = new Rect();
    private final RectF dst = new RectF();
    private final Bitmap flame, wordmark, glow, star;
    private final PorterDuffColorFilter orange = new PorterDuffColorFilter(0xFFFF8A2B, PorterDuff.Mode.SRC_IN);
    private final PorterDuffColorFilter gold = new PorterDuffColorFilter(0xFFFFC24D, PorterDuff.Mode.SRC_IN);
    private final float[] ang = new float[BURST], spd = new float[BURST], sz = new float[BURST];
    private final float density;
    private long startTime;
    private boolean active;
    private String line = "";

    public FlameLaunchOverlay(Context c) { this(c, null); }

    public FlameLaunchOverlay(Context c, AttributeSet a) {
        super(c, a);
        density = c.getResources().getDisplayMetrics().density;
        flame = BitmapFactory.decodeResource(c.getResources(), R.drawable.fl_flame_big);
        wordmark = BitmapFactory.decodeResource(c.getResources(), R.drawable.fl_wordmark_text);
        glow = BitmapFactory.decodeResource(c.getResources(), R.drawable.fx_glow);
        star = BitmapFactory.decodeResource(c.getResources(), R.drawable.fx_star);
        ring.setStyle(Paint.Style.STROKE);
        text.setColor(0xFFB8B8C6);
        text.setTextSize(11f * density);
        try { text.setTypeface(ResourcesCompat.getFont(c, R.font.dejavu_mono_bold)); } catch (Exception ignored) { }
        java.util.Random r = new java.util.Random(5);
        for (int i = 0; i < BURST; i++) {
            ang[i] = r.nextFloat() * 6.2832f;
            spd[i] = 0.12f + r.nextFloat() * 0.5f;
            sz[i] = (3f + r.nextFloat() * 7f) * density;
        }
        setClickable(true);
        setVisibility(GONE);
    }

    public boolean isShowing() { return active; }

    public void start(String versionLabel) {
        line = getResources().getString(R.string.flame_launching, versionLabel == null ? "Minecraft" : versionLabel);
        startTime = SystemClock.uptimeMillis();
        active = true;
        setAlpha(0f);
        setVisibility(VISIBLE);
        animate().alpha(1f).setDuration(260).start();
        postInvalidateOnAnimation();
    }

    public void stop() {
        if (!active) return;
        active = false;
        animate().alpha(0f).setDuration(320).withEndAction(() -> setVisibility(GONE)).start();
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) { return true; }

    private static float clamp(float v) { return v < 0f ? 0f : (v > 1f ? 1f : v); }
    private static float easeOut(float v) { v = clamp(v); return 1f - (1f - v) * (1f - v) * (1f - v); }
    private static float easeBack(float v) {
        v = clamp(v);
        float c1 = 1.70158f, c3 = c1 + 1f, p = v - 1f;
        return 1f + c3 * p * p * p + c1 * p * p;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        long t = SystemClock.uptimeMillis() - startTime;
        int w = getWidth(), h = getHeight();
        canvas.drawColor(0xF2090A0D);

        float cx = w / 2f, cy = h * 0.40f;
        float pulse = 0.5f + 0.5f * (float) Math.sin(t / 380f);

        // ambient glow
        paint.setShader(new RadialGradient(cx, cy, Math.max(w, h) * 0.55f,
                (int) (clamp(t / 700f) * 90) << 24 | 0xFF6A1A, 0x00FF6A1A, Shader.TileMode.CLAMP));
        canvas.drawRect(0, 0, w, h, paint);
        paint.setShader(null);

        float base = h * 0.30f;
        float k = easeBack((t - 250) / 800f);
        float logoH = base * (0.55f + 0.45f * k);
        float logoA = clamp((t - 250) / 400f);

        // shock rings
        for (int r = 0; r < 3; r++) {
            float rt = t - (520 + r * 360);
            if (rt <= 0 || rt >= 1200) continue;
            float pr = rt / 1200f;
            ring.setColor(((int) ((1f - pr) * 150) << 24) | 0xFF8A2B);
            ring.setStrokeWidth((1f + 4f * (1f - pr)) * density);
            canvas.drawCircle(cx, cy, base * (0.35f + 1.7f * easeOut(pr)), ring);
        }

        // logo glow + flame
        paint.setColorFilter(orange);
        paint.setAlpha((int) (255 * logoA * (0.45f + 0.35f * pulse)));
        float gs = logoH * 1.25f;
        src.set(0, 0, glow.getWidth(), glow.getHeight());
        dst.set(cx - gs, cy - gs, cx + gs, cy + gs);
        canvas.drawBitmap(glow, src, dst, paint);
        paint.setColorFilter(null);
        paint.setAlpha((int) (255 * logoA));
        float lw = logoH * flame.getWidth() / flame.getHeight();
        src.set(0, 0, flame.getWidth(), flame.getHeight());
        dst.set(cx - lw / 2f, cy - logoH / 2f, cx + lw / 2f, cy + logoH / 2f);
        canvas.drawBitmap(flame, src, dst, paint);

        // ember burst
        float bt = t - 520f;
        if (bt > 0f && bt < 1900f) {
            float pr = bt / 1900f;
            for (int i = 0; i < BURST; i++) {
                float dist = spd[i] * easeOut(pr) * h * 1.1f;
                float px = cx + (float) Math.cos(ang[i]) * dist;
                float py = cy + (float) Math.sin(ang[i]) * dist - pr * 30f * density;
                paint.setColorFilter((i & 1) == 0 ? orange : gold);
                paint.setAlpha((int) (255 * (1f - pr) * (1f - pr)));
                float s = sz[i] * (1f - 0.5f * pr);
                src.set(0, 0, star.getWidth(), star.getHeight());
                dst.set(px - s, py - s, px + s, py + s);
                canvas.drawBitmap(star, src, dst, paint);
            }
            paint.setColorFilter(null);
        }

        // wordmark reveal
        float reveal = easeOut((t - 900) / 800f);
        if (reveal > 0f) {
            float ww = w * 0.30f, wh = ww * wordmark.getHeight() / wordmark.getWidth();
            float wx = cx - ww / 2f, wy = cy + base * 0.62f;
            canvas.save();
            canvas.clipRect(wx, wy - 4f, wx + ww * reveal, wy + wh + 4f);
            paint.setAlpha(255);
            src.set(0, 0, wordmark.getWidth(), wordmark.getHeight());
            dst.set(wx, wy, wx + ww, wy + wh);
            canvas.drawBitmap(wordmark, src, dst, paint);
            canvas.restore();

            // typed status line
            int chars = (int) Math.max(0, Math.min(line.length(), (t - 1500) / 32));
            if (chars > 0 || t > 1500) {
                String shown = line.substring(0, chars) + (((t / 400) % 2 == 0) ? "_" : " ");
                float tw = text.measureText(line);
                canvas.drawText(shown, cx - tw / 2f, wy + wh + 22f * density, text);
            }
        }

        // letterbox bars
        float bh = h * 0.11f * easeOut(t / 450f);
        paint.setColor(0xFF000000);
        canvas.drawRect(0, 0, w, bh, paint);
        canvas.drawRect(0, h - bh, w, h, paint);
        paint.setShader(new LinearGradient(0, 0, w, 0, new int[]{0x00FF8A2B, 0xFFFF8A2B, 0x00FF8A2B}, null, Shader.TileMode.CLAMP));
        canvas.drawRect(0, bh - 1.5f * density, w, bh, paint);
        canvas.drawRect(0, h - bh, w, h - bh + 1.5f * density, paint);
        paint.setShader(null);

        // shimmering progress bar
        if (t > 1300) {
            float bw = w * 0.34f, bx = cx - bw / 2f, by = h - bh - 18f * density, bth = 3f * density;
            paint.setColor(0x33FFFFFF);
            canvas.drawRoundRect(bx, by, bx + bw, by + bth, bth, bth, paint);
            float pos = ((t % 1500) / 1500f);
            float seg = bw * 0.32f, sx = bx + (bw + seg) * pos - seg;
            canvas.save();
            canvas.clipRect(bx, by - 1f, bx + bw, by + bth + 1f);
            paint.setShader(new LinearGradient(sx, 0, sx + seg, 0, new int[]{0x00FFC24D, 0xFFFFC24D, 0x00FF6A1A}, null, Shader.TileMode.CLAMP));
            canvas.drawRoundRect(sx, by, sx + seg, by + bth, bth, bth, paint);
            paint.setShader(null);
            canvas.restore();
        }

        if (t > MAX_MS) { stop(); return; }
        if (active) postInvalidateOnAnimation();
    }
}
