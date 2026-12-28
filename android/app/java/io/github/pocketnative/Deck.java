package io.github.pocketnative;

import android.content.Context;
import android.graphics.Canvas;
import android.os.SystemClock;
import android.view.View;

/**
 * The deck: the picture over the controls, or beside them, or on the other
 * display. It shows Scene's drawing of whatever the controls are on, moving
 * from the one before to it, and keeps a build's moving parts moving.
 */
final class Deck extends View {
    /** how long a change takes, in milliseconds. */
    private static final int MOVE = 240;

    private final Scene scene;
    private final float density;
    private Scene.Model now, before;
    private long changed;
    /** which way the next picture comes in, or the one coming does; 0 for in place. */
    private int next, way;

    Deck(Context context) {
        super(context);
        Theme.load(context);
        density = context.getResources().getDisplayMetrics().density;
        scene = new Scene(Theme.reading(), Theme.strong(), Theme.heading(), Theme.data());
        setBackgroundColor(Theme.PANEL);
    }

    /** the picture asked for, moved to from the one shown. */
    void show(Scene.Model model) {
        long time = SystemClock.uptimeMillis();
        if (next == 0 && way != 0 && time - changed < TabBar.SLIDE) {
            // on its way in: it goes on, as it is now
            now = model;
        } else {
            before = now;
            now = model;
            way = before == null || !android.animation.ValueAnimator.areAnimatorsEnabled() ? 0 : next;
            changed = time;
        }
        next = 0;
        now.density = density;
        setContentDescription(model.title + (model.value.isEmpty() ? "" : ", " + model.value) + ". " + model.text);
        invalidate();
    }

    /** the next picture comes in from a side, 1 for the right, in step with the controls' pages. */
    void slide(int from) {
        next = from;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (now == null || getWidth() == 0 || getHeight() == 0) {
            return;
        }
        long time = SystemClock.uptimeMillis();
        float along = Math.min(1, (time - changed) / (float) (way != 0 ? TabBar.SLIDE : MOVE)), mix = 1 - (1 - along) * (1 - along) * (1 - along);
        if (now.since > 0) {
            now.seconds = (time - now.since) / 1000;
            now.phase = time % 1200 / 1200f;
        }
        canvas.save();
        canvas.scale(density, density);
        float wide = getWidth() / density, high = getHeight() / density;
        if (way != 0 && along < 1) {
            canvas.save();
            canvas.translate(-way * wide * mix, 0);
            scene.draw(canvas, before, null, 1, wide, high);
            canvas.restore();
            canvas.translate(way * wide * (1 - mix), 0);
            canvas.clipRect(0, 0, wide, high);
            scene.draw(canvas, now, null, 1, wide, high);
        } else {
            scene.draw(canvas, now, way != 0 ? null : before, mix, wide, high);
        }
        canvas.restore();
        if (along < 1) {
            postInvalidateOnAnimation();
        } else if (now.since > 0) {
            // four times a second: the processor is the build's
            postInvalidateDelayed(250);
        }
    }
}
