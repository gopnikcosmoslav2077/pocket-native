package io.github.pocketnative;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.BitmapShader;
import android.graphics.BlendMode;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.graphics.drawable.StateListDrawable;
import android.util.TypedValue;
import android.widget.TextView;

/**
 * Night Pocket, the launcher's look: dark denim, white stitching, a blue
 * flame for whatever acts. Colours, type and the parts every control is
 * drawn from, so that buttons, toggles, tabs and pickers match: cells set
 * into a dark frame, the chosen one lit and raised.
 *
 * Sizes are in dp and sp, so text is the same size on a 640x480 handheld as
 * on a phone; nothing is set smaller than the floors below.
 */
final class Theme {
    private Theme() {
    }

    // ---- colours, from the logo
    /** the background. */
    static final int NIGHT = 0xFF0D1420;
    /** the information panel, a shade lighter. */
    static final int PANEL = 0xFF0F1830;
    /** surfaces: rows and cards. */
    static final int POCKET = 0xFF121D3A;
    /** a cell in a frame, and lines. */
    static final int SEAM = 0xFF22345F;
    /** borders that need to show on a surface. */
    static final int LINE = 0xFF2C4170;
    /** the frame cells sit in. */
    static final int WELL = 0xFF070B14;
    /** the lit cell's lower edge. */
    static final int DENIM = 0xFF0047EF;
    /** whatever acts: Play, the chosen tab, an On. */
    static final int FLAME = 0xFF3798FF;
    /** text on flame. */
    static final int NAVY = 0xFF01104F;
    /** focus, stitching, highlights. */
    static final int ICE = 0xFF9ADBFE;
    /** text. */
    static final int SNOW = 0xFFEAF4FF;
    /** quiet text. */
    static final int MIST = 0xFF8FA3C7;
    /** help text, a step brighter than mist. */
    static final int HAZE = 0xFFB7C6E2;
    /** something needs you: an update, missing keys. Never decoration. */
    static final int SIGNAL = 0xFFFF5A1F;
    /** done, works. */
    static final int MINT = 0xFF7FE0AE;
    /** errors. */
    static final int ALERT = 0xFFFF8A80;

    // ---- type, in sp; the floors are BODY and LABEL
    static final int TITLE = 22;
    static final int TITLE_SMALL = 18;
    static final int NAME = 16;
    static final int BODY = 14;
    static final int HELP = 13;
    static final int LABEL = 11;

    private static Typeface body, medium, semibold, wide, wideBold, mono, monoMedium;

    /** the fonts, read once from res/font; the system's where one is missing. */
    static void load(Context context) {
        if (body != null) {
            return;
        }
        body = font(context, "barlow_regular", Typeface.DEFAULT);
        medium = font(context, "barlow_medium", body);
        semibold = font(context, "barlow_semibold", Typeface.DEFAULT_BOLD);
        wide = font(context, "barlow_semi_condensed_semibold", semibold);
        wideBold = font(context, "barlow_semi_condensed_bold", wide);
        mono = font(context, "jetbrains_mono_regular", Typeface.MONOSPACE);
        monoMedium = font(context, "jetbrains_mono_medium", mono);
    }

    private static Typeface font(Context context, String name, Typeface fallback) {
        // the build links resources without an R class, so by name
        int id = context.getResources().getIdentifier(name, "font", context.getPackageName());
        try {
            return id == 0 ? fallback : context.getResources().getFont(id);
        } catch (RuntimeException missing) {
            return fallback;
        }
    }

    static int dp(Context context, float value) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value, context.getResources().getDisplayMetrics()));
    }

    // ---- text styles

    /** reading text. */
    static <T extends TextView> T body(T view, int sp, int color) {
        view.setTypeface(body);
        view.setTextSize(TypedValue.COMPLEX_UNIT_SP, Math.max(HELP, sp));
        view.setTextColor(color);
        return view;
    }

    /** a name: a setting's, a game's in a list. */
    static <T extends TextView> T name(T view, int sp) {
        view.setTypeface(medium);
        view.setTextSize(TypedValue.COMPLEX_UNIT_SP, Math.max(BODY, sp));
        view.setTextColor(SNOW);
        return view;
    }

    /** titles and labels on controls: condensed capitals, like lettering on equipment. */
    static <T extends TextView> T wide(T view, int sp, boolean bold) {
        view.setTypeface(bold ? wideBold : wide);
        view.setTextSize(TypedValue.COMPLEX_UNIT_SP, Math.max(LABEL + 1, sp));
        view.setAllCaps(true);
        view.setLetterSpacing(0.06f);
        return view;
    }

    /** data: title IDs, versions, file names, section labels. */
    static <T extends TextView> T mono(T view, int sp, int color, boolean caps) {
        view.setTypeface(sp <= LABEL ? monoMedium : mono);
        view.setTextSize(TypedValue.COMPLEX_UNIT_SP, Math.max(LABEL, sp));
        view.setTextColor(color);
        view.setAllCaps(caps);
        view.setLetterSpacing(caps ? 0.1f : 0f);
        return view;
    }

    // ---- shapes

    static GradientDrawable box(Context context, int color, float radiusDp) {
        GradientDrawable box = new GradientDrawable();
        box.setColor(color);
        box.setCornerRadius(dp(context, radiusDp));
        return box;
    }

    static GradientDrawable outline(Context context, int fill, int stroke, float widthDp, float radiusDp) {
        GradientDrawable box = box(context, fill, radiusDp);
        box.setStroke(dp(context, widthDp), stroke);
        return box;
    }

    /** a stitched edge: white dashes, as on the pocket in the logo. */
    static GradientDrawable stitched(Context context, int stroke, float radiusDp) {
        GradientDrawable box = box(context, 0, radiusDp);
        box.setStroke(dp(context, 1.5f), stroke, dp(context, 5), dp(context, 4));
        return box;
    }

    /** the lit cell: flame with a deeper lower edge, raised like a pressed rocker's other side. */
    static Drawable lit(Context context) {
        LayerDrawable cell = new LayerDrawable(new Drawable[] {box(context, DENIM, 2), box(context, FLAME, 2)});
        cell.setLayerInset(1, 0, 0, 0, dp(context, 3));
        return cell;
    }

    /** a cell in a frame: the frame lit ice when a pad lands on it. */
    static Drawable framedCell(Context context) {
        int pad = dp(context, 3);
        LayerDrawable normal = new LayerDrawable(new Drawable[] {box(context, WELL, 4), box(context, SEAM, 2)});
        normal.setLayerInset(1, pad, pad, pad, pad);
        LayerDrawable focused = new LayerDrawable(new Drawable[] {box(context, ICE, 4), box(context, SEAM, 2)});
        focused.setLayerInset(1, pad, pad, pad, pad);
        LayerDrawable pressed = new LayerDrawable(new Drawable[] {box(context, WELL, 4), lit(context)});
        pressed.setLayerInset(1, pad, pad, pad, pad);
        StateListDrawable states = new StateListDrawable();
        states.addState(new int[] {android.R.attr.state_pressed}, pressed);
        states.addState(new int[] {android.R.attr.state_selected}, pressed);
        states.addState(new int[] {android.R.attr.state_focused}, focused);
        states.addState(new int[] {}, normal);
        return states;
    }

    /** a cell inside a frame another view draws: lit when chosen or pressed, ringed ice when focused. */
    static Drawable cell(Context context) {
        StateListDrawable states = new StateListDrawable();
        states.addState(new int[] {android.R.attr.state_pressed}, lit(context));
        states.addState(new int[] {android.R.attr.state_selected}, lit(context));
        states.addState(new int[] {android.R.attr.state_focused}, outline(context, SEAM, ICE, 2, 2));
        states.addState(new int[] {}, box(context, SEAM, 2));
        return states;
    }

    /** text that turns navy on a lit cell. */
    static ColorStateList cellText() {
        return new ColorStateList(new int[][] {
            {android.R.attr.state_pressed}, {android.R.attr.state_selected}, {-android.R.attr.state_enabled}, {}},
            new int[] {NAVY, NAVY, MIST, SNOW});
    }

    /** quiet text that turns navy on a lit cell: unchosen tabs and choices. */
    static ColorStateList quietCellText() {
        return new ColorStateList(new int[][] {
            {android.R.attr.state_pressed}, {android.R.attr.state_selected}, {}},
            new int[] {NAVY, NAVY, MIST});
    }

    /** a row or tile's highlight: nothing, a surface ringed ice when focused or pressed. */
    static Drawable highlight(Context context, int normal) {
        Drawable lit = outline(context, POCKET, ICE, 2, 4);
        StateListDrawable states = new StateListDrawable();
        states.addState(new int[] {android.R.attr.state_pressed}, lit);
        states.addState(new int[] {android.R.attr.state_focused}, lit);
        states.addState(new int[] {android.R.attr.state_selected}, lit);
        states.addState(new int[] {}, box(context, normal, 4));
        return states;
    }

    /** a small key glyph block, as on the split buttons: A, Y, L, R. */
    static TextView key(Context context, String letter, boolean primary) {
        TextView key = new TextView(context);
        mono(key, LABEL + 1, primary ? FLAME : MIST, false);
        key.setText(letter);
        key.setGravity(android.view.Gravity.CENTER);
        key.setBackground(box(context, SEAM, 2));
        key.setDuplicateParentStateEnabled(false);
        return key;
    }

    /** a tick box: flame when ticked, the label in Barlow. */
    static void check(android.widget.CompoundButton box, int color, int sp) {
        box.setTypeface(body);
        box.setTextSize(TypedValue.COMPLEX_UNIT_SP, Math.max(BODY, sp));
        box.setTextColor(color);
        box.setButtonTintList(new ColorStateList(new int[][] {{android.R.attr.state_checked}, {}}, new int[] {FLAME, MIST}));
    }

    /** a progress bar: flame on a seam track. */
    static void bar(android.widget.ProgressBar bar) {
        bar.setProgressTintList(ColorStateList.valueOf(FLAME));
        bar.setProgressBackgroundTintList(ColorStateList.valueOf(SEAM));
        bar.setIndeterminateTintList(ColorStateList.valueOf(FLAME));
    }

    // ---- surfaces

    private static Bitmap grain;

    /** the background: night, a faint drafting grid and a little film grain. */
    static Drawable background(Context context, int color) {
        if (grain == null) {
            int id = context.getResources().getIdentifier("pn_grain", "drawable", context.getPackageName());
            if (id != 0) {
                BitmapFactory.Options options = new BitmapFactory.Options();
                options.inScaled = false;
                grain = BitmapFactory.decodeResource(context.getResources(), id, options);
            }
        }
        return new Paper(color, dp(context, 24), grain);
    }

    /** the information panel's crop marks, the corners of a drawing. */
    static Drawable cropMarks(Context context) {
        return new CropMarks(dp(context, 6), dp(context, 12), Math.max(1, dp(context, 1)));
    }

    private static final class Paper extends Drawable {
        private final int color, step;
        private final Paint fill = new Paint(), line = new Paint(), noise = new Paint();

        Paper(int color, int step, Bitmap grain) {
            this.color = color;
            this.step = Math.max(8, step);
            line.setColor(0x0F9ADBFE);
            line.setStrokeWidth(1);
            fill.setColor(color);
            if (grain != null) {
                noise.setShader(new BitmapShader(grain, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT));
                noise.setAlpha(26);
                noise.setBlendMode(BlendMode.SCREEN);
            }
        }

        @Override
        public void draw(Canvas canvas) {
            Rect b = getBounds();
            canvas.drawRect(b, fill);
            for (int x = b.left; x < b.right; x += step) {
                canvas.drawLine(x, b.top, x, b.bottom, line);
            }
            for (int y = b.top; y < b.bottom; y += step) {
                canvas.drawLine(b.left, y, b.right, y, line);
            }
            if (noise.getShader() != null) {
                canvas.drawRect(b, noise);
            }
        }

        @Override
        public void setAlpha(int alpha) {
        }

        @Override
        public void setColorFilter(ColorFilter filter) {
        }

        @Override
        public int getOpacity() {
            return PixelFormat.OPAQUE;
        }
    }

    private static final class CropMarks extends Drawable {
        private final int inset, length;
        private final Paint paint = new Paint();

        CropMarks(int inset, int length, int width) {
            this.inset = inset;
            this.length = length;
            paint.setColor(0x809ADBFE);
            paint.setStrokeWidth(width);
        }

        @Override
        public void draw(Canvas canvas) {
            Rect b = getBounds();
            float l = b.left + inset, t = b.top + inset, r = b.right - inset, d = b.bottom - inset;
            canvas.drawLine(l, t, l + length, t, paint);
            canvas.drawLine(l, t, l, t + length, paint);
            canvas.drawLine(r, t, r - length, t, paint);
            canvas.drawLine(r, t, r, t + length, paint);
            canvas.drawLine(l, d, l + length, d, paint);
            canvas.drawLine(l, d, l, d - length, paint);
            canvas.drawLine(r, d, r - length, d, paint);
            canvas.drawLine(r, d, r, d - length, paint);
        }

        @Override
        public void setAlpha(int alpha) {
        }

        @Override
        public void setColorFilter(ColorFilter filter) {
        }

        @Override
        public int getOpacity() {
            return PixelFormat.TRANSLUCENT;
        }
    }
}
