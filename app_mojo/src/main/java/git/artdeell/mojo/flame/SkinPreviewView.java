package git.artdeell.mojo.flame;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.os.SystemClock;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;

/**
 * Cheap 2D character preview drawn straight from a Minecraft skin texture.
 * Drag horizontally to turn the character around (shows the cape on the back).
 */
public class SkinPreviewView extends View {
    private static final long FRAME_MS = 33;
    private final Paint pix = new Paint(); // nearest neighbour, no AA
    private final Paint glow = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint shadow = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Rect src = new Rect();
    private final RectF dst = new RectF();

    private Bitmap skin, cape;
    private boolean legacy, slim;
    private float drag; // radians
    private float lastX;
    private long lastTouch;
    private boolean running;

    public SkinPreviewView(Context c) { this(c, null); }

    public SkinPreviewView(Context c, AttributeSet a) {
        super(c, a);
        pix.setFilterBitmap(false);
        pix.setAntiAlias(false);
        shadow.setColor(0x55000000);
        skin = makeDefaultSkin();
    }

    /** Set the player's skin (null = neutral default figure) and optional cape. */
    public void setTextures(Bitmap skinBmp, Bitmap capeBmp) {
        skin = skinBmp != null ? skinBmp : makeDefaultSkin();
        cape = capeBmp;
        legacy = skin.getHeight() == 32;
        slim = !legacy && Color.alpha(skin.getPixel(55, 20)) == 0;
        invalidate();
    }

    private static Bitmap makeDefaultSkin() {
        Bitmap b = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        Paint p = new Paint();
        int skinTone = 0xFFE0AC84, hair = 0xFF3A2416, shirt = 0xFFFF7A1F, pants = 0xFF23232F;
        fill(c, p, 8, 8, 8, 8, skinTone); fill(c, p, 24, 8, 8, 8, hair);
        fill(c, p, 8, 8, 8, 2, hair);
        fill(c, p, 9, 12, 2, 1, 0xFFFFFFFF); fill(c, p, 13, 12, 2, 1, 0xFFFFFFFF);
        fill(c, p, 10, 12, 1, 1, 0xFF2A1408); fill(c, p, 13, 12, 1, 1, 0xFF2A1408);
        fill(c, p, 20, 20, 8, 12, shirt); fill(c, p, 32, 20, 8, 12, shirt);
        fill(c, p, 44, 20, 4, 12, skinTone); fill(c, p, 52, 20, 4, 12, skinTone);
        fill(c, p, 36, 52, 4, 12, skinTone); fill(c, p, 44, 52, 4, 12, skinTone);
        fill(c, p, 44, 20, 4, 4, shirt); fill(c, p, 36, 52, 4, 4, shirt);
        fill(c, p, 52, 20, 4, 4, shirt); fill(c, p, 44, 52, 4, 4, shirt);
        fill(c, p, 4, 20, 4, 12, pants); fill(c, p, 12, 20, 4, 12, pants);
        fill(c, p, 20, 52, 4, 12, pants); fill(c, p, 28, 52, 4, 12, pants);
        return b;
    }

    private static void fill(Canvas c, Paint p, int x, int y, int w, int h, int color) {
        p.setColor(color);
        c.drawRect(x, y, x + w, y + h, p);
    }

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        float r = Math.min(w, h) * 0.55f;
        glow.setShader(new RadialGradient(w / 2f, h * 0.55f, Math.max(r, 1f),
                0x55FF6A1A, 0x00FF6A1A, Shader.TileMode.CLAMP));
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                lastX = e.getX();
                lastTouch = SystemClock.uptimeMillis();
                getParent().requestDisallowInterceptTouchEvent(true);
                return true;
            case MotionEvent.ACTION_MOVE:
                drag += (e.getX() - lastX) * 0.012f;
                lastX = e.getX();
                lastTouch = SystemClock.uptimeMillis();
                invalidate();
                return true;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                lastTouch = SystemClock.uptimeMillis();
                return true;
        }
        return super.onTouchEvent(e);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        int w = getWidth(), h = getHeight();
        canvas.drawRect(0, 0, w, h, glow);

        long now = SystemClock.uptimeMillis();
        float t = now / 1000f;
        boolean idle = now - lastTouch > 2500;
        float angle = drag + (idle ? 0.5f * (float) Math.sin(t * 0.9f) : 0f);
        float sx = (float) Math.cos(angle);
        boolean back = sx < 0;

        float p = Math.min(w / 22f, h / 40f);
        float bob = (float) Math.sin(t * 2f) * p * 0.35f;
        float cx = w / 2f;
        float top = (h - p * 32f) / 2f + bob;

        // ground shadow
        canvas.drawOval(cx - p * 6f * Math.abs(sx) - p, h - p * 3.2f, cx + p * 6f * Math.abs(sx) + p, h - p * 2.2f, shadow);

        canvas.save();
        canvas.scale(Math.max(Math.abs(sx), 0.08f), 1f, cx, h / 2f);

        int aw = slim ? 3 : 4;
        float ly = top + 20 * p, ay = top + 8 * p;
        // front: screen-left shows the character's right limb; back: the left limb
        drawLeg(canvas, !back, cx - 4 * p, ly, p, back);
        drawLeg(canvas, back, cx, ly, p, back);
        drawArm(canvas, !back, cx - 4 * p - aw * p, ay, p, aw, back);
        drawArm(canvas, back, cx + 4 * p, ay, p, aw, back);
        // body + jacket
        part(canvas, back ? 32 : 20, 20, 8, 12, cx - 4 * p, top + 8 * p, 8 * p, 12 * p, skin);
        if (!legacy) part(canvas, back ? 32 : 20, 36, 8, 12, cx - 4 * p, top + 8 * p, 8 * p, 12 * p, skin);
        // cape (only visible from behind)
        if (back && cape != null) {
            src.set(1, 1, 11, 17);
            dst.set(cx - 5 * p, top + 8 * p, cx + 5 * p, top + 24 * p);
            canvas.drawBitmap(cape, src, dst, pix);
        }
        // head + hat
        part(canvas, back ? 24 : 8, 8, 8, 8, cx - 4 * p, top, 8 * p, 8 * p, skin);
        float e = p * 0.5f;
        partOver(canvas, back ? 56 : 40, 8, 8, 8, cx - 4 * p - e, top - e, 8 * p + 2 * e, 8 * p + 2 * e);
        canvas.restore();

        if (running) postInvalidateDelayed(FRAME_MS);
    }

    private void drawLeg(Canvas c, boolean right, float dx, float dy, float p, boolean back) {
        int fx = back ? 12 : 4;
        if (right) {
            part(c, fx, 20, 4, 12, dx, dy, 4 * p, 12 * p, skin);
            if (!legacy) part(c, fx, 36, 4, 12, dx, dy, 4 * p, 12 * p, skin);
        } else if (legacy) {
            partMirror(c, fx, 20, 4, 12, dx, dy, 4 * p, 12 * p);
        } else {
            part(c, back ? 28 : 20, 52, 4, 12, dx, dy, 4 * p, 12 * p, skin);
            part(c, fx, 52, 4, 12, dx, dy, 4 * p, 12 * p, skin);
        }
    }

    private void drawArm(Canvas c, boolean right, float dx, float dy, float p, int aw, boolean back) {
        if (right) {
            int x = back ? (slim ? 51 : 52) : 44;
            part(c, x, 20, aw, 12, dx, dy, aw * p, 12 * p, skin);
            if (!legacy) part(c, x, 36, aw, 12, dx, dy, aw * p, 12 * p, skin);
        } else if (legacy) {
            partMirror(c, back ? 52 : 44, 20, aw, 12, dx, dy, aw * p, 12 * p);
        } else {
            part(c, back ? (slim ? 43 : 44) : 36, 52, aw, 12, dx, dy, aw * p, 12 * p, skin);
            part(c, back ? (slim ? 59 : 60) : 52, 52, aw, 12, dx, dy, aw * p, 12 * p, skin);
        }
    }

    private void part(Canvas c, int sx, int sy, int sw, int sh, float dx, float dy, float dw, float dh, Bitmap bmp) {
        if (sx + sw > bmp.getWidth() || sy + sh > bmp.getHeight()) return;
        src.set(sx, sy, sx + sw, sy + sh);
        dst.set(dx, dy, dx + dw, dy + dh);
        c.drawBitmap(bmp, src, dst, pix);
    }

    private void partOver(Canvas c, int sx, int sy, int sw, int sh, float dx, float dy, float dw, float dh) {
        part(c, sx, sy, sw, sh, dx, dy, dw, dh, skin);
    }

    private void partMirror(Canvas c, int sx, int sy, int sw, int sh, float dx, float dy, float dw, float dh) {
        if (sx + sw > skin.getWidth() || sy + sh > skin.getHeight()) return;
        src.set(sx, sy, sx + sw, sy + sh);
        dst.set(dx, dy, dx + dw, dy + dh);
        c.save();
        c.scale(-1f, 1f, dx + dw / 2f, dy);
        c.drawBitmap(skin, src, dst, pix);
        c.restore();
    }

    @Override protected void onAttachedToWindow() { super.onAttachedToWindow(); running = true; postInvalidateDelayed(FRAME_MS); }
    @Override protected void onDetachedFromWindow() { running = false; super.onDetachedFromWindow(); }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        boolean was = running;
        running = hasFocus && isAttachedToWindow();
        if (running && !was) postInvalidateDelayed(FRAME_MS);
    }
}
