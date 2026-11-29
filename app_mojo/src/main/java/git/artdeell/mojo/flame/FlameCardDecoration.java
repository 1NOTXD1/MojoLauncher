package git.artdeell.mojo.flame;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

/** Draws every list row as a rounded glass card (used by the settings screens). */
public class FlameCardDecoration extends RecyclerView.ItemDecoration {
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final float radius;
    private final int inset, gap;

    public FlameCardDecoration(Context c) {
        float d = c.getResources().getDisplayMetrics().density;
        radius = 14 * d;
        inset = (int) (8 * d);
        gap = (int) (5 * d);
        fill.setColor(0xFF17171B);
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeWidth(d);
        stroke.setColor(0xFF2E2E36);
    }

    @Override
    public void getItemOffsets(@NonNull Rect out, @NonNull View v, @NonNull RecyclerView p, @NonNull RecyclerView.State s) {
        out.set(inset, 0, inset, gap);
    }

    @Override
    public void onDraw(@NonNull Canvas c, @NonNull RecyclerView parent, @NonNull RecyclerView.State state) {
        for (int i = 0; i < parent.getChildCount(); i++) {
            View v = parent.getChildAt(i);
            rect.set(v.getLeft(), v.getTop() + v.getTranslationY(), v.getRight(), v.getBottom() + v.getTranslationY());
            c.drawRoundRect(rect, radius, radius, fill);
            c.drawRoundRect(rect, radius, radius, stroke);
        }
    }
}
