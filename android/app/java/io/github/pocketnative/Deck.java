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

    Deck(Context context) {
        super(context);
        Theme.load(context);
        density = context.getResources().getDisplayMetrics().density;
        scene = new Scene(Theme.reading(), Theme.strong(), Theme.heading(), Theme.data());
        setBackgroundColor(Theme.PANEL);
    }

    /** the picture asked for, moved to from the one shown. */
    void show(Scene.Model model) {
        before = now;
        now = model;
        now.density = density;
        changed = SystemClock.uptimeMillis();
        setContentDescription(model.title + (model.value.isEmpty() ? "" : ", " + model.value) + ". " + model.text);
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (now == null || getWidth() == 0 || getHeight() == 0) {
            return;
        }
        long time = SystemClock.uptimeMillis();
        float along = Math.min(1, (time - changed) / (float) MOVE), mix = 1 - (1 - along) * (1 - along) * (1 - along);
        if (now.since > 0) {
            now.seconds = (time - now.since) / 1000;
            now.phase = time % 1200 / 1200f;
        }
        canvas.save();
        canvas.scale(density, density);
        scene.draw(canvas, now, before, mix, getWidth() / density, getHeight() / density);
        canvas.restore();
        if (along < 1) {
            postInvalidateOnAnimation();
        } else if (now.since > 0) {
            // four times a second: the processor is the build's
            postInvalidateDelayed(250);
        }
    }
}
