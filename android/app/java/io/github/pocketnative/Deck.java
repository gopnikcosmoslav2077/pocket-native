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
    static final int MOVE = 260;

    private final Scene scene;
    private final Flood flood;
    private final float density;
    private Scene.Model now, before;
    private long changed;
    /** which way the next picture comes in, or the one coming does; 0 for in place. */
    private int next, way;

    Deck(Context context) {
        super(context);
        Theme.load(context);
        density = context.getResources().getDisplayMetrics().density;
        scene = new Scene(Flood.reading, Flood.strong, Flood.middle, Flood.strong, density);
        flood = new Flood(density);
    }

    /** the picture asked for, moved to from the one shown. */
    void show(Scene.Model model) {
        long time = SystemClock.uptimeMillis();
        boolean same = now != null && now.kind.equals(model.kind) && now.title.equals(model.title) && now.poster == model.poster && next == 0;
        if (way != 0 && next == 0 && time - changed < Parts.Tabs.SLIDE || same && isPicture(model) && time - changed < MOVE) {
            // on its way in: it goes on, as it is now
            now = model;
        } else if (same && isPicture(model)) {
            // the same game, its picture ready or a word changed: nothing to move
            before = null;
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

    /** whether it's a game's poster, printed on the cloth: the weave goes over it. */
    private static boolean isPicture(Scene.Model m) {
        return "games".equals(m.kind) || "game".equals(m.kind) || "rom".equals(m.kind) || "built".equals(m.kind) || "building".equals(m.kind);
    }

    private void paint(Canvas canvas, Scene.Model model, Scene.Model was, float mix) {
        int[] at = Parts.spot(this);
        canvas.drawColor(Theme.BG);
        if (!isPicture(model)) {
            flood.denim(canvas, at[0], at[1], getWidth(), getHeight());
        }
        canvas.save();
        canvas.scale(density, density);
        scene.draw(canvas, model, was, mix, getWidth() / density, getHeight() / density);
        canvas.restore();
        if (isPicture(model)) {
            flood.denim(canvas, at[0], at[1], getWidth(), getHeight());
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (now == null || getWidth() == 0 || getHeight() == 0) {
            return;
        }
        long time = SystemClock.uptimeMillis();
        float along = Math.min(1, (time - changed) / (float) (way != 0 ? Parts.Tabs.SLIDE : MOVE)), mix = 1 - (1 - along) * (1 - along) * (1 - along);
        if (now.since > 0) {
            now.seconds = (time - now.since) / 1000;
            now.phase = time % 1200 / 1200f;
        }
        if (way != 0 && along < 1 && before != null) {
            int wide = getWidth();
            canvas.save();
            canvas.translate(-way * wide * mix, 0);
            canvas.clipRect(0, 0, wide, getHeight());
            paint(canvas, before, null, 1);
            canvas.restore();
            canvas.save();
            canvas.translate(way * wide * (1 - mix), 0);
            canvas.clipRect(0, 0, wide, getHeight());
            paint(canvas, now, null, 1);
            canvas.restore();
        } else {
            paint(canvas, now, way != 0 ? null : before, isPicture(now) ? along : mix);
        }
        if (along < 1) {
            postInvalidateOnAnimation();
        } else if (now.since > 0) {
            // once a second: the processor is the build's
            postInvalidateDelayed(1000);
        }
    }
}
