package git.artdeell.mojo.flame;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;

/** Tiny view that draws the face + hat layer of a skin (pixel crisp). */
public class SkinHeadView extends View {
    private final Paint paint = new Paint();
    private final Rect src = new Rect();
    private final RectF dst = new RectF();
    private Bitmap skin;

    public SkinHeadView(Context c) { this(c, null); }

    public SkinHeadView(Context c, AttributeSet a) {
        super(c, a);
        paint.setFilterBitmap(false);
    }

    public void setSkin(Bitmap b) {
        skin = (b != null && b.getWidth() == 64 && b.getHeight() >= 32) ? b : null;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (skin == null) return;
        float s = Math.min(getWidth(), getHeight());
        float pad = s * 0.0f;
        src.set(8, 8, 16, 16);
        dst.set(pad, pad, s - pad, s - pad);
        canvas.drawBitmap(skin, src, dst, paint);
        src.set(40, 8, 48, 16);
        float e = s * 0.06f;
        dst.set(-e, -e, s + e, s + e);
        canvas.drawBitmap(skin, src, dst, paint);
    }
}
