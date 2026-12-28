package io.github.pocketnative;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.util.TypedValue;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;

/**
 * The tabs along the foot of the controls, between L and R, in one of the ways
 * Scene draws them. Where the open one's mark is, Glide says.
 */
final class TabBar extends View {
    interface Picked {
        /** a tab; one past either end for L and R there. */
        void picked(int tab);
    }

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final String[] names, pictures;
    private final Picked picked;
    private final float density, type;
    private int open, style;
    private float at;

    TabBar(Context context, String[] names, String[] pictures, int style, Picked picked) {
        super(context);
        this.names = names;
        this.pictures = pictures;
        this.style = style;
        this.picked = picked;
        density = context.getResources().getDisplayMetrics().density;
        type = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 12, context.getResources().getDisplayMetrics());
        setFocusable(true);
        setDefaultFocusHighlightEnabled(false);
    }

    void style(int style) {
        this.style = style;
        invalidate();
    }

    /** the tab that's open, whether or not the mark is there yet. */
    void open(int tab) {
        open = tab;
        setContentDescription("Tabs. " + names[tab] + " is open");
    }

    void place(float at) {
        this.at = at;
        invalidate();
    }

    @Override
    public boolean onKeyDown(int code, KeyEvent event) {
        int to = open + (code == KeyEvent.KEYCODE_DPAD_RIGHT ? 1 : code == KeyEvent.KEYCODE_DPAD_LEFT ? -1 : 0);
        if (to != open) {
            if (to >= 0 && to < names.length) {
                picked.picked(to);
            }
            return true;
        }
        return super.onKeyDown(code, event);
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (event.getActionMasked() == MotionEvent.ACTION_DOWN) {
            float x = event.getX();
            if (style == 2) {
                // a dial: either side of the middle is the one next to it
                float half = Math.min(getWidth() * 0.16f, 80 * density), off = x - getWidth() / 2f;
                if (Math.abs(off) > half) {
                    picked.picked(open + (off > 0 ? 1 : -1));
                }
                return true;
            }
            int on = -1;
            for (int i = 0; i < names.length; i++) {
                float[] sides = Scene.tabSides(style, i, names.length, at, getWidth(), density);
                on = x >= sides[0] && x < sides[1] ? i : on;
            }
            picked.picked(on >= 0 ? on : x < getWidth() / 2f ? open - 1 : open + 1);
        }
        return true;
    }

    @Override
    protected void onFocusChanged(boolean gained, int direction, android.graphics.Rect from) {
        super.onFocusChanged(gained, direction, from);
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        Scene.tabs(canvas, paint, style, Theme.heading(), Theme.data(), names, pictures, at, isFocused(), getWidth(), getHeight(), density, type);
    }
}
