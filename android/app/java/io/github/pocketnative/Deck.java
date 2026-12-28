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
import android.widget.ProgressBar;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.List;

/**
 * The deck: what's happening on the controls, as a 3DS's top screen shows it.
 * The game chosen, its icon as big as the space takes in whole multiples of
 * its pixels, lit by its colours, and what's set for it; or the page open,
 * with every value on it, a build's progress as it goes, and the whole story
 * of whatever the D-pad is on, which the controls then needn't spell out.
 *
 * It lays itself out for the space it's given: a second screen or a wide one,
 * a panel beside the controls, or a strip over them. What doesn't fit goes
 * before anything gets smaller: facts past the rows there's room for, then the
 * hints, then the header.
 */
final class Deck {
    /** what the deck shows, filled by the launcher. */
    static final class Content {
        /** a game, shown with its icon; else a page, shown by its title. */
        boolean game;
        Bitmap icon;
        String kicker = "", title = "", line = "", text = "";
        /** a few big figures in cells: a label, a value, and a colour as a number, or none. */
        final List<String[]> stats = new ArrayList<>();
        /** bars: a label, how far in thousandths or -1 for not known, and what's on the right. */
        final List<Object[]> bars = new ArrayList<>();
        /** facts, each a label and its value, and a colour, or none. */
        final List<String[]> facts = new ArrayList<>();
        /** the label of the fact the D-pad is on, lit in the list. */
        String lit;
        /** what the D-pad is on: its name and the whole of what it does. */
        String focusTitle, focusText;
        /** the keys at the foot: "keys=does", "*" before the main one's. */
        String[] hints = {};
    }

    private final Context context;
    private final FrameLayout root;
    private int wideDp, highDp;
    private Content content = new Content();

    Deck(Context context) {
        this.context = context;
        Theme.load(context);
        root = new FrameLayout(context);
        root.setBackground(Theme.glow(context, null));
    }

    View view() {
        return root;
    }

    void show(Content content) {
        this.content = content;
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
        Content c = content;
        root.removeAllViews();
        root.setBackground(Theme.glow(context, c.game ? c.icon : null));
        boolean strip = highDp < 200;
        boolean wide = !strip && wideDp >= 480;
        int padDp = wide ? 18 : 14;
        int pad = dp(padDp);
        LinearLayout column = new LinearLayout(context);
        column.setOrientation(LinearLayout.VERTICAL);
        column.setPadding(pad, strip ? dp(10) : dp(wide ? 14 : 12), pad, strip ? dp(10) : dp(12));
        root.addView(column, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        if (strip) {
            column.addView(stripBody(c));
            return;
        }
        int inner = wideDp - 2 * padDp;
        column.addView(header(c));
        // the body, clipped where the screen ends, the hints pinned under it
        LinearLayout body = new LinearLayout(context);
        body.setOrientation(LinearLayout.VERTICAL);
        FrameLayout clip = new FrameLayout(context);
        clip.setClipChildren(true);
        clip.addView(body, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        column.addView(clip, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        // what's left once the parts with a fixed size are in, to decide the rest by
        int left = highDp - 24 - 28 - 36 - (c.hints.length > 0 ? 34 : 0);
        boolean busy = !c.stats.isEmpty() || !c.bars.isEmpty() || c.focusText != null;
        if (c.game) {
            int space = busy ? Math.min(Math.round(highDp * (wide ? 0.36f : 0.3f)), Math.round(inner * (wide ? 0.3f : 1f)))
                    : Math.min(Math.round(highDp * 0.52f), Math.round(inner * (wide ? 0.45f : 1f)));
            View hero = hero(c, wide, space);
            body.addView(hero);
            left -= wide ? space : space + 70;
        } else {
            body.addView(titleBlock(c, wide));
            left -= 64 + (c.text.isEmpty() ? 0 : 44);
        }
        if (!c.stats.isEmpty()) {
            body.addView(stats(c.stats, wide ? Math.min(4, c.stats.size()) : 2));
            left -= wide || c.stats.size() <= 2 ? 66 : 124;
        }
        for (Object[] bar : c.bars) {
            body.addView(bar((String) bar[0], (Integer) bar[1], (String) bar[2]));
            left -= 46;
        }
        boolean focus = c.focusText != null && !c.focusText.isEmpty();
        if (focus) {
            left -= wide ? 96 : 116;
        }
        if (!c.facts.isEmpty() && left > 40) {
            int columns = wide && inner >= 520 ? 2 : 1;
            int rows = Math.max(1, left / 31);
            body.addView(facts(c.facts, c.lit, columns, rows));
        }
        if (focus) {
            body.addView(focusCard(c, wide));
        }
        if (c.hints.length > 0 && highDp >= 280) {
            column.addView(hintRow(c.hints, wideDp < 300));
        }
    }

    private View header(Content c) {
        LinearLayout head = new LinearLayout(context);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        ImageView mark = new ImageView(context);
        int markId = context.getResources().getIdentifier("pn_mark", "drawable", context.getPackageName());
        if (markId != 0) {
            mark.setImageResource(markId);
            mark.setColorFilter(Theme.LIT);
        }
        head.addView(mark, new LinearLayout.LayoutParams(dp(16), dp(16)));
        TextView word = Theme.wide(new TextView(context), 13, true);
        word.setText("Pocket Native");
        word.setTextColor(Theme.TEXT);
        word.setPadding(dp(8), 0, 0, 0);
        word.setMaxLines(1);
        head.addView(word, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        if (!c.kicker.isEmpty()) {
            TextView where = Theme.mono(new TextView(context), Theme.LABEL, Theme.QUIET, true);
            where.setText(c.kicker);
            where.setMaxLines(1);
            head.addView(where);
        }
        head.setPadding(0, 0, 0, dp(10));
        return head;
    }

    /** the icon at the largest whole multiple of its pixels in the space, or the mark where there's none. */
    private View iconView(Bitmap icon, int spaceDp) {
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

    private TextView name(String words, int sp, int lines) {
        TextView name = Theme.wide(new TextView(context), sp, true);
        name.setText(words);
        name.setTextColor(Theme.TEXT);
        name.setMaxLines(lines);
        name.setEllipsize(TextUtils.TruncateAt.END);
        name.setLineSpacing(0, 0.95f);
        name.setLetterSpacing(0.02f);
        return name;
    }

    /** the title id and version, small and quiet: there for whoever looks. */
    private TextView quiet(String words) {
        TextView under = Theme.mono(new TextView(context), 12, Theme.QUIET, false);
        under.setText(words);
        under.setAlpha(0.75f);
        under.setMaxLines(1);
        under.setEllipsize(TextUtils.TruncateAt.END);
        under.setPadding(0, dp(6), 0, 0);
        return under;
    }

    private TextView reading(String words, int lines, int sp) {
        TextView help = Theme.body(new TextView(context), sp, Theme.QUIET);
        help.setText(words);
        help.setMaxLines(lines);
        help.setEllipsize(TextUtils.TruncateAt.END);
        help.setPadding(0, dp(6), 0, 0);
        return help;
    }

    private View hero(Content c, boolean wide, int space) {
        LinearLayout hero = new LinearLayout(context);
        hero.setOrientation(wide ? LinearLayout.HORIZONTAL : LinearLayout.VERTICAL);
        hero.setGravity(wide ? Gravity.CENTER_VERTICAL : Gravity.START);
        hero.addView(iconView(c.icon, space));
        LinearLayout words = new LinearLayout(context);
        words.setOrientation(LinearLayout.VERTICAL);
        words.setPadding(wide ? dp(22) : 0, wide ? 0 : dp(10), 0, 0);
        words.addView(name(c.title, wide ? (wideDp >= 700 ? 30 : 26) : (wideDp < 260 ? Theme.TITLE_SMALL : Theme.TITLE - 2), 3));
        if (!c.line.isEmpty()) {
            words.addView(quiet(c.line));
        }
        if (!c.text.isEmpty()) {
            words.addView(reading(c.text, wide ? 3 : 5, Theme.HELP));
        }
        hero.addView(words, new LinearLayout.LayoutParams(wide ? 0 : ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, wide ? 1 : 0));
        hero.setPadding(0, 0, 0, dp(12));
        return hero;
    }

    private View titleBlock(Content c, boolean wide) {
        LinearLayout block = new LinearLayout(context);
        block.setOrientation(LinearLayout.VERTICAL);
        block.addView(name(c.title, wide ? 28 : Theme.TITLE, 2));
        if (!c.text.isEmpty()) {
            block.addView(reading(c.text, 2, wide ? Theme.BODY : Theme.HELP));
        }
        block.setPadding(0, 0, 0, dp(12));
        return block;
    }

    private View stripBody(Content c) {
        LinearLayout body = new LinearLayout(context);
        body.setOrientation(LinearLayout.HORIZONTAL);
        body.setGravity(Gravity.CENTER_VERTICAL);
        if (c.game) {
            body.addView(iconView(c.icon, Math.max(48, highDp - 24)));
        }
        LinearLayout words = new LinearLayout(context);
        words.setOrientation(LinearLayout.VERTICAL);
        words.setPadding(c.game ? dp(14) : 0, 0, 0, 0);
        words.addView(name(c.title, Theme.TITLE_SMALL, 2));
        String under = c.focusText != null && !c.focusText.isEmpty() ? c.focusText : !c.line.isEmpty() ? c.line : c.text;
        if (!under.isEmpty()) {
            words.addView(under == c.line ? quiet(under) : reading(under, 2, Theme.HELP));
        }
        body.addView(words, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        return body;
    }

    private static int color(String[] item, int fallback) {
        try {
            return item.length > 2 && item[2] != null ? Integer.parseInt(item[2]) : fallback;
        } catch (NumberFormatException ignored) {
            return fallback;
        }
    }

    /** big figures, each in a cell of its own. */
    private View stats(List<String[]> stats, int across) {
        LinearLayout grid = new LinearLayout(context);
        grid.setOrientation(LinearLayout.VERTICAL);
        LinearLayout row = null;
        for (int i = 0; i < stats.size(); i++) {
            if (i % across == 0) {
                row = new LinearLayout(context);
                row.setOrientation(LinearLayout.HORIZONTAL);
                LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                rowParams.bottomMargin = dp(8);
                grid.addView(row, rowParams);
            }
            String[] stat = stats.get(i);
            LinearLayout cell = new LinearLayout(context);
            cell.setOrientation(LinearLayout.VERTICAL);
            cell.setBackground(Theme.outline(context, 0x14FFFFFF, Theme.LINE, 1, 8));
            cell.setPadding(dp(10), dp(7), dp(10), dp(8));
            TextView label = Theme.mono(new TextView(context), Theme.LABEL, Theme.QUIET, true);
            label.setText(stat[0]);
            label.setMaxLines(1);
            label.setEllipsize(TextUtils.TruncateAt.END);
            cell.addView(label);
            TextView value = Theme.wide(new TextView(context), 19, true);
            value.setAllCaps(false);
            value.setLetterSpacing(0.01f);
            value.setText(stat[1]);
            value.setTextColor(color(stat, Theme.TEXT));
            value.setMaxLines(1);
            value.setEllipsize(TextUtils.TruncateAt.END);
            cell.addView(value);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
            params.setMargins(i % across == 0 ? 0 : dp(8), 0, 0, 0);
            row.addView(cell, params);
        }
        // a last row with fewer keeps their width
        if (row != null) {
            for (int i = row.getChildCount(); i < across; i++) {
                LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, 1, 1);
                params.setMargins(dp(8), 0, 0, 0);
                row.addView(new View(context), params);
            }
        }
        grid.setPadding(0, 0, 0, dp(4));
        return grid;
    }

    /** a bar: what's going on over it, how far on the right, the bar lit as far as it's got. */
    private View bar(String label, int permille, String right) {
        LinearLayout box = new LinearLayout(context);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(0, 0, 0, dp(10));
        LinearLayout line = new LinearLayout(context);
        line.setOrientation(LinearLayout.HORIZONTAL);
        line.setGravity(Gravity.BOTTOM);
        TextView what = Theme.name(new TextView(context), Theme.BODY);
        what.setText(label);
        what.setMaxLines(1);
        what.setEllipsize(TextUtils.TruncateAt.END);
        line.addView(what, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        if (right != null && !right.isEmpty()) {
            TextView how = Theme.mono(new TextView(context), 14, Theme.TEXT, false);
            how.setText(right);
            how.setMaxLines(1);
            how.setPadding(dp(10), 0, 0, 0);
            line.addView(how);
        }
        box.addView(line);
        ProgressBar bar = new ProgressBar(context, null, android.R.attr.progressBarStyleHorizontal);
        bar.setMax(1000);
        bar.setIndeterminate(permille < 0);
        bar.setProgress(Math.max(0, permille));
        Theme.bar(bar);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(8));
        params.topMargin = dp(5);
        box.addView(bar, params);
        return box;
    }

    /** facts in a box, a label and its value a line, in one or two columns, as many as there are rows for. */
    private View facts(List<String[]> facts, String lit, int columns, int rows) {
        LinearLayout box = new LinearLayout(context);
        box.setOrientation(LinearLayout.HORIZONTAL);
        box.setBackground(Theme.outline(context, 0, Theme.LINE, 1, 8));
        int shown = Math.min(facts.size(), rows * columns);
        int per = (shown + columns - 1) / columns;
        for (int col = 0; col < columns; col++) {
            LinearLayout list = new LinearLayout(context);
            list.setOrientation(LinearLayout.VERTICAL);
            for (int i = col * per; i < Math.min(shown, (col + 1) * per); i++) {
                String[] fact = facts.get(i);
                boolean on = fact[0].equals(lit);
                LinearLayout row = new LinearLayout(context);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setPadding(dp(10), dp(6), dp(10), dp(6));
                if (on) {
                    row.setBackground(Theme.box(context, 0x2E4AA8FF, 6));
                }
                TextView key = Theme.mono(new TextView(context), Theme.LABEL, on ? Theme.LIT : Theme.QUIET, true);
                key.setText(fact[0]);
                key.setMaxLines(1);
                key.setEllipsize(TextUtils.TruncateAt.END);
                row.addView(key, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
                TextView value = Theme.mono(new TextView(context), 13, color(fact, Theme.TEXT), false);
                value.setText(fact[1]);
                value.setMaxLines(1);
                value.setEllipsize(TextUtils.TruncateAt.MIDDLE);
                value.setGravity(Gravity.END);
                row.addView(value, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.2f));
                list.addView(row);
            }
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
            if (col > 0) {
                View rule = new View(context);
                rule.setBackgroundColor(Theme.LINE);
                box.addView(rule, new LinearLayout.LayoutParams(Math.max(1, dp(1)), ViewGroup.LayoutParams.MATCH_PARENT));
            }
            box.addView(list, params);
        }
        box.setPadding(0, dp(2), 0, dp(2));
        LinearLayout holder = new LinearLayout(context);
        holder.setOrientation(LinearLayout.VERTICAL);
        holder.addView(box);
        if (facts.size() > shown) {
            TextView more = Theme.mono(new TextView(context), Theme.LABEL, Theme.QUIET, false);
            more.setText("+" + (facts.size() - shown) + " more below");
            more.setPadding(dp(2), dp(4), 0, 0);
            holder.addView(more);
        }
        holder.setPadding(0, 0, 0, dp(10));
        return holder;
    }

    /** what the D-pad is on, told in full: a lit edge, its name, what it does. */
    private View focusCard(Content c, boolean wide) {
        LinearLayout card = new LinearLayout(context);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setBackground(Theme.box(context, 0x1AFFFFFF, 8));
        View edge = new View(context);
        edge.setBackground(Theme.box(context, Theme.LIT, 2));
        LinearLayout.LayoutParams edgeParams = new LinearLayout.LayoutParams(dp(3), ViewGroup.LayoutParams.MATCH_PARENT);
        edgeParams.setMargins(dp(8), dp(10), 0, dp(10));
        card.addView(edge, edgeParams);
        LinearLayout words = new LinearLayout(context);
        words.setOrientation(LinearLayout.VERTICAL);
        words.setPadding(dp(12), dp(9), dp(12), dp(10));
        if (c.focusTitle != null && !c.focusTitle.isEmpty()) {
            TextView title = Theme.name(new TextView(context), Theme.BODY);
            title.setText(c.focusTitle);
            title.setMaxLines(1);
            title.setEllipsize(TextUtils.TruncateAt.END);
            words.addView(title);
        }
        TextView text = reading(c.focusText, wide ? 3 : 4, Theme.HELP);
        text.setTextColor(Theme.TEXT);
        text.setAlpha(0.85f);
        text.setPadding(0, dp(2), 0, 0);
        words.addView(text);
        card.addView(words, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        return card;
    }

    private View hintRow(String[] hints, boolean narrow) {
        LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(10), 0, 0);
        int shown = 0;
        for (String hint : hints) {
            if (narrow && shown == 2) {
                break;
            }
            String[] parts = hint.split("=", 2);
            String keys = parts[0];
            boolean primary = keys.startsWith("*");
            for (String key : (primary ? keys.substring(1) : keys).split(" ")) {
                TextView glyph = Theme.glyph(context, key, primary, Theme.TEXT);
                LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(20));
                params.setMargins(0, 0, dp(5), 0);
                row.addView(glyph, params);
            }
            TextView label = Theme.body(new TextView(context), Theme.HELP, Theme.QUIET);
            label.setText(parts.length > 1 ? parts[1] : "");
            label.setMaxLines(1);
            label.setPadding(0, 0, dp(16), 0);
            label.setTextSize(TypedValue.COMPLEX_UNIT_SP, Theme.HELP);
            row.addView(label);
            shown++;
        }
        return row;
    }
}
