package io.github.pocketnative;

import android.view.Choreographer;

/**
 * The going from one tab to another, as one motion for all that moves with it:
 * the glass on the tab bar, the pages, the deck. A spring that doesn't swing:
 * it sets off gently, slows as it arrives, and sent elsewhere on the way it
 * turns from where it is at the speed it has. A frame that comes late moves it
 * no further than one in time, so a slow one is a pause and not a jump.
 */
final class Glide implements Choreographer.FrameCallback {
    interface Moved {
        /** where it is, in tabs from the first, and whether it's still going. */
        void at(float at, boolean going);
    }

    /** how stiff: most of the way in a quarter of a second. */
    private static final float PULL = 15;
    private static final float LONGEST = 0.034f;

    private final Moved moved;
    private float at, speed;
    private int to;
    private long last;
    private boolean going;

    Glide(int at, Moved moved) {
        this.at = to = at;
        this.moved = moved;
    }

    float at() {
        return at;
    }

    boolean going() {
        return going;
    }

    void go(int to, boolean smoothly) {
        this.to = to;
        if (!smoothly || !android.animation.ValueAnimator.areAnimatorsEnabled()) {
            at = to;
            speed = 0;
            going = false;
            Choreographer.getInstance().removeFrameCallback(this);
            moved.at(at, false);
        } else if (!going && at != to) {
            going = true;
            // the first frame lays the page out and doesn't count
            last = 0;
            Choreographer.getInstance().postFrameCallback(this);
        }
    }

    @Override
    public void doFrame(long time) {
        if (!going) {
            return;
        }
        float passed = last == 0 ? 0 : Math.min(LONGEST, (time - last) / 1e9f);
        last = time;
        step(passed);
        if (Math.abs(at - to) < 0.0012f && Math.abs(speed) < 0.03f) {
            at = to;
            speed = 0;
            going = false;
        } else {
            Choreographer.getInstance().postFrameCallback(this);
        }
        moved.at(at, going);
    }

    /** the spring worked out for so many seconds on. */
    private void step(float passed) {
        float off = at - to, push = speed + PULL * off, fade = (float) Math.exp(-PULL * passed);
        at = to + (off + push * passed) * fade;
        speed = (push - PULL * (off + push * passed)) * fade;
    }
}
