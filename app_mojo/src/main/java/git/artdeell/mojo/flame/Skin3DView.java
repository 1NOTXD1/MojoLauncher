package git.artdeell.mojo.flame;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.os.SystemClock;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;

import java.io.InputStream;
import java.util.ArrayList;

/**
 * Real 3D character preview, drawn on a plain Canvas (no OpenGL, no extra libraries).
 * Every body part is a textured box taken from the player's own skin PNG; faces are
 * projected with perspective, back-face culled and depth sorted. Cheap enough for low-end phones.
 * Drag to rotate; it slowly spins on its own so the cape can be seen.
 */
public class Skin3DView extends View {
    private static final int FRONT = 0, BACK = 1, RIGHT = 2, LEFT = 3, TOP = 4;
    private static final int[][] FC = {
            {6, 7, 5, 4}, // front
            {3, 2, 0, 1}, // back
            {2, 6, 4, 0}, // right side (character's right = -x)
            {7, 3, 1, 5}, // left side
            {2, 3, 7, 6}  // top
    };
    private static final long FRAME_MS = 33;
    private static final float TILT = 0.22f, CAM = 120f;
    private static final int MAX_FACES = 160;

    private static final class Box {
        float x0, x1, y0, y1, z0, z1, pivotY;
        int swing; // 0 none, 1 R arm, 2 L arm, 3 R leg, 4 L leg, 5 cape
        int seg;   // cape segment index (0 = top)
        final Bitmap[] face = new Bitmap[5];
    }

    private final ArrayList<Box> boxes = new ArrayList<>();
    private final Paint meshPaint = new Paint();
    private final Paint glowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint ringPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF oval = new RectF();
    private final float[] px = new float[8], py = new float[8], pz = new float[8];
    private final float[][] fv = new float[MAX_FACES][8];
    private final float[] fd = new float[MAX_FACES];
    private final Bitmap[] fb = new Bitmap[MAX_FACES];
    private final int[] order = new int[MAX_FACES];

    private Bitmap skin, cape;
    private boolean legacy, slim;
    private float angle = 0.5f, vel = 0.6f, lastX;
    private long lastFrame, touchDown;
    private boolean touching, running;

    public Skin3DView(Context c) { this(c, null); }

    public Skin3DView(Context c, AttributeSet a) {
        super(c, a);
        meshPaint.setFilterBitmap(false);
        meshPaint.setAntiAlias(false);
        ringPaint.setStyle(Paint.Style.STROKE);
        ringPaint.setStrokeWidth(3f);
        setTextures(null, null);
    }

    /** null skin = neutral default figure. */
    public void setTextures(Bitmap skinBmp, Bitmap capeBmp) {
        skin = (skinBmp != null && skinBmp.getWidth() == 64 && (skinBmp.getHeight() == 64 || skinBmp.getHeight() == 32))
                ? skinBmp : defaultSkin();
        cape = capeBmp;
        legacy = skin.getHeight() == 32;
        slim = !legacy && Color.alpha(skin.getPixel(55, 20)) == 0;
        build();
        invalidate();
    }

    // ---------- model building ----------
    private Bitmap crop(int x, int y, int w, int h, boolean mirror) {
        if (w <= 0 || h <= 0 || x < 0 || y < 0 || x + w > skin.getWidth() || y + h > skin.getHeight()) return null;
        Bitmap b = Bitmap.createBitmap(skin, x, y, w, h);
        if (mirror) {
            Matrix m = new Matrix();
            m.preScale(-1f, 1f);
            b = Bitmap.createBitmap(b, 0, 0, w, h, m, false);
        }
        return b;
    }

    private void addBox(int u, int v, int w, int h, int d, float x0, float y0, float z0,
                        float inflate, boolean mirror, int swing, float pivot) {
        Box b = new Box();
        b.x0 = x0 - inflate; b.x1 = x0 + w + inflate;
        b.y0 = y0 - inflate; b.y1 = y0 + h + inflate;
        b.z0 = z0 - inflate; b.z1 = z0 + d + inflate;
        b.swing = swing; b.pivotY = pivot;
        b.face[FRONT] = crop(u + d, v + d, w, h, mirror);
        b.face[BACK] = crop(u + d + w + d, v + d, w, h, mirror);
        b.face[RIGHT] = crop(mirror ? u + d + w : u, v + d, d, h, mirror);
        b.face[LEFT] = crop(mirror ? u : u + d + w, v + d, d, h, mirror);
        b.face[TOP] = crop(u + d, v, w, d, mirror);
        boxes.add(b);
    }

    private void build() {
        boxes.clear();
        int aw = slim ? 3 : 4;
        addBox(0, 0, 8, 8, 8, -4, 24, -4, 0f, false, 0, 0);
        addBox(32, 0, 8, 8, 8, -4, 24, -4, 0.5f, false, 0, 0);
        addBox(16, 16, 8, 12, 4, -4, 12, -2, 0f, false, 0, 0);
        if (!legacy) addBox(16, 32, 8, 12, 4, -4, 12, -2, 0.25f, false, 0, 0);
        addBox(40, 16, aw, 12, 4, -4 - aw, 12, -2, 0f, false, 1, 22);
        if (!legacy) addBox(40, 32, aw, 12, 4, -4 - aw, 12, -2, 0.25f, false, 1, 22);
        if (legacy) {
            addBox(40, 16, aw, 12, 4, 4, 12, -2, 0f, true, 2, 22);
        } else {
            addBox(32, 48, aw, 12, 4, 4, 12, -2, 0f, false, 2, 22);
            addBox(48, 48, aw, 12, 4, 4, 12, -2, 0.25f, false, 2, 22);
        }
        addBox(0, 16, 4, 12, 4, -4, 0, -2, 0f, false, 3, 12);
        if (!legacy) addBox(0, 32, 4, 12, 4, -4, 0, -2, 0.25f, false, 3, 12);
        if (legacy) {
            addBox(0, 16, 4, 12, 4, 0, 0, -2, 0f, true, 4, 12);
        } else {
            addBox(16, 48, 4, 12, 4, 0, 0, -2, 0f, false, 4, 12);
            addBox(0, 48, 4, 12, 4, 0, 0, -2, 0.25f, false, 4, 12);
        }
        if (cape != null && cape.getWidth() >= 22 && cape.getHeight() >= 17) {
            // four stacked segments so the cape can wave like cloth
            for (int i = 0; i < 4; i++) {
                Box b = new Box();
                b.x0 = -5; b.x1 = 5; b.y0 = 20 - 4 * i - (i < 3 ? 0.14f : 0f); b.y1 = 24 - 4 * i + (i > 0 ? 0.14f : 0f); b.z0 = -3.1f; b.z1 = -2.1f;
                b.swing = 5; b.seg = i; b.pivotY = 24;
                b.face[BACK] = Bitmap.createBitmap(cape, 1, 1 + 4 * i, 10, 4);
                b.face[FRONT] = Bitmap.createBitmap(cape, 12, 1 + 4 * i, 10, 4);
                b.face[RIGHT] = Bitmap.createBitmap(cape, 11, 1 + 4 * i, 1, 4);
                b.face[LEFT] = Bitmap.createBitmap(cape, 0, 1 + 4 * i, 1, 4);
                if (i == 0) b.face[TOP] = Bitmap.createBitmap(cape, 1, 0, 10, 1);
                boxes.add(b);
            }
        }
    }

    private static Bitmap sDefault;

    private Bitmap defaultSkin() { return getDefaultSkin(getContext()); }

    public static Bitmap getDefaultSkin(android.content.Context ctx) {
        if (sDefault != null) return sDefault;
        try (InputStream in = ctx.getAssets().open("flame_default_skin.png")) {
            Bitmap b = BitmapFactory.decodeStream(in);
            if (b != null && b.getWidth() == 64 && (b.getHeight() == 64 || b.getHeight() == 32)) {
                sDefault = b;
                return b;
            }
        } catch (Exception ignored) { }
        sDefault = makeDefaultSkin();
        return sDefault;
    }

    private static Bitmap makeDefaultSkin() {
        Bitmap b = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        Paint p = new Paint();
        int skinTone = 0xFFE3B08A, hair = 0xFF3A2416, shirt = 0xFFFF7A1F, pants = 0xFF262634;
        r(c, p, 0, 0, 32, 16, skinTone);
        r(c, p, 8, 0, 8, 8, hair); r(c, p, 24, 8, 8, 8, hair);
        r(c, p, 8, 8, 8, 2, hair); r(c, p, 0, 8, 8, 3, hair); r(c, p, 16, 8, 8, 3, hair);
        r(c, p, 9, 12, 2, 1, 0xFFFFFFFF); r(c, p, 13, 12, 2, 1, 0xFFFFFFFF);
        r(c, p, 10, 12, 1, 1, 0xFF2A1408); r(c, p, 13, 12, 1, 1, 0xFF2A1408);
        r(c, p, 16, 16, 24, 16, shirt);
        r(c, p, 40, 16, 16, 16, skinTone); r(c, p, 40, 20, 16, 4, shirt); r(c, p, 44, 16, 8, 4, shirt);
        r(c, p, 32, 48, 16, 16, skinTone); r(c, p, 32, 52, 16, 4, shirt); r(c, p, 36, 48, 8, 4, shirt);
        r(c, p, 0, 16, 16, 16, pants);
        r(c, p, 16, 48, 16, 16, pants);
        return b;
    }

    private static void r(Canvas c, Paint p, int x, int y, int w, int h, int col) {
        p.setColor(col);
        c.drawRect(x, y, x + w, y + h, p);
    }

    // ---------- interaction ----------
    @Override
    public boolean onTouchEvent(MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                touching = true;
                lastX = e.getX();
                touchDown = SystemClock.uptimeMillis();
                getParent().requestDisallowInterceptTouchEvent(true);
                return true;
            case MotionEvent.ACTION_MOVE: {
                float dx = e.getX() - lastX;
                lastX = e.getX();
                angle += dx * 0.012f;
                vel = Math.max(-8f, Math.min(8f, dx * 0.012f * 30f));
                invalidate();
                return true;
            }
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                touching = false;
                return true;
        }
        return super.onTouchEvent(e);
    }

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        glowPaint.setShader(new RadialGradient(w / 2f, h * 0.5f, Math.max(Math.min(w, h) * 0.62f, 1f),
                0x66FF6A1A, 0x00FF6A1A, Shader.TileMode.CLAMP));
    }

    // ---------- drawing ----------
    @Override
    protected void onDraw(Canvas canvas) {
        int w = getWidth(), h = getHeight();
        long now = SystemClock.uptimeMillis();
        float dt = lastFrame == 0 ? 0.033f : Math.min((now - lastFrame) / 1000f, 0.1f);
        lastFrame = now;
        float t = now / 1000f;

        if (!touching) {
            angle += vel * dt;
            vel += (0.42f - vel) * Math.min(1f, dt * 1.2f);
        }

        float u = Math.min(w / 26f, h / 40f);
        float cx = w / 2f, cy = h * 0.47f + (float) Math.sin(t * 1.6f) * u * 0.25f;

        canvas.drawRect(0, 0, w, h, glowPaint);

        // glowing floor rings
        float floorY = cy + 16.3f * u;
        float pulse = 0.5f + 0.5f * (float) Math.sin(t * 2f);
        ringPaint.setColor(((int) (90 + 80 * pulse) << 24) | 0xFF8A2B);
        oval.set(cx - 11f * u, floorY - 2.2f * u, cx + 11f * u, floorY + 2.2f * u);
        canvas.drawOval(oval, ringPaint);
        ringPaint.setColor(((int) (40 + 40 * pulse) << 24) | 0xFFC24D);
        oval.set(cx - 14f * u, floorY - 3f * u, cx + 14f * u, floorY + 3f * u);
        canvas.drawOval(oval, ringPaint);

        float cosA = (float) Math.cos(angle), sinA = (float) Math.sin(angle);
        float cosT = (float) Math.cos(TILT), sinT = (float) Math.sin(TILT);
        float sw = 0.3f * (float) Math.sin(t * 2.4f);

        int count = 0;
        for (int bi = 0, bn = boxes.size(); bi < bn; bi++) {
            Box b = boxes.get(bi);
            float a = 0f;
            switch (b.swing) {
                case 1: case 4: a = sw; break;
                case 2: case 3: a = -sw; break;
                case 5: {
                    float spin = Math.min(Math.abs(vel) * 0.03f, 0.3f);
                    a = (0.035f + 0.028f * b.seg)
                            + 0.012f * (b.seg + 1) * (float) Math.sin(t * 1.6f - b.seg * 0.8f)
                            + spin * (b.seg + 1) / 5f;
                    break;
                }
            }
            float cs = (float) Math.cos(a), sn = (float) Math.sin(a);
            for (int i = 0; i < 8; i++) {
                float x = (i & 1) == 0 ? b.x0 : b.x1;
                float y = (i & 2) == 0 ? b.y0 : b.y1;
                float z = (i & 4) == 0 ? b.z0 : b.z1;
                if (b.swing != 0) {
                    float dy = y - b.pivotY;
                    float ny = b.pivotY + dy * cs - z * sn;
                    float nz = dy * sn + z * cs;
                    y = ny; z = nz;
                }
                y -= 16f;
                float x2 = x * cosA + z * sinA;
                float z2 = -x * sinA + z * cosA;
                float y3 = y * cosT - z2 * sinT;
                float z3 = y * sinT + z2 * cosT;
                float s = CAM / (CAM - z3);
                px[i] = cx + x2 * s * u;
                py[i] = cy - y3 * s * u;
                pz[i] = z3;
            }
            for (int f = 0; f < 5; f++) {
                Bitmap bmp = b.face[f];
                if (bmp == null || count >= MAX_FACES) continue;
                int[] id = FC[f];
                float area = 0f;
                for (int k = 0; k < 4; k++) {
                    int p0 = id[k], p1 = id[(k + 1) & 3];
                    area += px[p0] * py[p1] - px[p1] * py[p0];
                }
                if (area <= 0f) continue;
                float[] v = fv[count];
                v[0] = px[id[0]]; v[1] = py[id[0]];
                v[2] = px[id[1]]; v[3] = py[id[1]];
                v[4] = px[id[3]]; v[5] = py[id[3]];
                v[6] = px[id[2]]; v[7] = py[id[2]];
                fd[count] = (pz[id[0]] + pz[id[1]] + pz[id[2]] + pz[id[3]]) * 0.25f + bi * 0.0009f;
                fb[count] = bmp;
                count++;
            }
        }
        for (int i = 0; i < count; i++) order[i] = i;
        for (int i = 1; i < count; i++) {
            int key = order[i];
            float kd = fd[key];
            int j = i - 1;
            while (j >= 0 && fd[order[j]] > kd) { order[j + 1] = order[j]; j--; }
            order[j + 1] = key;
        }
        for (int i = 0; i < count; i++) {
            int k = order[i];
            canvas.drawBitmapMesh(fb[k], 1, 1, fv[k], 0, null, 0, meshPaint);
        }

        if (running) postInvalidateDelayed(FRAME_MS);
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        running = true; lastFrame = 0;
        postInvalidateDelayed(FRAME_MS);
    }

    @Override protected void onDetachedFromWindow() {
        running = false;
        super.onDetachedFromWindow();
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        boolean was = running;
        running = hasFocus && isAttachedToWindow();
        if (running && !was) { lastFrame = 0; postInvalidateDelayed(FRAME_MS); }
    }
}
