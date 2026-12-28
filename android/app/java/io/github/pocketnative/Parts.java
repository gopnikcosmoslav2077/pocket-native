package io.github.pocketnative;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.animation.DecelerateInterpolator;

/**
 * The launcher's views, all drawn by Flood in whatever colours the screens
 * have as they're drawn: a change of colour needs them drawn again, never made
 * again.
 */
final class Parts {
    private Parts() {
    }

    /** where a view is laid out in its window, wherever it's slid or scrolled to: the weave goes on over it from there. */
    static int[] spot(View view) {
        int x = 0, y = 0;
        for (View at = view; at != null; at = at.getParent() instanceof View ? (View) at.getParent() : null) {
            x += at.getLeft();
            y += at.getTop();
        }
        return new int[] {x, y};
    }

    /** a view on the denim, drawn in dp, with places in it to press. */
    abstract static class Cloth extends View {
        final Flood flood;
        final float density;
        final Flood.Hits hits = new Flood.Hits();
        /** what a finger is on. */
        String pressed;
        /** whether it covers its place whole, the weave over all of it; else it's drawn on the cloth behind. */
        boolean whole = true;

        Cloth(Context context) {
            super(context);
            Theme.load(context);
            density = context.getResources().getDisplayMetrics().density;
            flood = new Flood(density);
        }

        abstract void paint(Canvas canvas, float w, float h);

        void press(String what) {
        }

        @Override
        protected void onDraw(Canvas canvas) {
            if (whole) {
                canvas.drawColor(Theme.BG);
            }
            canvas.save();
            canvas.scale(density, density);
            paint(canvas, getWidth() / density, getHeight() / density);
            canvas.restore();
            if (whole) {
                int[] at = spot(this);
                flood.denim(canvas, at[0], at[1], getWidth(), getHeight());
            }
        }

        @Override
        public boolean onTouchEvent(MotionEvent event) {
            String on = hits.find(event.getX() / density, event.getY() / density);
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    pressed = on;
                    invalidate();
                    return on != null;
                case MotionEvent.ACTION_UP:
                    String was = pressed;
                    pressed = null;
                    invalidate();
                    if (was != null && was.equals(on)) {
                        playSoundEffect(android.view.SoundEffectConstants.CLICK);
                        press(was);
                    }
                    return true;
                case MotionEvent.ACTION_CANCEL:
                    pressed = null;
                    invalidate();
                    return true;
                default:
                    return true;
            }
        }
    }

    /** a number on its way to another, drawn as it goes. */
    static final class Going {
        private final View view;
        private ValueAnimator moving;
        float at;

        Going(View view) {
            this.view = view;
        }

        void to(float there, boolean slide, int time) {
            if (moving != null) {
                moving.cancel();
                moving = null;
            }
            if (!slide || !ValueAnimator.areAnimatorsEnabled() || view.getWidth() == 0) {
                at = there;
                view.invalidate();
                return;
            }
            moving = ValueAnimator.ofFloat(at, there);
            moving.setDuration(time);
            moving.setInterpolator(new DecelerateInterpolator(1.6f));
            moving.addUpdateListener(value -> {
                at = (Float) value.getAnimatedValue();
                view.invalidate();
            });
            moving.start();
        }
    }

    /** what a strip or its words were pressed for. */
    interface Did {
        void did(String what);
    }

    interface Stepped {
        void to(int which);
    }

    /**
     * the games as a strip hanging from the hinge, the chosen one at the
     * middle, and what can be done with it under them. Left and right go
     * through them, a finger drags them along.
     */
    static final class Games extends Cloth {
        final Flood.Shelf shelf = new Flood.Shelf();
        private final Going going = new Going(this);
        private final Stepped chose;
        private final Did did;
        private final int slop;
        /** the one chosen; shelf.icons.size() for the plus. */
        int chosen;
        private float downX, downAt;
        private boolean dragging, held;
        private final Runnable hold = () -> {
            if (!dragging && String.valueOf(chosen).equals(pressed) && shelf.actions.length > 0) {
                held = true;
                pressed = null;
                performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS);
                action("Y");
            }
        };

        Games(Context context, Stepped chose, Did did) {
            super(context);
            this.chose = chose;
            this.did = did;
            slop = ViewConfiguration.get(context).getScaledTouchSlop();
            setFocusable(true);
            setFocusableInTouchMode(true);
            setDefaultFocusHighlightEnabled(false);
        }

        /** a game chosen: the strip goes to it. */
        void go(int which, boolean slide) {
            chosen = which;
            going.to(which, slide && Math.abs(which - going.at) < 12, 220);
        }

        @Override
        void paint(Canvas canvas, float w, float h) {
            shelf.at = going.at;
            flood.shelf(canvas, shelf, pressed, w, h, hits);
        }

        private void step(int by) {
            int to = chosen + by;
            if (!shelf.none && to >= 0 && to <= shelf.icons.size()) {
                go(to, true);
                chose.to(to);
            }
        }

        /** does what one of its keys does. */
        void action(String key) {
            did.did(key);
        }

        @Override
        void press(String what) {
            if (what.equals(shelf.play)) {
                action("A");
                return;
            }
            for (String each : shelf.actions) {
                if (each.endsWith("=" + what)) {
                    action(each.substring(0, 1));
                    return;
                }
            }
            if (!Character.isDigit(what.charAt(0))) {
                // words that changed under the finger
                return;
            }
            int which = Integer.parseInt(what);
            if (which == chosen) {
                action("A");
            } else {
                step(which - chosen);
            }
        }

        @Override
        public boolean onTouchEvent(MotionEvent event) {
            float side = flood.big(Math.min(getHeight() / density * 0.44f, getWidth() / density * 0.38f)) / 2 * density;
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    downX = event.getX();
                    downAt = going.at;
                    dragging = held = false;
                    super.onTouchEvent(event);
                    postDelayed(hold, ViewConfiguration.getLongPressTimeout());
                    return true;
                case MotionEvent.ACTION_MOVE:
                    if (!dragging && !shelf.none && Math.abs(event.getX() - downX) > slop) {
                        dragging = true;
                        pressed = null;
                        removeCallbacks(hold);
                    }
                    if (dragging) {
                        going.to(Math.max(0, Math.min(shelf.icons.size(), downAt - (event.getX() - downX) / side)), false, 0);
                        int near = Math.round(going.at);
                        if (near != chosen) {
                            chosen = near;
                            chose.to(near);
                        }
                    }
                    return true;
                default:
                    removeCallbacks(hold);
                    if (dragging) {
                        dragging = false;
                        go(chosen, true);
                        return true;
                    }
                    return held || super.onTouchEvent(event);
            }
        }

        @Override
        public boolean onKeyDown(int code, KeyEvent event) {
            switch (code) {
                case KeyEvent.KEYCODE_DPAD_LEFT:
                case KeyEvent.KEYCODE_DPAD_RIGHT:
                    step(code == KeyEvent.KEYCODE_DPAD_RIGHT ? 1 : -1);
                    return true;
                case KeyEvent.KEYCODE_BUTTON_A:
                case KeyEvent.KEYCODE_DPAD_CENTER:
                case KeyEvent.KEYCODE_ENTER:
                    if (event.getRepeatCount() == 0) {
                        action("A");
                    }
                    return true;
                default:
                    return super.onKeyDown(code, event);
            }
        }
    }

    /** the build going on, or how it came out. */
    static final class Building extends Cloth {
        private final Runnable more;
        private Scene.Model model;

        Building(Context context, Runnable more) {
            super(context);
            this.more = more;
        }

        void show(Scene.Model model) {
            this.model = model;
            setContentDescription(model.title);
            invalidate();
        }

        @Override
        void paint(Canvas canvas, float w, float h) {
            if (model == null) {
                return;
            }
            if (model.since > 0) {
                model.seconds = (android.os.SystemClock.uptimeMillis() - model.since) / 1000;
                postInvalidateDelayed(1000);
            }
            flood.progress(canvas, model, pressed, w, h, hits);
        }

        @Override
        void press(String what) {
            more.run();
        }
    }

    /** the tabs along the foot: three words, L and R. */
    static final class Tabs extends Cloth {
        /** how long going to another tab takes, for the pages and the deck too. */
        static final int SLIDE = 280;

        private String[] names;
        private final Did did;
        private final Going going = new Going(this);
        private int open;

        Tabs(Context context, String[] names, Did did) {
            super(context);
            this.names = names;
            this.did = did;
            setFocusable(true);
            setDefaultFocusHighlightEnabled(false);
        }

        void names(String... names) {
            this.names = names;
            invalidate();
        }

        void open(int tab, boolean slide) {
            open = tab;
            setContentDescription(names[tab]);
            going.to(tab, slide, SLIDE);
        }

        @Override
        void paint(Canvas canvas, float w, float h) {
            flood.tabs(canvas, names, going.at, isFocused(), w, h, hits);
        }

        @Override
        void press(String what) {
            did.did(what);
        }

        @Override
        protected void onFocusChanged(boolean on, int way, android.graphics.Rect from) {
            super.onFocusChanged(on, way, from);
            invalidate();
        }

        @Override
        public boolean onKeyDown(int code, KeyEvent event) {
            if (code == KeyEvent.KEYCODE_DPAD_LEFT || code == KeyEvent.KEYCODE_DPAD_RIGHT) {
                did.did(code == KeyEvent.KEYCODE_DPAD_RIGHT ? "R" : "L");
                return true;
            }
            return super.onKeyDown(code, event);
        }
    }

    /**
     * a line of a page: a setting and what it's set to, changed with left and
     * right, or something to open or do. Solid ink while it's the one.
     */
    static final class Row extends Cloth {
        final String name;
        String value, about = "";
        /** a setting's choices, null for a line that isn't one, their pictures where they have some, and the one set. */
        String[] labels, pictures;
        int at = -1;
        private Stepped stepped;
        private View.OnClickListener open;

        Row(Context context, String name, String value, View.OnClickListener open) {
            super(context);
            whole = false;
            this.name = name;
            this.value = value;
            this.open = open;
            setFocusable(true);
            setFocusableInTouchMode(true);
            setDefaultFocusHighlightEnabled(false);
            setClickable(true);
            setOnClickListener(v -> {
                if (this.open != null) {
                    this.open.onClick(this);
                } else if (labels != null && isEnabled()) {
                    set((at + 1) % labels.length);
                }
            });
            says();
        }

        /** a setting: its choices and what taking one does. */
        Row choices(String[] labels, String[] pictures, int at, Stepped stepped) {
            this.labels = labels;
            this.pictures = pictures;
            this.stepped = stepped;
            show(at);
            return this;
        }

        private void show(int which) {
            at = which;
            value = at < 0 || at >= labels.length ? "Automatic" : labels[at];
            says();
        }

        void set(int which) {
            if (which != at && which >= 0 && which < labels.length) {
                show(which);
                stepped.to(which);
            }
        }

        private void says() {
            setContentDescription(name + (value.isEmpty() ? "" : ", " + value));
            invalidate();
        }

        void value(String now) {
            value = now;
            says();
        }

        void about(String words) {
            about = words;
            requestLayout();
        }

        @Override
        protected void onMeasure(int wide, int high) {
            int w = View.MeasureSpec.getSize(wide);
            int lines = flood.rowLines(about, w / density);
            setMeasuredDimension(w, Math.round((44 + (lines > 0 ? 6 + 19 * lines : 0)) * density));
        }

        @Override
        void paint(Canvas canvas, float w, float h) {
            flood.row(canvas, name, value, about, isFocused(), isPressed(), labels != null && isEnabled(), isEnabled(), w, h);
        }

        @Override
        protected void drawableStateChanged() {
            super.drawableStateChanged();
            invalidate();
        }

        @Override
        public boolean onTouchEvent(MotionEvent event) {
            boolean had = isFocused(), press = plain.touch(event);
            // the first touch of a setting only goes to it; of anything else does it
            if (event.getActionMasked() == MotionEvent.ACTION_UP && !had && isFocused() && labels == null) {
                performClick();
            }
            return press;
        }

        private final Plain plain = new Plain(this);

        @Override
        public boolean onKeyDown(int code, KeyEvent event) {
            if (labels != null && isEnabled() && (code == KeyEvent.KEYCODE_DPAD_LEFT || code == KeyEvent.KEYCODE_DPAD_RIGHT)) {
                set(Math.max(0, Math.min(labels.length - 1, at + (code == KeyEvent.KEYCODE_DPAD_RIGHT ? 1 : -1))));
                return true;
            }
            return super.onKeyDown(code, event);
        }
    }

    /** a press on a whole view, let go of when it moves off to scroll the page. */
    private static final class Plain {
        private final View view;

        Plain(View view) {
            this.view = view;
        }

        boolean touch(MotionEvent event) {
            boolean on = event.getX() >= 0 && event.getY() >= 0 && event.getX() < view.getWidth() && event.getY() < view.getHeight();
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    view.setPressed(true);
                    return true;
                case MotionEvent.ACTION_UP:
                    boolean was = view.isPressed();
                    view.setPressed(false);
                    if (was && on) {
                        if (view.isFocused()) {
                            view.performClick();
                        } else {
                            view.requestFocus();
                        }
                    }
                    return true;
                case MotionEvent.ACTION_CANCEL:
                    view.setPressed(false);
                    return true;
                default:
                    if (!on) {
                        view.setPressed(false);
                    }
                    return true;
            }
        }
    }

    /** words on a page: a group's name, or a note. */
    static final class Said extends Cloth {
        private final String words;
        private final boolean heading;

        Said(Context context, String words, boolean heading) {
            super(context);
            whole = false;
            this.words = words;
            this.heading = heading;
            setContentDescription(words);
        }

        String words() {
            return words;
        }

        private float draw(Canvas canvas, float w) {
            float side = Math.max(0, (w - 520) / 2) + (w > 520 ? 18 : 16), size = heading ? 15 : 14;
            return flood.lines(canvas, words, heading ? Flood.heavy : Flood.reading, size, heading ? Theme.TEXT : Theme.QUIET, side, heading ? 34 : 24, w - 2 * side, 12, -1);
        }

        @Override
        protected void onMeasure(int wide, int high) {
            int w = View.MeasureSpec.getSize(wide);
            setMeasuredDimension(w, Math.round((draw(null, w / density) - 8) * density));
        }

        @Override
        void paint(Canvas canvas, float w, float h) {
            draw(canvas, w);
        }

        @Override
        public boolean onTouchEvent(MotionEvent event) {
            return false;
        }
    }

    /** a page's name, and the way back from it. */
    static final class Title extends Cloth {
        private final String words;
        private final Runnable back;

        Title(Context context, String words, Runnable back) {
            super(context);
            whole = false;
            this.words = words;
            this.back = back;
            setContentDescription("Back from " + words);
        }

        @Override
        protected void onMeasure(int wide, int high) {
            setMeasuredDimension(View.MeasureSpec.getSize(wide), Math.round(56 * density));
        }

        @Override
        void paint(Canvas canvas, float w, float h) {
            float side = Math.max(0, (w - 520) / 2) + (w > 520 ? 18 : 16);
            hits.clear();
            float key = flood.key(canvas, "B", side, h / 2 - 12, 24, pressed != null ? Theme.LIT_PRESSED : Theme.LIT, Theme.ON_LIT);
            flood.word(canvas, words, side + key + 12, h / 2 + 9, 25, w - 2 * side - key - 12, -1, Theme.TEXT);
            hits.add("Back", 0, 0, w, h);
        }

        @Override
        void press(String what) {
            back.run();
        }
    }

    /** the setting the D-pad is on: its choices as a strip, the one set in a word, and what that does. */
    static final class Head extends Cloth {
        private final Going going = new Going(this);
        private Row row;
        private String[] pictures = {null}, labels = {""};
        private String word = "", line = "";
        private float downX, downAt;
        private boolean dragging;

        Head(Context context) {
            super(context);
        }

        /** a row's own choices, or one picture for a row that has none. */
        void show(Row row, String picture, String word, String line) {
            boolean same = row == this.row && row != null && row.labels != null;
            this.row = row;
            boolean many = row != null && row.labels != null;
            labels = many ? row.labels : new String[] {""};
            pictures = many ? row.pictures != null ? row.pictures : new String[labels.length] : new String[] {picture};
            this.word = word;
            this.line = line;
            going.to(many ? Math.max(0, row.at) : 0, same, 200);
        }

        @Override
        void paint(Canvas canvas, float w, float h) {
            flood.head(canvas, pictures, labels, going.at, word, line, w, h, hits);
        }

        @Override
        void press(String what) {
            if (row != null && row.labels != null) {
                if (row.isEnabled()) {
                    row.set(Integer.parseInt(what));
                }
            } else if (row != null) {
                row.performClick();
            }
        }

        @Override
        public boolean onTouchEvent(MotionEvent event) {
            boolean many = row != null && row.labels != null && row.isEnabled();
            if (event.getActionMasked() == MotionEvent.ACTION_DOWN) {
                downX = event.getX();
                downAt = going.at;
                dragging = false;
            } else if (event.getActionMasked() == MotionEvent.ACTION_MOVE && many) {
                float side = Math.min(getHeight() * 0.56f * 0.667f, getWidth() * 0.17f);
                dragging |= Math.abs(event.getX() - downX) > side / 2;
                if (dragging) {
                    pressed = null;
                    row.set(Math.max(0, Math.min(labels.length - 1, Math.round(downAt - (event.getX() - downX) / side))));
                    return true;
                }
            } else if (event.getActionMasked() == MotionEvent.ACTION_UP && dragging) {
                return true;
            }
            super.onTouchEvent(event);
            return true;
        }
    }

    /** a game that can be built. */
    static final class Cover extends Cloth {
        Bitmap icon;
        String letters = "", tag = "";
        private boolean ticked;
        private final int side;
        private final Plain plain = new Plain(this);

        Cover(Context context, int side) {
            super(context);
            this.side = side;
            setFocusable(true);
            setFocusableInTouchMode(true);
            setDefaultFocusHighlightEnabled(false);
            setClickable(true);
        }

        void tick(boolean on) {
            ticked = on;
            invalidate();
        }

        @Override
        protected void onMeasure(int wide, int high) {
            setMeasuredDimension(side, side);
        }

        @Override
        void paint(Canvas canvas, float w, float h) {
            flood.cover(canvas, icon, letters, tag, ticked, isFocused(), w);
        }

        @Override
        protected void onFocusChanged(boolean on, int way, android.graphics.Rect from) {
            super.onFocusChanged(on, way, from);
            invalidate();
        }

        @Override
        public boolean onTouchEvent(MotionEvent event) {
            boolean had = isFocused(), press = plain.touch(event);
            if (event.getActionMasked() == MotionEvent.ACTION_UP && !had && isFocused()) {
                performClick();
            }
            return press;
        }
    }

    /** over the games to build: new ones or the ones here already, and how many of them there are. */
    static final class Modes extends Cloth {
        String first = "New", second = "Built", says = "";
        boolean again;
        private final Did did;

        Modes(Context context, Did did) {
            super(context);
            this.did = did;
            setFocusable(true);
            setDefaultFocusHighlightEnabled(false);
        }

        @Override
        protected void onMeasure(int wide, int high) {
            setMeasuredDimension(View.MeasureSpec.getSize(wide), Math.round(38 * density));
        }

        @Override
        void paint(Canvas canvas, float w, float h) {
            hits.clear();
            float x = 16, base = h / 2 + 6;
            for (int i = 0; i < 2; i++) {
                String word = i == 0 ? first : second;
                boolean open = again == (i == 1);
                float room = flood.measure(word, Flood.heavy, 17);
                flood.text(canvas, word, open ? Flood.heavy : Flood.reading, 17, open ? Theme.TEXT : Theme.QUIET, x, base, 300, -1);
                if (open && isFocused()) {
                    flood.line(canvas, x, base + 6, x + room, 2.5f);
                }
                hits.add(i == 0 ? "new" : "again", x - 16, 0, x + room + 10, h);
                x += room + 22;
            }
            flood.text(canvas, says, Flood.reading, 14, Theme.QUIET, w - 16, base - 1, w - x - 20, 1);
        }

        @Override
        void press(String what) {
            did.did(what);
        }

        @Override
        protected void onFocusChanged(boolean on, int way, android.graphics.Rect from) {
            super.onFocusChanged(on, way, from);
            invalidate();
        }

        @Override
        public boolean onKeyDown(int code, KeyEvent event) {
            if (code == KeyEvent.KEYCODE_DPAD_LEFT || code == KeyEvent.KEYCODE_DPAD_RIGHT) {
                did.did(code == KeyEvent.KEYCODE_DPAD_RIGHT ? "again" : "new");
                return true;
            }
            return super.onKeyDown(code, event);
        }
    }

    /** under the games to build: Start, and what the other keys do. */
    static final class Foot extends Cloth {
        String start = "", name = "";
        boolean ready;
        String[] actions = {};
        private final Did did;

        Foot(Context context, Did did) {
            super(context);
            this.did = did;
        }

        @Override
        void paint(Canvas canvas, float w, float h) {
            hits.clear();
            float size = Math.min(32, h * 0.36f), small = Math.max(14, Math.min(18, h * 0.2f)), base = h * 0.42f;
            if (!name.isEmpty()) {
                // no deck to name the game the D-pad is on
                flood.text(canvas, name, Flood.strong, 15, Theme.TEXT, w / 2, 18, w - 32, 0);
                size *= 0.8f;
                base = h * 0.54f;
            }
            if (ready) {
                flood.action(canvas, "START", start, w / 2, base, size, w - 40, pressed, hits);
            } else {
                flood.word(canvas, start, w / 2, base, size * 0.8f, w - 40, 0, Theme.TEXT);
            }
            flood.actions(canvas, actions, w / 2, h * 0.87f, small, w - 24, pressed, hits);
        }

        @Override
        void press(String what) {
            did.did(what);
        }
    }
}
