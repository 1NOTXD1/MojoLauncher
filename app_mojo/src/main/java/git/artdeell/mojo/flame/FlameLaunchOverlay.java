package git.artdeell.mojo.flame;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.PorterDuffXfermode;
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
 * Cinematic start sequence: light streak, three forge strikes (flash, screen shake, sparks, shock rings),
 * rotating light rays, FLAME wordmark with a shine sweep, "welcome back" with the player's head,
 * a typed status line and a shimmering progress bar - all inside letterbox bars.
 */
public class FlameLaunchOverlay extends View {
    private static final long MAX_MS = 10000;
    private static final int SPARKS = 90;
    private static final long[] STRIKES = {650, 1100, 1550};

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint ring = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mono = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pixel = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint shine = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Rect src = new Rect();
    private final RectF dst = new RectF();
    private final Bitmap flame, wordmark, glow, star;
    private final PorterDuffColorFilter orange = new PorterDuffColorFilter(0xFFFF8A2B, PorterDuff.Mode.SRC_IN);
    private final PorterDuffColorFilter gold = new PorterDuffColorFilter(0xFFFFC24D, PorterDuff.Mode.SRC_IN);
    private final PorterDuffColorFilter ice = new PorterDuffColorFilter(0xFF6CC4FF, PorterDuff.Mode.SRC_IN);
    private final float[] sx = new float[SPARKS], sy = new float[SPARKS], svx = new float[SPARKS], svy = new float[SPARKS], sl = new float[SPARKS], ss = new float[SPARKS];
    private final int[] sc = new int[SPARKS];
    private final java.util.Random rnd = new java.util.Random(11);
    private final float density;
    private long startTime, lastFrame;
    private boolean active;
    private int strikeDone;
    private String line = "", playerName = "";
    private Bitmap playerSkin;

    public FlameLaunchOverlay(Context c) { this(c, null); }

    public FlameLaunchOverlay(Context c, AttributeSet a) {
        super(c, a);
        density = c.getResources().getDisplayMetrics().density;
        flame = BitmapFactory.decodeResource(c.getResources(), R.drawable.fl_flame_big);
        wordmark = BitmapFactory.decodeResource(c.getResources(), R.drawable.fl_wordmark_text);
        glow = BitmapFactory.decodeResource(c.getResources(), R.drawable.fx_glow);
        star = BitmapFactory.decodeResource(c.getResources(), R.drawable.fx_star);
        ring.setStyle(Paint.Style.STROKE);
        mono.setColor(0xFFA9AEBD);
        mono.setTextSize(10f * density);
        pixel.setColor(0xFFFFFFFF);
        pixel.setTextSize(18f * density);
        try {
            mono.setTypeface(ResourcesCompat.getFont(c, R.font.dejavu_mono_bold));
            pixel.setTypeface(ResourcesCompat.getFont(c, R.font.minecraft_ten));
        } catch (Exception ignored) { }
        shine.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.SRC_ATOP));
        setClickable(true);
        setVisibility(GONE);
    }

    public boolean isShowing() { return active; }

    public void setPlayer(Bitmap skin, String name) {
        playerSkin = (skin != null && skin.getWidth() == 64) ? skin : null;
        playerName = name == null ? "" : name;
    }

    public void start(String versionLabel) {
        line = getResources().getString(R.string.flame_launching, versionLabel == null ? "Minecraft" : versionLabel);
        startTime = SystemClock.uptimeMillis();
        lastFrame = startTime;
        strikeDone = 0;
        for (int i = 0; i < SPARKS; i++) sl[i] = 0f;
        active = true;
        setAlpha(0f);
        setVisibility(VISIBLE);
        animate().alpha(1f).setDuration(240).start();
        postInvalidateOnAnimation();
    }

    public void stop() {
        if (!active) return;
        active = false;
        animate().alpha(0f).setDuration(380).withEndAction(() -> setVisibility(GONE)).start();
    }

    @Override public boolean onTouchEvent(MotionEvent e) { return true; }

    private static float clamp(float v) { return v < 0f ? 0f : (v > 1f ? 1f : v); }
    private static float easeOut(float v) { v = clamp(v); return 1f - (1f - v) * (1f - v) * (1f - v); }
    private static float easeBack(float v) {
        v = clamp(v);
        float c1 = 1.70158f, c3 = c1 + 1f, p = v - 1f;
        return 1f + c3 * p * p * p + c1 * p * p;
    }

    private void emitSparks(float cx, float cy, float h) {
        int n = 0;
        for (int i = 0; i < SPARKS && n < 30; i++) {
            if (sl[i] > 0f) continue;
            float a = (float) Math.toRadians(200 + rnd.nextInt(140)); // upward fan
            float speed = h * (0.35f + rnd.nextFloat() * 0.75f);
            sx[i] = cx; sy[i] = cy;
            svx[i] = (float) Math.cos(a) * speed;
            svy[i] = (float) Math.sin(a) * speed;
            sl[i] = 1f;
            ss[i] = (3f + rnd.nextFloat() * 8f) * density;
            sc[i] = rnd.nextInt(3);
            n++;
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        long now = SystemClock.uptimeMillis();
        long t = now - startTime;
        float dt = Math.min((now - lastFrame) / 1000f, 0.05f);
        lastFrame = now;
        int w = getWidth(), h = getHeight();
        float cx = w / 2f, cy = h * 0.38f, base = h * 0.30f;

        // strikes trigger effects once
        while (strikeDone < STRIKES.length && t >= STRIKES[strikeDone]) {
            emitSparks(cx, cy + base * 0.28f, h);
            strikeDone++;
        }
        // strike-driven values
        float flash = 0f, pulseK = 0f, shake = 0f;
        for (long st : STRIKES) {
            long d = t - st;
            if (d >= 0 && d < 260) flash = Math.max(flash, 1f - d / 260f);
            if (d >= 0 && d < 380) { pulseK = Math.max(pulseK, 1f - d / 380f); shake = Math.max(shake, (1f - d / 380f) * (1f - d / 380f)); }
        }

        canvas.drawColor(0xFF07080B);
        canvas.save();
        if (shake > 0f) canvas.translate((float) Math.sin(t * 0.13f) * shake * 9f * density, (float) Math.cos(t * 0.17f) * shake * 7f * density);

        // ambient glow (cool top, warm centre)
        paint.setShader(new RadialGradient(cx, cy, Math.max(w, h) * 0.6f,
                ((int) (clamp(t / 600f) * 95) << 24) | 0xFF6A1A, 0x00FF6A1A, Shader.TileMode.CLAMP));
        canvas.drawRect(0, 0, w, h, paint);
        paint.setShader(new RadialGradient(w * 0.15f, 0, Math.max(w, h) * 0.7f, 0x442B3B6E, 0x002B3B6E, Shader.TileMode.CLAMP));
        canvas.drawRect(0, 0, w, h, paint);
        paint.setShader(null);

        // anamorphic light streak sweeping across
        float streak = (t - 80) / 900f;
        if (streak > 0f && streak < 1f) {
            float sxp = -w * 0.3f + (w * 1.6f) * easeOut(streak);
            paint.setShader(new LinearGradient(sxp - w * 0.25f, 0, sxp + w * 0.25f, 0,
                    new int[]{0x006CC4FF, (int) ((1f - streak) * 110) << 24 | 0xBFE8FF, 0x006CC4FF}, null, Shader.TileMode.CLAMP));
            canvas.drawRect(0, cy - 2f * density, w, cy + 2f * density, paint);
            paint.setShader(null);
        }

        // rotating rays behind the logo
        float rayA = clamp((t - 300) / 800f);
        if (rayA > 0f) {
            ring.setStyle(Paint.Style.STROKE);
            ring.setStrokeWidth(26f * density);
            canvas.save();
            canvas.rotate(t * 0.012f, cx, cy);
            for (int i = 0; i < 14; i++) {
                ring.setColor(((int) (rayA * ((i & 1) == 0 ? 20 : 12)) << 24) | ((i & 1) == 0 ? 0xFF8A2B : 0x6CC4FF));
                float ang = (float) Math.toRadians(i * 360f / 14f);
                canvas.drawLine(cx, cy, cx + (float) Math.cos(ang) * w, cy + (float) Math.sin(ang) * w, ring);
            }
            canvas.restore();
        }

        // shock rings per strike
        for (long st : STRIKES) {
            long d = t - st;
            if (d < 0 || d > 900) continue;
            float pr = d / 900f;
            ring.setColor(((int) ((1f - pr) * 170) << 24) | 0xFFB347);
            ring.setStrokeWidth((1f + 5f * (1f - pr)) * density);
            canvas.drawCircle(cx, cy + base * 0.2f, base * (0.3f + 1.9f * easeOut(pr)), ring);
        }

        // logo
        float k = easeBack((t - 200) / 800f);
        float logoH = base * (0.62f + 0.38f * k) * (1f + 0.10f * pulseK);
        float logoA = clamp((t - 200) / 380f);
        paint.setColorFilter(orange);
        paint.setAlpha((int) (255 * logoA * (0.40f + 0.25f * (float) Math.sin(t / 330f) + 0.35f * pulseK)));
        float gs = logoH * 1.3f;
        src.set(0, 0, glow.getWidth(), glow.getHeight());
        dst.set(cx - gs, cy - gs, cx + gs, cy + gs);
        canvas.drawBitmap(glow, src, dst, paint);
        paint.setColorFilter(null);
        paint.setAlpha((int) (255 * logoA));
        float lw = logoH * flame.getWidth() / flame.getHeight();
        src.set(0, 0, flame.getWidth(), flame.getHeight());
        dst.set(cx - lw / 2f, cy - logoH / 2f, cx + lw / 2f, cy + logoH / 2f);
        canvas.drawBitmap(flame, src, dst, paint);

        // sparks (gravity)
        for (int i = 0; i < SPARKS; i++) {
            if (sl[i] <= 0f) continue;
            sl[i] -= dt * 0.85f;
            svy[i] += h * 1.15f * dt;
            sx[i] += svx[i] * dt;
            sy[i] += svy[i] * dt;
            paint.setColorFilter(sc[i] == 0 ? orange : (sc[i] == 1 ? gold : ice));
            paint.setAlpha((int) (255 * clamp(sl[i])));
            float s = ss[i] * (0.5f + 0.5f * clamp(sl[i]));
            src.set(0, 0, star.getWidth(), star.getHeight());
            dst.set(sx[i] - s, sy[i] - s, sx[i] + s, sy[i] + s);
            canvas.drawBitmap(star, src, dst, paint);
        }
        paint.setColorFilter(null);

        // wordmark: reveal then shine sweep
        float reveal = easeOut((t - 1700) / 800f);
        float ww = w * 0.30f, wh = ww * wordmark.getHeight() / wordmark.getWidth();
        float wx = cx - ww / 2f, wy = cy + base * 0.64f;
        if (reveal > 0f) {
            dst.set(wx, wy, wx + ww, wy + wh);
            canvas.saveLayer(dst, null);
            canvas.save();
            canvas.clipRect(wx, wy - 4f, wx + ww * reveal, wy + wh + 4f);
            paint.setAlpha(255);
            src.set(0, 0, wordmark.getWidth(), wordmark.getHeight());
            canvas.drawBitmap(wordmark, src, dst, paint);
            canvas.restore();
            float sw = (t - 2600) / 900f;
            if (sw > 0f && sw < 1f) {
                float bx = wx - ww * 0.3f + (ww * 1.6f) * sw;
                shine.setShader(new LinearGradient(bx, 0, bx + ww * 0.28f, 0, new int[]{0x00FFFFFF, 0xCCFFFFFF, 0x00FFFFFF}, null, Shader.TileMode.CLAMP));
                canvas.drawRect(dst, shine);
                shine.setShader(null);
            }
            canvas.restoreToCount(canvas.getSaveCount() - 1);
        }

        // welcome block: head + name
        float wa = easeOut((t - 2500) / 600f);
        if (wa > 0f) {
            float by = wy + wh + 18f * density;
            float hs = 30f * density;
            String hello = playerName.isEmpty() ? "WELCOME BACK" : "WELCOME BACK";
            float nameW = pixel.measureText(playerName), helloW = mono.measureText(hello);
            float blockW = hs + 10f * density + Math.max(nameW, helloW);
            float bx = cx - blockW / 2f;
            paint.setAlpha((int) (255 * wa));
            if (playerSkin != null) {
                dst.set(bx, by, bx + hs, by + hs);
                src.set(8, 8, 16, 16);
                paint.setFilterBitmap(false);
                canvas.drawBitmap(playerSkin, src, dst, paint);
                src.set(40, 8, 48, 16);
                canvas.drawBitmap(playerSkin, src, dst, paint);
            }
            mono.setAlpha((int) (255 * wa));
            pixel.setAlpha((int) (255 * wa));
            canvas.drawText(hello, bx + hs + 10f * density, by + 11f * density, mono);
            canvas.drawText(playerName, bx + hs + 10f * density, by + hs - 3f * density, pixel);
            paint.setAlpha(255);
            mono.setAlpha(255);
            pixel.setAlpha(255);

            // typed status line
            int chars = (int) Math.max(0, Math.min(line.length(), (t - 3000) / 30));
            if (t > 3000) {
                String shown = line.substring(0, chars) + (((t / 400) % 2 == 0) ? "_" : " ");
                float tw = mono.measureText(line);
                canvas.drawText(shown, cx - tw / 2f, by + hs + 20f * density, mono);
            }
        }
        canvas.restore();

        // strike flash
        if (flash > 0f) {
            paint.setColor(((int) (flash * 120) << 24) | 0xFFF2D8);
            canvas.drawRect(0, 0, w, h, paint);
        }

        // vignette + letterbox bars
        paint.setShader(new RadialGradient(cx, h / 2f, Math.max(w, h) * 0.75f, 0x00000000, 0xCC000000, Shader.TileMode.CLAMP));
        canvas.drawRect(0, 0, w, h, paint);
        paint.setShader(null);
        float bh = h * 0.11f * easeOut(t / 450f);
        paint.setColor(0xFF000000);
        canvas.drawRect(0, 0, w, bh, paint);
        canvas.drawRect(0, h - bh, w, h, paint);
        paint.setShader(new LinearGradient(0, 0, w, 0, new int[]{0x006CC4FF, 0xFF6CC4FF, 0x00FF8A2B}, null, Shader.TileMode.CLAMP));
        canvas.drawRect(0, bh - 1.5f * density, w, bh, paint);
        canvas.drawRect(0, h - bh, w, h - bh + 1.5f * density, paint);
        paint.setShader(null);

        // shimmering progress bar
        if (t > 1400) {
            float bw = w * 0.34f, bx = cx - bw / 2f, by = h - bh - 18f * density, bth = 3f * density;
            paint.setColor(0x33FFFFFF);
            canvas.drawRoundRect(bx, by, bx + bw, by + bth, bth, bth, paint);
            float pos = ((t % 1500) / 1500f);
            float seg = bw * 0.32f, spx = bx + (bw + seg) * pos - seg;
            canvas.save();
            canvas.clipRect(bx, by - 1f, bx + bw, by + bth + 1f);
            paint.setShader(new LinearGradient(spx, 0, spx + seg, 0, new int[]{0x00FFC24D, 0xFFFFC24D, 0x00FF6A1A}, null, Shader.TileMode.CLAMP));
            canvas.drawRoundRect(spx, by, spx + seg, by + bth, bth, bth, paint);
            paint.setShader(null);
            canvas.restore();
        }

        if (t > MAX_MS) { stop(); return; }
        if (active) postInvalidateOnAnimation();
    }
}
