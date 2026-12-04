package git.artdeell.mojo.flame;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;

/** Rounded head icon: face + hat layer of a skin, pixel crisp. */
public class SkinHeadView extends View {
    private final Paint paint = new Paint();
    private final Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint rim = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Rect src = new Rect();
    private final RectF dst = new RectF();
    private final Path clip = new Path();
    private Bitmap skin;

    public SkinHeadView(Context c) { this(c, null); }

    public SkinHeadView(Context c, AttributeSet a) {
        super(c, a);
        paint.setFilterBitmap(false);
        bg.setColor(0xFF1B1F29);
        rim.setStyle(Paint.Style.STROKE);
        rim.setColor(0x66FFFFFF);
        rim.setStrokeWidth(1.5f);
    }

    public void setSkin(Bitmap b) {
        skin = (b != null && b.getWidth() == 64 && b.getHeight() >= 32) ? b : null;
        invalidate();
    }

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        float r = Math.min(w, h) * 0.26f;
        clip.reset();
        clip.addRoundRect(new RectF(0, 0, w, h), r, r, Path.Direction.CW);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        int w = getWidth(), h = getHeight();
        canvas.save();
        canvas.clipPath(clip);
        canvas.drawRect(0, 0, w, h, bg);
        if (skin != null) {
            dst.set(0, 0, w, h);
            src.set(8, 8, 16, 16);
            canvas.drawBitmap(skin, src, dst, paint);
            src.set(40, 8, 48, 16);
            canvas.drawBitmap(skin, src, dst, paint);   // hat layer, same size (no inflation)
        }
        canvas.restore();
        float r = Math.min(w, h) * 0.26f;
        canvas.drawRoundRect(0.75f, 0.75f, w - 0.75f, h - 0.75f, r, r, rim);
    }
}
