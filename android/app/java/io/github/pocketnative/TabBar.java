package io.github.pocketnative;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * The band along the top of the controls: L and R at its ends, the tabs
 * between them, and the open one cut out of it, joined to the page under it.
 * Going to another tab slides the cut-out there, in step with the pages.
 */
final class TabBar extends LinearLayout {
    /** how long going to another tab takes, for the pages and the deck too. */
    static final int SLIDE = 280;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final LinearLayout[] tabs;
    private final float density;
    /** the open tab, and where the cut-out is, between tabs on its way. */
    private int open;
    private float at;
    private ValueAnimator moving;

    TabBar(Context context, String[] names, String[] pictures, View.OnClickListener[] actions) {
        super(context);
        density = context.getResources().getDisplayMetrics().density;
        setOrientation(HORIZONTAL);
        setGravity(Gravity.CENTER_VERTICAL);
        setWillNotDraw(false);
        addView(Theme.glyph(context, "L", false, Theme.ON_BAND), end(10, 12));
        tabs = new LinearLayout[names.length];
        for (int i = 0; i < names.length; i++) {
            LinearLayout tab = new LinearLayout(context);
            tab.setGravity(Gravity.CENTER);
            // clear of the cut-out's edge over it
            tab.setPadding(Theme.dp(context, 6), Theme.dp(context, 7), Theme.dp(context, 6), 0);
            tab.setBackground(Theme.tab(context));
            tab.setFocusable(true);
            tab.setClickable(true);
            tab.setOnClickListener(actions[i]);
            tab.setContentDescription(names[i]);
            ImageView picture = new ImageView(context);
            picture.setImageDrawable(Theme.plainPictogram(context, pictures[i], 17, Theme.TEXT));
            LinearLayout.LayoutParams pictureParams = new LinearLayout.LayoutParams(Theme.dp(context, 17), Theme.dp(context, 17));
            pictureParams.rightMargin = Theme.dp(context, 8);
            tab.addView(picture, pictureParams);
            TextView name = Theme.wide(new TextView(context), 16, true);
            name.setText(names[i]);
            name.setTextColor(Theme.TEXT);
            name.setMaxLines(1);
            tab.addView(name);
            tabs[i] = tab;
            addView(tab, new LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1));
        }
        addView(Theme.glyph(context, "R", false, Theme.ON_BAND), end(12, 10));
        shade();
    }

    private LayoutParams end(int left, int right) {
        LayoutParams params = new LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, Theme.dp(getContext(), 20));
        params.setMargins(Theme.dp(getContext(), left), 0, Theme.dp(getContext(), right), 0);
        return params;
    }

    /** something between the tabs and R. */
    void beforeEnd(View view, LayoutParams params) {
        addView(view, getChildCount() - 1, params);
    }

    int count() {
        return tabs.length;
    }

    void press(int tab) {
        tabs[tab].performClick();
    }

    /** a tab opened: the cut-out goes to it, or is there at once. */
    void open(int tab, boolean slide) {
        if (tab == open && (moving != null || at == tab)) {
            return;
        }
        open = tab;
        if (moving != null) {
            moving.cancel();
            moving = null;
        }
        if (!slide || !ValueAnimator.areAnimatorsEnabled()) {
            at = tab;
            shade();
            return;
        }
        moving = ValueAnimator.ofFloat(at, tab);
        moving.setDuration(SLIDE);
        moving.setInterpolator(new DecelerateInterpolator(1.5f));
        ValueAnimator mine = moving;
        moving.addUpdateListener(value -> {
            at = (Float) value.getAnimatedValue();
            if (value.getAnimatedFraction() >= 1 && moving == mine) {
                moving = null;
            }
            shade();
        });
        moving.start();
    }

    /** the tabs as bright as the cut-out is near them. */
    private void shade() {
        for (int i = 0; i < tabs.length; i++) {
            float near = Math.max(0, 1 - Math.abs(at - i));
            for (int part = 0; part < tabs[i].getChildCount(); part++) {
                tabs[i].getChildAt(part).setAlpha(0.8f + 0.2f * near);
            }
            tabs[i].setSelected(i == open);
        }
        invalidate();
    }

    @Override
    protected void onSizeChanged(int w, int h, int wasW, int wasH) {
        super.onSizeChanged(w, h, wasW, wasH);
        // the pictograms go before the names are cut short
        boolean room = (w / density - 90) / tabs.length >= 104;
        for (LinearLayout tab : tabs) {
            View picture = tab.getChildAt(0);
            post(() -> picture.setVisibility(room ? VISIBLE : GONE));
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int from = (int) Math.floor(at), to = Math.min(tabs.length - 1, from + 1);
        float along = at - from;
        float left = tabs[from].getLeft() + (tabs[to].getLeft() - tabs[from].getLeft()) * along;
        float right = tabs[from].getRight() + (tabs[to].getRight() - tabs[from].getRight()) * along;
        Scene.band(canvas, paint, getWidth(), getHeight(), left, right, density);
    }
}
