package io.github.pocketnative;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.PixelFormat;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.TextView;

/** The launcher's colours as they are now, its fonts, and what Android's own parts are dressed in. */
final class Theme {
    private Theme() {
    }

    // ---- colours
    // two and the shades between them: the flood, which the game on the screens gives, and the ink on it
    /** the flood: the screens' background, and what's written on a chosen part. */
    static int BG, PANEL, ON_LIT;
    /** the ink: writing, whatever is chosen or acts, and what the D-pad is on. */
    static int TEXT, LIT, FOCUS;
    /** the ink pressed. */
    static int LIT_PRESSED;
    /** quiet writing: help, what's not open. */
    static int QUIET;
    /** shades of the flood towards the ink, from faint to half way. */
    static int SURFACE, CELL, LINE, OUTLINE;
    /** something needs you, done, went wrong: told in words, in the ink. */
    static int SIGNAL, OK, ALERT;

    /** the logo's denim blue and a pale ink, while no game is on the screens. */
    static final int NO_FLOOD = 0xFF24407F, NO_INK = 0xFFE4ECFF;

    static {
        flood(NO_FLOOD, NO_INK);
    }

    static void flood(int bg, int ink) {
        BG = PANEL = ON_LIT = bg;
        TEXT = LIT = FOCUS = SIGNAL = OK = ALERT = ink;
        LIT_PRESSED = Poster.mix(ink, bg, 0.18f);
        QUIET = Poster.mix(ink, bg, 0.2f);
        SURFACE = Poster.mix(bg, ink, 0.1f);
        CELL = Poster.mix(bg, ink, 0.18f);
        LINE = Poster.mix(bg, ink, 0.3f);
        OUTLINE = Poster.mix(bg, ink, 0.5f);
    }

    // ---- fonts

    /** the fonts, read once from res/font; the system's where one is missing. */
    static void load(Context context) {
        if (Flood.reading != null) {
            return;
        }
        Flood.wide = font(context, "anybody_wide", Typeface.DEFAULT_BOLD);
        Flood.middle = font(context, "anybody_mid", Flood.wide);
        Flood.slim = font(context, "anybody_slim", Flood.middle);
        Flood.strong = font(context, "archivo_semibold", Typeface.DEFAULT_BOLD);
        Flood.heavy = font(context, "archivo_bold", Typeface.DEFAULT_BOLD);
        Flood.reading = font(context, "archivo_medium", Typeface.DEFAULT);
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

    // ---- Android's own parts

    /** the denim behind a view, in the colour the screens have as it's drawn. */
    static Drawable denim(View behind) {
        Flood flood = new Flood(behind.getResources().getDisplayMetrics().density);
        return new Drawable() {
            @Override
            public void draw(Canvas canvas) {
                canvas.drawColor(BG);
                int[] at = Parts.spot(behind);
                flood.denim(canvas, at[0], at[1], getBounds().width(), getBounds().height());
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
        };
    }

    /** whether the writing is dark, on a pale flood. */
    static boolean pale() {
        return Poster.light(BG) > Poster.light(TEXT);
    }

    /** a dialog's ground: the flood, edged in ink to stand off the screen behind it. */
    static Drawable sheet(Context context) {
        GradientDrawable sheet = new GradientDrawable();
        sheet.setColor(BG);
        sheet.setStroke(dp(context, 3), LIT);
        return sheet;
    }

    /** every word in a dialog in the ink, and in the launcher's own letters. */
    static void dress(View view) {
        if (view instanceof TextView) {
            TextView words = (TextView) view;
            words.setTextColor(TEXT);
            if (words.getTypeface() != Typeface.MONOSPACE) {
                words.setTypeface(words instanceof android.widget.Button ? Flood.heavy : Flood.reading);
            }
            if (words instanceof EditText) {
                words.setHintTextColor(QUIET);
                words.setBackgroundTintList(android.content.res.ColorStateList.valueOf(TEXT));
            }
        } else if (view instanceof android.widget.ProgressBar) {
            android.widget.ProgressBar bar = (android.widget.ProgressBar) view;
            bar.setProgressTintList(android.content.res.ColorStateList.valueOf(LIT));
            bar.setProgressBackgroundTintList(android.content.res.ColorStateList.valueOf(OUTLINE));
            bar.setIndeterminateTintList(android.content.res.ColorStateList.valueOf(LIT));
        }
        if (view instanceof ViewGroup) {
            for (int i = 0; i < ((ViewGroup) view).getChildCount(); i++) {
                dress(((ViewGroup) view).getChildAt(i));
            }
        }
    }
}
