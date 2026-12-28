package io.github.pocketnative;

import android.content.Context;
import android.graphics.Bitmap;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.List;

/**
 * The deck: what the controls are about, as a 3DS's top screen shows it. The
 * chosen game, its icon as big as the space takes in whole multiples of its
 * pixels, lit by its colours; or what the open tab is for.
 *
 * It lays itself out for the space it's given: on a second screen or a wide
 * one the icon beside the name, in a panel beside the controls the icon over
 * the name, in a short strip above them one line with a small icon. What
 * doesn't fit goes before anything gets smaller: the hints, then the header.
 */
final class Deck {
    private final Context context;
    private final FrameLayout root;
    private int wideDp, highDp;

    // what it shows: a game, or a page's words
    private boolean showsGame;
    private String title = "", line = "", text = "", kicker = "";
    private Bitmap icon;
    private final List<String[]> facts = new ArrayList<>();
    private final List<String[]> hints = new ArrayList<>();

    Deck(Context context) {
        this.context = context;
        Theme.load(context);
        root = new FrameLayout(context);
        root.setBackground(Theme.glow(context, null));
    }

    View view() {
        return root;
    }

    /** a game: its name, the quiet line under it, its icon, null for none. */
    void game(String name, String under, Bitmap icon, String help) {
        showsGame = true;
        this.title = name;
        this.line = under == null ? "" : under;
        this.icon = icon;
        this.text = help == null ? "" : help;
        facts.clear();
        render();
    }

    /** a page: a label over its title, what it's for, and facts, each a label and a value. */
    void page(String kicker, String title, String text, List<String[]> facts) {
        showsGame = false;
        this.kicker = kicker;
        this.title = title;
        this.text = text == null ? "" : text;
        this.icon = null;
        this.line = "";
        this.facts.clear();
        if (facts != null) {
            this.facts.addAll(facts);
        }
        render();
    }

    /** the keys at the foot: each the keys, space between, and what they do; "*" before the keys for the main one. */
    void hints(String... each) {
        hints.clear();
        for (String hint : each) {
            String[] parts = hint.split("=", 2);
            hints.add(parts);
        }
        render();
    }

    /** the space it has, in dp. */
    void size(int wideDp, int highDp) {
        if (wideDp == this.wideDp && highDp == this.highDp) {
            return;
        }
        this.wideDp = wideDp;
        this.highDp = highDp;
        render();
    }

    private int dp(float value) {
        return Theme.dp(context, value);
    }

    private void render() {
        if (wideDp <= 0 || highDp <= 0) {
            return;
        }
        root.removeAllViews();
        root.setBackground(Theme.glow(context, showsGame ? icon : null));
        boolean strip = highDp < 200;
        boolean wide = !strip && wideDp >= 480;
        int pad = dp(wideDp >= 480 ? 18 : 14);
        LinearLayout column = new LinearLayout(context);
        column.setOrientation(LinearLayout.VERTICAL);
        column.setPadding(pad, strip ? dp(10) : pad, pad, strip ? dp(10) : pad);
        root.addView(column, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        if (!strip) {
            column.addView(header());
        }
        if (showsGame) {
            column.addView(gameBody(strip, wide, pad), new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        } else {
            column.addView(pageBody(strip, wide), new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        }
        // the hints only where there's height to spare and width for all of them
        if (!strip && !hints.isEmpty() && highDp >= 300 && wideDp >= 230) {
            column.addView(hintRow(wideDp < 300));
        }
    }

    private View header() {
        LinearLayout head = new LinearLayout(context);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        ImageView mark = new ImageView(context);
        int markId = context.getResources().getIdentifier("pn_mark", "drawable", context.getPackageName());
        if (markId != 0) {
            mark.setImageResource(markId);
            mark.setColorFilter(Theme.LIT);
        }
        head.addView(mark, new LinearLayout.LayoutParams(dp(18), dp(18)));
        TextView word = Theme.wide(new TextView(context), 13, true);
        word.setText("Pocket Native");
        word.setTextColor(Theme.TEXT);
        word.setPadding(dp(8), 0, 0, 0);
        word.setMaxLines(1);
        head.addView(word);
        return head;
    }

    /** the icon at the largest whole multiple of its pixels that fits the space, or the mark where there's none. */
    private View iconView(int spaceDp) {
        float density = context.getResources().getDisplayMetrics().density;
        int pixels = Theme.iconPixels(Math.round(spaceDp * density));
        ImageView view = new ImageView(context);
        view.setScaleType(ImageView.ScaleType.FIT_XY);
        view.setBackground(Theme.box(context, Theme.CELL, Math.max(6, spaceDp * 0.07f)));
        view.setClipToOutline(true);
        if (icon != null) {
            view.setImageDrawable(Theme.crisp(context, icon));
        } else {
            int markId = context.getResources().getIdentifier("pn_mark", "drawable", context.getPackageName());
            if (markId != 0) {
                view.setImageResource(markId);
                view.setColorFilter(Theme.QUIET);
                view.setScaleType(ImageView.ScaleType.FIT_CENTER);
                int in = pixels / 5;
                view.setPadding(in, in, in, in);
            }
        }
        view.setLayoutParams(new LinearLayout.LayoutParams(pixels, pixels));
        return view;
    }

    private TextView name(int sp, int lines) {
        TextView name = Theme.wide(new TextView(context), sp, true);
        name.setText(title);
        name.setTextColor(Theme.TEXT);
        name.setMaxLines(lines);
        name.setEllipsize(TextUtils.TruncateAt.END);
        name.setLineSpacing(0, 0.95f);
        name.setLetterSpacing(0.02f);
        return name;
    }

    /** the title id and version, small and quiet: there for whoever looks. */
    private TextView quietLine() {
        TextView under = Theme.mono(new TextView(context), 12, Theme.QUIET, false);
        under.setText(line);
        under.setAlpha(0.75f);
        under.setMaxLines(1);
        under.setEllipsize(TextUtils.TruncateAt.END);
        under.setPadding(0, dp(6), 0, 0);
        return under;
    }

    private View gameBody(boolean strip, boolean wide, int pad) {
        int innerWide = Math.round(wideDp - 2 * pad / context.getResources().getDisplayMetrics().density);
        LinearLayout body = new LinearLayout(context);
        body.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout words = new LinearLayout(context);
        words.setOrientation(LinearLayout.VERTICAL);
        if (strip) {
            // one line: a small icon, the name, the quiet line
            body.setOrientation(LinearLayout.HORIZONTAL);
            body.addView(iconView(Math.max(48, highDp - 20)));
            words.setPadding(dp(14), 0, 0, 0);
            words.addView(name(Theme.TITLE_SMALL, 2));
            if (!line.isEmpty()) {
                words.addView(quietLine());
            } else if (!text.isEmpty()) {
                words.addView(help(2));
            }
            body.addView(words, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        } else if (wide) {
            // the icon beside the name, as large as about half the height allows
            body.setOrientation(LinearLayout.HORIZONTAL);
            body.addView(iconView(Math.min(Math.round(highDp * 0.56f), Math.round(innerWide * 0.45f))));
            words.setPadding(dp(24), 0, 0, 0);
            words.addView(name(wideDp >= 700 ? 30 : 26, 3));
            if (!line.isEmpty()) {
                words.addView(quietLine());
            }
            if (!text.isEmpty()) {
                words.addView(help(4));
            }
            body.addView(words, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        } else {
            // the icon over the name, the panel's width or under half its height
            body.setOrientation(LinearLayout.VERTICAL);
            body.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
            body.addView(iconView(Math.min(innerWide, Math.round(highDp * 0.42f))));
            words.setPadding(0, dp(12), 0, 0);
            words.addView(name(wideDp < 260 ? Theme.TITLE_SMALL : Theme.TITLE - 2, 3));
            if (!line.isEmpty()) {
                words.addView(quietLine());
            }
            if (!text.isEmpty()) {
                words.addView(help(6));
            }
            body.addView(words, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }
        return body;
    }

    private TextView help(int lines) {
        TextView help = Theme.body(new TextView(context), Theme.HELP, Theme.QUIET);
        help.setText(text);
        help.setMaxLines(lines);
        help.setEllipsize(TextUtils.TruncateAt.END);
        help.setPadding(0, dp(8), 0, 0);
        return help;
    }

    private View pageBody(boolean strip, boolean wide) {
        LinearLayout body = new LinearLayout(context);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(0, dp(strip ? 0 : 18), 0, 0);
        TextView label = Theme.mono(new TextView(context), Theme.LABEL, Theme.LIT, true);
        label.setText(kicker);
        body.addView(label);
        body.addView(name(wide ? 28 : Theme.TITLE, 2));
        if (!text.isEmpty()) {
            TextView help = help(strip ? 2 : 6);
            help.setTextSize(TypedValue.COMPLEX_UNIT_SP, wide ? Theme.BODY : Theme.HELP);
            body.addView(help);
        }
        if (!strip && !facts.isEmpty()) {
            // the facts in a box, each on a line: a label, its value
            LinearLayout box = new LinearLayout(context);
            box.setOrientation(LinearLayout.VERTICAL);
            box.setBackground(Theme.outline(context, 0, Theme.LINE, 1, 8));
            LinearLayout.LayoutParams boxParams = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            boxParams.topMargin = dp(14);
            for (int i = 0; i < facts.size(); i++) {
                String[] fact = facts.get(i);
                LinearLayout row = new LinearLayout(context);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setPadding(dp(12), dp(8), dp(12), dp(8));
                if (i > 0) {
                    View rule = new View(context);
                    rule.setBackgroundColor(Theme.LINE);
                    box.addView(rule, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, dp(1))));
                }
                TextView key = Theme.mono(new TextView(context), Theme.LABEL, Theme.QUIET, true);
                key.setText(fact[0]);
                key.setMaxLines(1);
                row.addView(key, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
                TextView value = Theme.mono(new TextView(context), 13, fact.length > 2 ? Integer.parseInt(fact[2]) : Theme.TEXT, false);
                value.setText(fact[1]);
                value.setMaxLines(1);
                value.setEllipsize(TextUtils.TruncateAt.MIDDLE);
                value.setGravity(Gravity.END);
                row.addView(value, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.4f));
                box.addView(row);
            }
            body.addView(box, boxParams);
        }
        return body;
    }

    private View hintRow(boolean narrow) {
        LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(10), 0, 0);
        int shown = 0;
        for (String[] hint : hints) {
            if (narrow && shown == 2) {
                break;
            }
            String keys = hint[0];
            boolean primary = keys.startsWith("*");
            for (String key : (primary ? keys.substring(1) : keys).split(" ")) {
                TextView glyph = Theme.glyph(context, key, primary, Theme.TEXT);
                LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(20));
                params.setMargins(0, 0, dp(5), 0);
                row.addView(glyph, params);
            }
            TextView label = Theme.body(new TextView(context), Theme.HELP, Theme.QUIET);
            label.setText(hint.length > 1 ? hint[1] : "");
            label.setMaxLines(1);
            label.setPadding(0, 0, dp(16), 0);
            row.addView(label);
            shown++;
        }
        return row;
    }
}
