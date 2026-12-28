package io.github.pocketnative;

import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import java.util.Random;

/**
 * The launcher's look: both screens one piece of denim, dyed the colour of the
 * game on them, its picture large, and writing in the picture's own ink. No
 * boxes round things: what's chosen is solid ink, or in its own colours among
 * tiles that aren't.
 *
 * Drawn in dp on canvases scaled so, the weave alone in pixels.
 */
final class Flood {
    /** the display face at three widths, for a name to fill the width it has, and the reading face at three weights. */
    static Typeface wide, middle, slim, reading, strong, heavy;

    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF box = new RectF();
    final float density;

    Flood(float density) {
        this.density = density;
    }

    // ---- the denim

    private static final int WEAVE = 240;
    private static Bitmap weave;

    /**
     * twill: threads going down, some paler than others, a fleck where each
     * crosses over, the crossings stepping along a diagonal. Light and dark
     * only, so that it takes any dye.
     */
    private static Bitmap weave() {
        if (weave != null) {
            return weave;
        }
        Random some = new Random(5);
        float[] step = {1.15f, 0.55f, -0.35f, -1.1f, -0.3f}, down = new float[WEAVE], across = new float[WEAVE], slub = new float[WEAVE * WEAVE];
        for (int i = 0; i < WEAVE; i += 2) {
            down[i] = down[i + 1] = (float) some.nextGaussian() * 0.55f;
            across[i] = across[i + 1] = (float) some.nextGaussian() * 0.3f;
        }
        for (int i = 0; i < WEAVE; i++) {
            down[i] += (float) some.nextGaussian() * 0.25f;
        }
        for (int i = 0; i < 60; i++) {
            int x = some.nextInt(WEAVE), y = some.nextInt(WEAVE), l = 6 + some.nextInt(20);
            float by = some.nextBoolean() ? 0.9f : -0.7f;
            for (int k = 0; k < l; k++) {
                slub[(y + k) % WEAVE * WEAVE + x] += by;
            }
        }
        int[] out = new int[WEAVE * WEAVE];
        for (int y = 0; y < WEAVE; y++) {
            for (int x = 0; x < WEAVE; x++) {
                float v = step[(x + y) % 5] * 0.95f + down[x] * 0.38f + across[y] * 0.25f + slub[y * WEAVE + x] * 0.55f + (float) some.nextGaussian() * 0.34f;
                v = Math.max(-2.2f, Math.min(2.2f, v));
                out[y * WEAVE + x] = v > 0 ? Math.round(v * 11) << 24 | 0xFFFFFF : Math.round(-v * 13) << 24;
            }
        }
        Bitmap made = Bitmap.createBitmap(WEAVE, WEAVE, Bitmap.Config.ARGB_8888);
        made.setPixels(out, 0, WEAVE, 0, 0, WEAVE, WEAVE);
        return weave = made;
    }

    private final Paint cloth = new Paint();

    /** the weave over a part of the screens, w by h pixels, x and y from the window's corner so that parts side by side join. The canvas is in pixels. */
    void denim(Canvas c, int x, int y, float w, float h) {
        // a thread is a pixel on a handheld's display, more on a dense one, or it's not seen at all
        int thread = Math.max(1, Math.round(density * 0.7f));
        if (cloth.getShader() == null) {
            cloth.setFilterBitmap(false);
            cloth.setShader(new BitmapShader(weave(), Shader.TileMode.REPEAT, Shader.TileMode.REPEAT));
        }
        c.save();
        c.clipRect(0, 0, w, h);
        c.translate(-x, -y);
        c.scale(thread, thread);
        c.drawRect(x / (float) thread, y / (float) thread, (x + w) / thread, (y + h) / thread, cloth);
        c.restore();
    }

    // ---- writing

    void type(Typeface face, float size, int color) {
        p.setShader(null);
        p.setStyle(Paint.Style.FILL);
        p.setTypeface(face);
        p.setTextSize(size);
        p.setColor(color);
        p.setLetterSpacing(0);
    }

    float measure(String words, Typeface face, float size) {
        type(face, size, 0);
        return p.measureText(words);
    }

    /** as much of the words as fits, in the type set. */
    private String cut(String words, float most) {
        if (p.measureText(words) <= most) {
            return words;
        }
        int end = words.length();
        while (end > 1 && p.measureText(words.substring(0, end).trim() + "\u2026") > most) {
            end--;
        }
        return words.substring(0, end).trim() + "\u2026";
    }

    /** sets the display face as wide as the words fit in, smaller only once the slimmest doesn't; the size it came to. */
    private float fit(String words, float size, float most, int color) {
        for (Typeface face : new Typeface[] {wide, middle, slim}) {
            type(face, size, color);
            if (p.measureText(words) <= most) {
                return size;
            }
        }
        float less = Math.max(size * 0.62f, size * most / p.measureText(words) * 0.995f);
        p.setTextSize(less);
        return less;
    }

    /** words in the display face on one line, middled on x or, for a side of -1, from it; how wide they came out. */
    float word(Canvas c, String words, float x, float base, float size, float most, int side, int color) {
        fit(words, size, most, color);
        words = cut(words, most);
        float w = p.measureText(words);
        c.drawText(words, side < 0 ? x : x - w / 2, base, p);
        return w;
    }

    float text(Canvas c, String words, Typeface face, float size, int color, float x, float base, float most, int side) {
        type(face, size, color);
        words = cut(words, most);
        float w = p.measureText(words);
        c.drawText(words, side < 0 ? x : side > 0 ? x - w : x - w / 2, base, p);
        return w;
    }

    /** words over some lines, the last cut; the base of the line after. */
    float lines(Canvas c, String words, Typeface face, float size, int color, float x, float base, float most, int count, int side) {
        type(face, size, color);
        for (int line = 0; line < count && !words.isEmpty(); line++) {
            int end = words.length();
            if (line < count - 1) {
                while (p.measureText(words.substring(0, end)) > most) {
                    int space = words.lastIndexOf(' ', end - 1);
                    if (space <= 0) {
                        while (end > 1 && p.measureText(words.substring(0, end)) > most) {
                            end--;
                        }
                        break;
                    }
                    end = space;
                }
            }
            String now = cut(words.substring(0, end), most);
            if (c != null) {
                c.drawText(now, side < 0 ? x : x - p.measureText(now) / 2, base, p);
            }
            words = words.substring(end).trim();
            base += size * 1.3f;
        }
        return base;
    }

    /** a name on one line, or two where one would have to be small, split where it pauses. */
    String[] title(String name, float size, float most) {
        if (measure(name, slim, size) <= most || !name.contains(" ")) {
            return new String[] {name};
        }
        int at = name.indexOf(": ") > 0 ? name.indexOf(": ") + 1 : name.indexOf(" - ");
        if (at <= 0 || measure(name.substring(at).trim(), slim, size * 0.84f) > most * 1.2f) {
            // the space that leaves the lines nearest even
            float whole = measure(name, slim, size), least = Float.MAX_VALUE;
            for (int i = name.indexOf(' '); i > 0; i = name.indexOf(' ', i + 1)) {
                float off = Math.abs(measure(name.substring(0, i), slim, size) - whole / 2);
                if (off < least) {
                    least = off;
                    at = i;
                }
            }
        }
        return new String[] {name.substring(0, at).trim(), name.substring(at).replaceFirst("^ - ", "").trim()};
    }

    /** how wide a controller's key is, so high. */
    float keyWide(String key, float high) {
        return key.length() == 1 ? high : measure(key, heavy, high * 0.54f) + high * 0.62f;
    }

    /** a controller's key, solid ink with its letter out of it. */
    float key(Canvas c, String key, float x, float y, float high, int ink, int on) {
        float w = keyWide(key, high);
        boolean round = key.length() == 1 && !"L".equals(key) && !"R".equals(key);
        type(heavy, high * (key.length() == 1 ? 0.62f : 0.54f), ink);
        box.set(x, y, x + w, y + high);
        c.drawRoundRect(box, round ? high / 2 : high * 0.24f, round ? high / 2 : high * 0.24f, p);
        p.setColor(on);
        c.drawText(key, x + w / 2 - p.measureText(key) / 2, y + high * (key.length() == 1 ? 0.72f : 0.69f), p);
        return w;
    }

    // ---- pictures

    /** luminance to a shade between two colours: an icon not chosen, in the flood's own shades. */
    private static android.graphics.ColorMatrixColorFilter duo(int dark, int light) {
        float[] to = new float[20];
        for (int c = 0; c < 3; c++) {
            float from = dark >> 16 - 8 * c & 255, by = ((light >> 16 - 8 * c & 255) - from) / 255f;
            to[c * 5] = 0.299f * by;
            to[c * 5 + 1] = 0.587f * by;
            to[c * 5 + 2] = 0.114f * by;
            to[c * 5 + 4] = from;
        }
        to[18] = 1;
        return new android.graphics.ColorMatrixColorFilter(to);
    }

    private int duoFrom, duoTo;
    private android.graphics.ColorMatrixColorFilter duo;

    /**
     * a game's tile: its icon in its colours, or in the flood's shades, or on
     * its way from one to the other; its letters where it has no icon.
     */
    void tile(Canvas c, Bitmap icon, String name, float x, float y, float side, float colour) {
        box.set(x, y, x + side, y + side);
        p.setShader(null);
        p.setStyle(Paint.Style.FILL);
        if (icon == null) {
            p.setColor(Poster.mix(Theme.BG, Theme.TEXT, 0.16f + 0.84f * colour));
            c.drawRect(box, p);
            type(wide, side * 0.32f, Poster.mix(Theme.TEXT, Theme.BG, colour));
            c.drawText(name, x + side / 2 - p.measureText(name) / 2, y + side * 0.61f, p);
            return;
        }
        // whole pixels where the size allows, smooth where it doesn't
        float px = side * density;
        p.setFilterBitmap(Math.abs(px / icon.getWidth() - Math.round(px / icon.getWidth())) > 0.02f);
        p.setColor(0xFF000000);
        if (colour < 1) {
            int shade = Poster.mix(Theme.BG, Theme.TEXT, 0.58f);
            boolean night = Poster.light(Theme.BG) < Poster.light(Theme.TEXT);
            int from = night ? Theme.BG : shade, to = night ? shade : Theme.BG;
            if (duo == null || duoFrom != from || duoTo != to) {
                duoFrom = from;
                duoTo = to;
                duo = duo(from, to);
            }
            p.setColorFilter(duo);
            c.drawBitmap(icon, null, box, p);
            p.setColorFilter(null);
        }
        if (colour > 0) {
            p.setAlpha(Math.round(255 * Math.min(1, colour)));
            c.drawBitmap(icon, null, box, p);
            p.setAlpha(255);
        }
        p.setFilterBitmap(false);
    }

    /** the sizes a strip's tiles come in: whole multiples of an icon's pixels, the chosen one twice the others. */
    float big(float want) {
        int times = Math.max(1, Math.round(want * density / 96));
        return 96 * times / density;
    }

    /** where a strip's tile i starts, with the chosen one at the middle; it's side + side * near wide. */
    static float place(float i, float at, float middle, float side) {
        float off = i - at;
        return middle - side + side * off + side * Math.max(0, Math.min(1, off));
    }

    static float near(float i, float at) {
        return Math.max(0, 1 - Math.abs(i - at));
    }

    /** the poster over a part of the deck: a thing whole and centred on its ground, a view of somewhere from side to side. */
    void poster(Canvas c, Poster poster, Bitmap drawn, float left, float top, float right, float bottom, float room, int alpha) {
        float w = right - left, h = bottom - top, scale, x, y;
        if (poster.scenery()) {
            scale = Math.max(w, h) / Poster.SIDE;
            // as much of its foot cut as of its head, the ground over it cut first
            float slack = Poster.SIDE * scale - h, head = Math.min(slack, Math.max(0, poster.top * scale - h * 0.08f));
            x = left - (Poster.SIDE * scale - w) / 2;
            y = top - (head + slack) / 2;
        } else {
            boolean foot = poster.bottom >= Poster.SIDE - 1;
            float high = poster.bottom - poster.top, across = poster.right - poster.left;
            scale = Math.min((h - room * (foot ? 1 : 1.5f)) / high, (w - 2 * room) / across);
            x = left + w / 2 - (poster.left + across / 2) * scale;
            y = foot ? bottom - poster.bottom * scale : top + room + (h - room * 1.5f - high * scale) / 2 - poster.top * scale;
        }
        c.save();
        c.clipRect(left, top, right, bottom);
        p.setShader(null);
        p.setColor(0xFF000000);
        p.setAlpha(alpha);
        p.setFilterBitmap(true);
        box.set(x, y, x + Poster.SIDE * scale, y + Poster.SIDE * scale);
        c.drawBitmap(drawn, null, box, p);
        p.setAlpha(255);
        p.setFilterBitmap(false);
        c.restore();
    }

    private Poster blocked;
    private final Bitmap[] blocks = new Bitmap[3];

    /** a picture still coming out of its blocks, sharp from its foot up to how far it is, 0 to 1. */
    void resolving(Canvas c, Poster poster, Bitmap whole, float w, float h, float far) {
        if (blocked != poster) {
            blocked = poster;
            blocks[0] = poster.blocks(8);
            blocks[1] = poster.blocks(16);
            blocks[2] = poster.blocks(24);
        }
        float cell = Math.max(w, h) / 8, x0 = (w - 8 * cell) / 2, y0 = (h - 8 * cell) / 2;
        int first = (int) Math.floor(-y0 / cell), last = (int) Math.ceil((h - y0) / cell);
        p.setShader(null);
        p.setColor(0xFF000000);
        android.graphics.Rect from = new android.graphics.Rect();
        for (int row = Math.max(0, first); row < Math.min(8, last); row++) {
            for (int col = 0; col < 8; col++) {
                // each block's own turn, so that the edge isn't a line
                float turn = (Math.min(8, last) - 1 - row) + ((row * 5 + col * 3) % 8) / 8f;
                float past = far * (Math.min(8, last) - Math.max(0, first) + 3) - turn;
                Bitmap by = past < 1 ? blocks[0] : past < 2 ? blocks[1] : past < 3 ? blocks[2] : whole;
                int part = by.getWidth() / 8;
                from.set(col * part, row * part, (col + 1) * part, (row + 1) * part);
                box.set(x0 + col * cell, y0 + row * cell, x0 + (col + 1) * cell, y0 + (row + 1) * cell);
                p.setFilterBitmap(by == whole);
                c.drawBitmap(by, from, box, p);
            }
        }
        p.setFilterBitmap(false);
    }

    // ---- the picture screen

    /**
     * the game on the screens: its poster, its name under it and a line on it.
     * A low, wide space has them side by side.
     */
    void game(Canvas c, String name, String line, Poster poster, Bitmap drawn, float alpha, float w, float h) {
        int see = Math.round(255 * alpha);
        if (h < 210 || w > h * 2.1f) {
            float half = Math.min(w * 0.46f, h * 1.25f);
            if (drawn != null) {
                poster(c, poster, drawn, 0, 0, half, h, Math.min(12, h * 0.07f), see);
            }
            float size = Math.min(34, h * 0.24f), most = w - half - 30;
            String[] names = title(name, size, most);
            size = names.length > 1 ? size * 0.84f : size;
            float base = h / 2 - (names.length - 1) * size * 0.52f + size * (line.isEmpty() ? 0.35f : 0.08f);
            for (String each : names) {
                word(c, each, half + 14, base, size, most, -1, Theme.TEXT);
                base += size * 1.04f;
            }
            lines(c, line, reading, Math.max(14, Math.min(18, size * 0.5f)), Theme.TEXT, half + 14, base + size * 0.02f, most, h > 130 ? 2 : 1, -1);
            return;
        }
        float size = Math.max(26, Math.min(56, Math.min(h * 0.104f, w * 0.1f))), most = w - Math.max(28, w * 0.088f);
        String[] names = title(name, size, most);
        size = names.length > 1 ? size * 0.84f : size;
        float small = Math.max(15, Math.min(20, h * 0.04f));
        type(reading, small, 0);
        int more = line.isEmpty() ? 0 : p.measureText(line) > most ? 2 : 1;
        float foot = names.length * size * 1.04f + more * small * 1.3f + Math.max(20, h * 0.062f);
        float cut = h - foot;
        if (drawn != null) {
            poster(c, poster, drawn, 0, 0, w, cut - h * 0.02f, Math.max(12, h * 0.05f), see);
        }
        float base = cut + size * 0.9f;
        for (String each : names) {
            word(c, each, w / 2, base, size, most, 0, Theme.TEXT);
            base += size * 1.04f;
        }
        lines(c, line, reading, small, Theme.TEXT, w / 2, base - size * 1.04f + size * 0.22f + small * 1.12f, most, 2, 0);
    }

    // ---- the controls screen

    /** where the last things drawn that can be pressed are. */
    static final class Hits {
        final java.util.List<RectF> at = new java.util.ArrayList<>();
        final java.util.List<String> what = new java.util.ArrayList<>();

        void clear() {
            at.clear();
            what.clear();
        }

        void add(String name, float left, float top, float right, float bottom) {
            at.add(new RectF(left, top, right, bottom));
            what.add(name);
        }

        /** what's at a place, null for nothing. */
        String find(float x, float y) {
            for (int i = at.size() - 1; i >= 0; i--) {
                RectF r = at.get(i);
                if (x >= r.left && x < r.right && y >= r.top && y < r.bottom) {
                    return what.get(i);
                }
            }
            return null;
        }
    }

    /** the big action, a key and a word, middled on x. */
    void action(Canvas c, String key, String word, float x, float base, float size, float most, String pressed, Hits hits) {
        float high = size * 0.74f, k = keyWide(key, high), gap = size * 0.3f;
        float real = fit(word, size, most - k - gap, 0), w = p.measureText(word), left = x - (k + gap + w) / 2;
        boolean down = word.equals(pressed);
        key(c, key, left, base - size * 0.36f - high / 2, high, down ? Theme.LIT_PRESSED : Theme.LIT, Theme.ON_LIT);
        word(c, word, left + k + gap, base - (size - real) * 0.2f, size, most - k - gap, -1, down ? Theme.LIT_PRESSED : Theme.TEXT);
        hits.add(word, left - 16, base - size, left + k + gap + w + 16, base + size * 0.42f);
    }

    /** the small actions in a row, as "Y=Options", middled on x; smaller where they'd run over. */
    void actions(Canvas c, String[] all, float x, float base, float size, float most, String pressed, Hits hits) {
        float high = size * 1.16f, gap = size * 0.44f, between = size * 1.35f, w = -between;
        for (String each : all) {
            String[] part = each.split("=", 2);
            w += keyWide(part[0], high) + gap + measure(part[1], strong, size) + between;
        }
        if (w > most && size > 13) {
            actions(c, all, x, base, Math.max(13, size * most / w), most, pressed, hits);
            return;
        }
        float left = x - w / 2;
        for (String each : all) {
            String[] part = each.split("=", 2);
            int ink = part[1].equals(pressed) ? Theme.LIT_PRESSED : Theme.LIT;
            float from = left;
            left += key(c, part[0], left, base - size * 0.35f - high / 2, high, ink, Theme.ON_LIT) + gap;
            left += text(c, part[1], strong, size, ink, left, base, 1000, -1);
            hits.add(part[1], from - 10, base - size * 1.5f, left + 10, base + size);
            left += between;
        }
    }

    /** the tabs: three words in the middle, the open one full and bold, L and R either side. */
    void tabs(Canvas c, String[] names, float at, boolean focused, float w, float h, Hits hits) {
        float size = names.length > 3 ? Math.min(18, w / 26) : Math.min(19, w / 20), gap = Math.min(26, w / 18), high = 20, all = 2 * high + gap;
        size = Math.max(14, size);
        for (String name : names) {
            all += measure(name, heavy, size) + gap;
        }
        float x = (w - all) / 2, base = h / 2 + size * 0.35f;
        key(c, "L", x, h / 2 - high / 2, high, Theme.LIT, Theme.ON_LIT);
        hits.add("L", x - 16, 0, x + high + gap / 2, h);
        x += high + gap;
        for (int i = 0; i < names.length; i++) {
            float open = near(i, at), room = measure(names[i], heavy, size);
            // as wide as when it's open, so that nothing moves when it is
            if (focused && open > 0.5f) {
                p.setColor(Theme.LIT);
                c.drawRect(x, h / 2 + size * 0.62f, x + room, h / 2 + size * 0.62f + 2.5f, p);
            }
            text(c, names[i], open > 0.5f ? heavy : reading, size, Poster.mix(Theme.BG, Theme.TEXT, 0.74f + 0.26f * open), x + room / 2, base, 400, 0);
            hits.add(names[i], x - gap / 2, 0, x + room + gap / 2, h);
            x += room + gap;
        }
        key(c, "R", x, h / 2 - high / 2, high, Theme.LIT, Theme.ON_LIT);
        hits.add("R", x - gap / 2, 0, x + high + 16, h);
    }

    /** what a build has to go through, the one it's at in bold. */
    void steps(Canvas c, int now, float x, float base, float size, float most) {
        float gap = size * 1.2f, w = -gap;
        for (String step : Scene.STEPS) {
            w += measure(step, heavy, size) + gap;
        }
        if (w > most) {
            size *= most / w;
            gap *= most / w;
            w = most;
        }
        float left = x - w / 2;
        for (int i = 0; i < Scene.STEPS.length; i++) {
            float room = measure(Scene.STEPS[i], heavy, size);
            text(c, Scene.STEPS[i], i == now ? heavy : reading, size, i == now ? Theme.TEXT : Theme.QUIET, left + room / 2, base, 400, 0);
            left += room + gap;
        }
    }

    /**
     * a setting's choices, hanging from the hinge edge to edge: the chosen one
     * on solid ink with the picture of it, the others small beside it.
     */
    void choices(Canvas c, String[] pictures, String[] labels, float at, float w, float side, float high, Hits hits) {
        for (int i = 0; i < pictures.length; i++) {
            float near = near(i, at), x = place(i, at, w / 2, side), wide = side + side * near, tall = high * (0.667f + 0.333f * near);
            if (x > w || x + wide < 0) {
                continue;
            }
            p.setShader(null);
            p.setStyle(Paint.Style.FILL);
            if (near > 0) {
                p.setColor(Poster.mix(Theme.BG, Theme.LIT, near));
                c.drawRect(x, 0, x + wide, tall, p);
            }
            int ink = Poster.mix(Poster.mix(Theme.BG, Theme.TEXT, 0.62f), Theme.ON_LIT, near);
            float mark = Math.min(tall * (0.5f + 0.12f * near), wide * 0.6f);
            if (pictures[i] != null) {
                Scene.pictogram(c, p, pictures[i], x + wide / 2 - mark / 2, tall / 2 - mark / 2, mark, ink);
                p.setStyle(Paint.Style.FILL);
            } else {
                type(middle, Math.min(tall * 0.36f, 40), ink);
                String label = labels[i];
                float size = Math.min(tall * 0.36f, 40) * Math.min(1, wide * 0.84f / Math.max(1, p.measureText(label)));
                text(c, label, middle, Math.max(12, size), ink, x + wide / 2, tall / 2 + size * 0.35f, wide - 8, 0);
            }
            hits.add(String.valueOf(i), x, 0, x + wide, tall);
        }
    }

    /** a line of a list: a name and what it's set to; solid ink for the one the D-pad is on. */
    void row(Canvas c, String name, String value, String about, boolean on, boolean pressed, boolean steps, boolean usable, float w, float h) {
        float size = Math.min(20, Math.max(16, w * 0.046f)), side = Math.max(0, (w - 520) / 2), pad = side > 0 ? 18 : 16;
        float left = side + pad, right = w - side - pad;
        if (on) {
            p.setShader(null);
            p.setStyle(Paint.Style.FILL);
            p.setColor(pressed ? Theme.LIT_PRESSED : Theme.LIT);
            c.drawRect(side, 1, w - side, h - 1, p);
        }
        int ink = on ? Theme.ON_LIT : usable ? Theme.TEXT : Poster.mix(Theme.BG, Theme.TEXT, 0.6f);
        float base = about.isEmpty() ? h / 2 + size * 0.35f : h / 2 - (h - 44) / 2 + size * 0.1f;
        float set = value.isEmpty() ? 0 : Math.min(measure(value, reading, size), (right - left) * (measure(name, strong, size) < (right - left) * 0.42f ? 0.55f : 0.45f));
        if (set > 0) {
            float arrow = steps && on ? 18 : 0;
            if (arrow > 0) {
                // left and right change it
                chevron(c, right - 5, base - size * 0.35f, 5, ink);
                chevron(c, right - arrow - 8 - set - 6, base - size * 0.35f, -5, ink);
            }
            text(c, value, reading, size, ink, right - arrow, base, set + 1, 1);
            set += arrow * 2 + 14;
        }
        text(c, name, strong, size, ink, left, base, right - left - set, -1);
        if (!about.isEmpty()) {
            lines(c, about, reading, 14, on ? ink : Theme.QUIET, left, base + 20, right - left, 3, -1);
        }
    }

    /** how many lines a row's words under its name take. */
    int rowLines(String about, float w) {
        float side = Math.max(0, (w - 520) / 2), most = w - 2 * side - 36;
        if (about.isEmpty()) {
            return 0;
        }
        return Math.round(lines(null, about, reading, 14, 0, 0, 0, most, 3, -1) / (14 * 1.3f));
    }

    /** a line under words the D-pad is on. */
    void line(Canvas c, float left, float y, float right, float thick) {
        p.setShader(null);
        p.setStyle(Paint.Style.FILL);
        p.setColor(Theme.LIT);
        c.drawRect(left, y, right, y + thick, p);
    }

    private void chevron(Canvas c, float x, float y, float way, int color) {
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(2.2f);
        p.setColor(color);
        Path v = new Path();
        v.moveTo(x - way / 2, y - 5);
        v.lineTo(x + way / 2, y);
        v.lineTo(x - way / 2, y + 5);
        c.drawPath(v, p);
        p.setStyle(Paint.Style.FILL);
    }

    /** a game that can be built: in its colours once ticked, framed while the D-pad is on it, a word on it if it's here already. */
    void cover(Canvas c, Bitmap icon, String letters, String tag, boolean ticked, boolean on, float side) {
        tile(c, icon, letters, 0, 0, side, ticked ? 1 : 0);
        p.setShader(null);
        p.setStyle(Paint.Style.FILL);
        if (!tag.isEmpty()) {
            float size = Math.max(13, side * 0.105f), w = measure(tag, strong, size) + size;
            p.setColor(Theme.BG);
            c.drawRect(0, side - size * 1.6f, w, side, p);
            text(c, tag, strong, size, Theme.TEXT, size / 2, side - size * 0.5f, side, -1);
        }
        if (ticked) {
            float s = Math.max(22, side * 0.195f), x = side - s - side * 0.055f, y = side * 0.055f;
            p.setColor(Theme.LIT);
            c.drawRect(x, y, x + s, y + s, p);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(s * 0.11f);
            p.setColor(Theme.ON_LIT);
            Path tick = new Path();
            tick.moveTo(x + s * 0.25f, y + s * 0.52f);
            tick.lineTo(x + s * 0.43f, y + s * 0.7f);
            tick.lineTo(x + s * 0.76f, y + s * 0.3f);
            c.drawPath(tick, p);
            p.setStyle(Paint.Style.FILL);
        }
        if (on) {
            float edge = Math.max(4, side * 0.035f);
            p.setColor(Theme.BG);
            frame(c, edge, side, edge * 0.45f);
            p.setColor(Theme.FOCUS);
            frame(c, 0, side, edge);
        }
    }

    private void frame(Canvas c, float in, float side, float edge) {
        c.drawRect(in, in, side - in, in + edge, p);
        c.drawRect(in, side - in - edge, side - in, side - in, p);
        c.drawRect(in, in + edge, in + edge, side - in - edge, p);
        c.drawRect(side - in - edge, in + edge, side - in, side - in - edge, p);
    }

    /** a plus on a tile of its own: one more game. */
    void plus(Canvas c, float x, float side, float near) {
        p.setShader(null);
        p.setStyle(Paint.Style.FILL);
        p.setColor(Poster.mix(Theme.BG, Theme.LIT, 0.1f + 0.9f * near));
        c.drawRect(x, 0, x + side, side, p);
        p.setColor(Poster.mix(Poster.mix(Theme.BG, Theme.TEXT, 0.7f), Theme.ON_LIT, near));
        float arm = side * 0.17f, thick = side * 0.035f, m = side / 2;
        c.drawRect(x + m - arm, m - thick, x + m + arm, m + thick, p);
        c.drawRect(x + m - thick, m - arm, x + m + thick, m + arm, p);
    }

    // ---- the controls screen, whole

    /** the games as the controls have them. */
    static final class Shelf {
        final java.util.List<Bitmap> icons = new java.util.ArrayList<>();
        final java.util.List<String> letters = new java.util.ArrayList<>();
        /** the one at the middle, between two on its way; one past the games is the plus. */
        float at;
        String play = "Play", line = "";
        String[] actions = {};
        /** no games: words and what to do about it, in the strip's place. */
        boolean none;
    }

    void shelf(Canvas c, Shelf s, String pressed, float w, float h, Hits hits) {
        hits.clear();
        float big = s.none ? 0 : big(Math.min(h * 0.44f, w * 0.38f)), side = big / 2;
        if (!s.none) {
            for (int i = 0; i <= s.icons.size(); i++) {
                float x = place(i, s.at, w / 2, side), near = near(i, s.at), wide = side + side * near;
                if (x >= w || x + wide <= 0) {
                    continue;
                }
                if (i == s.icons.size()) {
                    plus(c, x, wide, near);
                } else {
                    tile(c, s.icons.get(i), s.letters.get(i), x, 0, wide, near);
                }
                hits.add(String.valueOf(i), x, 0, x + wide, wide);
            }
        }
        float left = h - big, size = Math.max(28, Math.min(46, Math.min(left * 0.195f, w * 0.1f))), small = Math.max(15, Math.min(20, left * 0.088f));
        float base = big + left * (s.line.isEmpty() ? 0.4f : 0.34f);
        action(c, "A", s.play, w / 2, base, size, w * 0.8f, pressed, hits);
        if (!s.line.isEmpty()) {
            type(reading, small, 0);
            int more = p.measureText(s.line) > w * 0.86f ? 2 : 1;
            lines(c, s.line, reading, small, Theme.TEXT, w / 2, base + size * 0.36f + small * 1.2f, w * 0.86f, more, 0);
            base += small * 1.3f * more;
        }
        if (s.actions.length > 0) {
            actions(c, s.actions, w / 2, Math.min(h - small, base + size * 0.55f + left * 0.17f), small, w - 32, pressed, hits);
        }
    }

    /** the build going on, or how it came out: the queue as a strip, the game, how far, and the steps. */
    void progress(Canvas c, Scene.Model m, String pressed, float w, float h, Hits hits) {
        hits.clear();
        boolean built = "built".equals(m.kind);
        int now = Math.max(0, m.marks.indexOf(4));
        float big = big(Math.min(h * 0.4f, w * 0.34f)), side = big / 2;
        for (int i = 0; i < m.icons.size(); i++) {
            boolean lit = built ? m.marks.get(i) == 2 : i == now;
            float x = built ? w / 2 + (i - m.icons.size() / 2f) * side : place(i, now, w / 2, side), wide = !built && lit ? big : side;
            if (built && m.icons.size() * side > w) {
                x = i * side;
            }
            if (x < w && x + wide > 0) {
                tile(c, m.icons.get(i), Scene.letters(m.names.get(i)), x, 0, wide, lit ? 1 : 0);
            }
        }
        float rest = h - (built ? side : big), top = h - rest, most = w - 48;
        if (built) {
            float size = Math.min(40, rest * 0.13f), small = Math.max(14, Math.min(18, rest * 0.06f));
            word(c, m.title, w / 2, top + rest * 0.2f, size, most, 0, Theme.TEXT);
            text(c, m.queue, reading, small, Theme.TEXT, w / 2, top + rest * 0.2f + small * 1.7f, most, 0);
            float base = top + rest * 0.2f + small * 3.6f;
            for (String each : m.failed.split("\n")) {
                if (!each.isEmpty() && base < h - rest * 0.3f) {
                    base = lines(c, each, reading, Math.max(14, small - 2), Theme.TEXT, w / 2, base, Math.min(most, 540), 3, 0) + 4;
                }
            }
            actions(c, new String[] {"START=Build more"}, w / 2, h - rest * 0.13f, small + 1, most, pressed, hits);
            return;
        }
        float name = Math.min(34, rest * 0.15f), far = Math.min(50, rest * 0.2f), small = Math.max(14, Math.min(20, rest * 0.085f));
        float base = top + rest * 0.11f + name * 0.75f;
        word(c, m.title, w / 2, base, name, most, 0, Theme.TEXT);
        base += far * 1.15f;
        word(c, m.permille >= 0 ? m.permille / 10 + "%" : Scene.clock(m.seconds), w / 2, base, far, most, 0, Theme.TEXT);
        base += small * 2.1f;
        steps(c, m.step, w / 2, base, small, most);
        base += small * 1.9f;
        text(c, m.queue + ". You can leave, it goes on.", reading, Math.max(14, small - 3), Theme.QUIET, w / 2, base, most, 0);
    }

    /** a setting's choices, what's chosen in a word, and what that does. */
    void head(Canvas c, String[] pictures, String[] labels, float at, String word, String line, float w, float h, Hits hits) {
        hits.clear();
        float high = h * 0.56f, side = Math.min(high * 0.667f, w * 0.17f);
        choices(c, pictures, labels, at, w, side, high, hits);
        float size = Math.min(44, h * 0.18f), small = Math.max(14, Math.min(19, h * 0.078f));
        float base = high + h * 0.075f + size * 0.72f;
        word(c, word, w / 2, base, size, w - 48, 0, Theme.TEXT);
        lines(c, line, reading, small, Theme.TEXT, w / 2, base + small * 1.5f, Math.min(w - 40, 580), h - base > small * 3.2f ? 2 : 1, 0);
    }
}
