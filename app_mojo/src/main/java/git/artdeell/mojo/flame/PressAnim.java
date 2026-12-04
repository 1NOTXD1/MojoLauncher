package git.artdeell.mojo.flame;

import android.view.MotionEvent;
import android.view.View;
import android.view.animation.OvershootInterpolator;

/** Gives buttons a tactile press animation (shrinks, then springs back). */
public final class PressAnim {
    private PressAnim() {}

    private static final View.OnTouchListener LISTENER = (v, e) -> {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                v.animate().scaleX(0.92f).scaleY(0.92f).setDuration(90).setInterpolator(null).start();
                break;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                v.animate().scaleX(1f).scaleY(1f).setDuration(260).setInterpolator(new OvershootInterpolator(3.2f)).start();
                break;
        }
        return false;
    };

    public static void attach(View... views) {
        for (View v : views) if (v != null) v.setOnTouchListener(LISTENER);
    }
}
