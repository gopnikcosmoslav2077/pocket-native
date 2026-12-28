package io.github.pocketnative;

import android.graphics.Bitmap;

/**
 * A game's 48 pixel icon as a poster: a few flat inks with smooth edges, the
 * colour behind the picture taken away, since that colour is the screen's.
 *
 * Reading an icon's inks takes a few milliseconds, drawing it large tens of
 * them, so both are done off the main thread.
 */
final class Poster {
    /** an icon's side, in pixels. */
    static final int SIDE = 48;
    /** inks to look for: enough for a face, few enough to stay flat. */
    private static final int INKS = 8;
    /** colours nearer than this are one, by eye. */
    private static final float SAME = 34;

    /** the colour the screens take, and the one all writing on it is in. */
    final int flood, ink;
    /** how much of the icon is the picture, 0 to 1: near 1 for one with no plain ground. */
    final float share;
    private final int[] colors;
    /** the ink each pixel is, colors.length where it's the ground. */
    private final byte[] at;
    /** the same with the ground's own ink, for a picture edge to edge. */
    private final byte[] whole;
    private final int[] pixels;
    /** where the picture is on the icon: its first and last columns and rows, the last ones past it. */
    int left = SIDE, top = SIDE, right, bottom;

    private Poster(int flood, int ink, float share, int[] colors, byte[] at, byte[] whole, int[] pixels) {
        this.flood = flood;
        this.ink = ink;
        this.share = share;
        this.colors = colors;
        this.at = at;
        this.whole = whole;
        this.pixels = pixels;
        for (int i = 0; i < at.length; i++) {
            if (at[i] != INKS) {
                left = Math.min(left, i % SIDE);
                right = Math.max(right, i % SIDE + 1);
                top = Math.min(top, i / SIDE);
                bottom = Math.max(bottom, i / SIDE + 1);
            }
        }
        if (right == 0) {
            left = top = 0;
            right = bottom = SIDE;
        }
    }

    /** whether the picture runs off both sides: a view of somewhere, not a thing on a ground. */
    boolean scenery() {
        return left <= 1 && right >= SIDE - 1;
    }

    static Poster of(Bitmap icon) {
        Bitmap even = icon.getWidth() == SIDE && icon.getHeight() == SIDE ? icon : Bitmap.createScaledBitmap(icon, SIDE, SIDE, true);
        int[] pixels = new int[SIDE * SIDE];
        even.getPixels(pixels, 0, SIDE, 0, 0, SIDE, SIDE);
        int[] colors = new int[INKS];
        byte[] whole = new byte[pixels.length];
        inks(pixels, colors, whole);
        // the ground is what most of the edge is
        int[] edge = new int[INKS];
        for (int i = 0; i < SIDE; i++) {
            edge[whole[i]]++;
            edge[whole[(SIDE - 1) * SIDE + i]]++;
            edge[whole[i * SIDE]]++;
            edge[whole[i * SIDE + SIDE - 1]]++;
        }
        int ground = 0;
        for (int k = 1; k < INKS; k++) {
            ground = edge[k] > edge[ground] ? k : ground;
        }
        for (int i = 0; i < whole.length; i++) {
            if (apart(colors[whole[i]], colors[ground]) < SAME) {
                whole[i] = (byte) ground;
            }
        }
        clean(whole, colors);
        byte[] at = whole.clone();
        int gone = outside(at, ground);
        int[] counts = new int[INKS];
        for (byte k : at) {
            if (k < INKS) {
                counts[k]++;
            }
        }
        int flood = floodOf(colors, ground, counts, whole.length);
        return new Poster(flood, inkOf(colors, counts, flood), 1 - gone / (float) whole.length, colors, at, whole, pixels);
    }

    // ---- reading the icon

    /** the icon's inks by k-means, started from colours as far from each other as there are. */
    private static void inks(int[] pixels, int[] colors, byte[] at) {
        float[][] mid = new float[INKS][3];
        float[] far = new float[pixels.length];
        java.util.Arrays.fill(far, Float.MAX_VALUE);
        int next = 0;
        for (int k = 0; k < INKS; k++) {
            for (int c = 0; c < 3; c++) {
                mid[k][c] = pixels[next] >> 16 - 8 * c & 255;
            }
            float most = -1;
            for (int i = 0; i < pixels.length; i++) {
                far[i] = Math.min(far[i], apart(pixels[i], mid[k]));
                // a lone odd pixel is no ink: two of a kind side by side to start from
                if (far[i] > most && i % SIDE > 0 && apart(pixels[i], pixels[i - 1]) < SAME) {
                    most = far[i];
                    next = i;
                }
            }
        }
        for (int round = 0; round < 12; round++) {
            float[][] sum = new float[INKS][4];
            for (int i = 0; i < pixels.length; i++) {
                int best = 0;
                float least = Float.MAX_VALUE;
                for (int k = 0; k < INKS; k++) {
                    float d = apart(pixels[i], mid[k]);
                    if (d < least) {
                        least = d;
                        best = k;
                    }
                }
                at[i] = (byte) best;
                for (int c = 0; c < 3; c++) {
                    sum[best][c] += pixels[i] >> 16 - 8 * c & 255;
                }
                sum[best][3]++;
            }
            for (int k = 0; k < INKS; k++) {
                for (int c = 0; c < 3 && sum[k][3] > 0; c++) {
                    mid[k][c] = sum[k][c] / sum[k][3];
                }
            }
        }
        for (int k = 0; k < INKS; k++) {
            colors[k] = 0xFF000000 | Math.round(mid[k][0]) << 16 | Math.round(mid[k][1]) << 8 | Math.round(mid[k][2]);
        }
    }

    /**
     * a shade between the two inks it lies between is an edge's blur, not a
     * line: it goes to the nearer one.
     */
    private static void clean(byte[] at, int[] colors) {
        for (int round = 0; round < 3; round++) {
            byte[] was = at.clone();
            boolean changed = false;
            for (int y = 0; y < SIDE; y++) {
                for (int x = 0; x < SIDE; x++) {
                    int k = was[y * SIDE + x], same = 0, near = 0;
                    for (int b = Math.max(0, y - 1); b <= Math.min(SIDE - 1, y + 1); b++) {
                        for (int a = Math.max(0, x - 1); a <= Math.min(SIDE - 1, x + 1); a++) {
                            same += was[b * SIDE + a] == k ? 1 : 0;
                            near |= 1 << was[b * SIDE + a];
                        }
                    }
                    if (same >= 6) {
                        continue;
                    }
                    float least = SAME;
                    for (int m = 0; m < INKS; m++) {
                        for (int n = m + 1; n < INKS; n++) {
                            if (m == k || n == k || (near >> m & 1) == 0 || (near >> n & 1) == 0) {
                                continue;
                            }
                            float along = 0, long2 = 0, off = 0;
                            for (int c = 16; c >= 0; c -= 8) {
                                float from = colors[m] >> c & 255, d = (colors[n] >> c & 255) - from;
                                along += ((colors[k] >> c & 255) - from) * d;
                                long2 += d * d;
                            }
                            if (long2 < 900) {
                                continue;
                            }
                            along /= long2;
                            for (int c = 16; c >= 0; c -= 8) {
                                float from = colors[m] >> c & 255, d = (colors[n] >> c & 255) - from, gap = from + along * d - (colors[k] >> c & 255);
                                off += gap * gap;
                            }
                            off = (float) Math.sqrt(off);
                            if (along > 0.12f && along < 0.88f && off < least) {
                                least = off;
                                at[y * SIDE + x] = (byte) (along < 0.5f ? m : n);
                                changed = true;
                            }
                        }
                    }
                }
            }
            if (!changed) {
                return;
            }
        }
    }

    /** the ground joined to the edges made INKS, the same colour inside the picture left; how many pixels went. */
    private static int outside(byte[] at, int ground) {
        int[] todo = new int[at.length * 4 + SIDE * 4];
        int count = 0, gone = 0;
        for (int i = 0; i < SIDE; i++) {
            for (int spot : new int[] {i, (SIDE - 1) * SIDE + i, i * SIDE, i * SIDE + SIDE - 1}) {
                todo[count++] = spot;
            }
        }
        while (count > 0) {
            int spot = todo[--count];
            if (at[spot] != ground) {
                continue;
            }
            at[spot] = INKS;
            gone++;
            int x = spot % SIDE;
            if (x > 0) {
                todo[count++] = spot - 1;
            }
            if (x < SIDE - 1) {
                todo[count++] = spot + 1;
            }
            if (spot >= SIDE) {
                todo[count++] = spot - SIDE;
            }
            if (spot < at.length - SIDE) {
                todo[count++] = spot + SIDE;
            }
        }
        return gone;
    }

    // ---- its two colours

    /**
     * the colour for the screens: the ground's. White, grey or black say
     * nothing of the game, so one of those takes the picture's strongest
     * colour instead, deep enough for the picture to stand on.
     */
    private static int floodOf(int[] colors, int ground, int[] counts, int all) {
        int from = colors[ground];
        if (vivid(from) >= 0.16f) {
            return from;
        }
        int best = -1;
        float most = 0;
        for (int k = 0; k < INKS; k++) {
            float score = counts[k] * vivid(colors[k]) * vivid(colors[k]);
            if (k != ground && counts[k] > all / 50 && vivid(colors[k]) > 0.3f && score > most) {
                most = score;
                best = k;
            }
        }
        if (best < 0) {
            // no colour in it at all: a soft grey, never glaring
            return light(from) > 0.6f ? 0xFFD9DBDF : light(from) < 0.02f ? 0xFF1D2026 : from;
        }
        return light(from) > 0.4f ? mix(colors[best], 0xFFFFFFFF, 0.62f) : mix(colors[best], 0xFF000000, 0.55f);
    }

    /**
     * the colour to write in: the picture's own that's strongest beside the
     * flood, taken lighter or darker until it reads well; else the flood's own
     * shade, dark or light.
     */
    static int inkOf(int[] colors, int[] counts, int flood) {
        int from = flood;
        float most = 0;
        for (int k = 0; colors != null && k < INKS; k++) {
            float stands = Math.min(8, contrast(colors[k], flood));
            float score = stands * (0.35f + vivid(colors[k]));
            if (counts[k] >= 12 && stands >= 2.4f && score > most) {
                most = score;
                from = colors[k];
            }
        }
        boolean dark = most > 0 ? light(from) < light(flood) : contrast(0xFF000000, flood) > contrast(0xFFFFFFFF, flood);
        if (contrast(dark ? 0xFF000000 : 0xFFFFFFFF, flood) < 5.5f) {
            dark = !dark;
        }
        // a middling flood has no more than this to give
        float enough = Math.min(7, contrast(dark ? 0xFF000000 : 0xFFFFFFFF, flood) * 0.86f);
        for (float by = most > 0 ? 0 : 0.6f; by < 1; by += 0.05f) {
            int shade = deepen(from, dark, by);
            if (contrast(shade, flood) >= enough) {
                return shade;
            }
        }
        return dark ? 0xFF000000 : 0xFFFFFFFF;
    }

    /** darker by turning it down, which keeps its hue; lighter by mixing in white. */
    private static int deepen(int color, boolean dark, float by) {
        if (!dark) {
            return mix(color, 0xFFFFFFFF, by);
        }
        // a pale colour's hue is faint: brought out as it goes down
        int low = Math.min(color >> 16 & 255, Math.min(color >> 8 & 255, color & 255));
        int out = 0xFF;
        for (int c = 16; c >= 0; c -= 8) {
            out = out << 8 | Math.max(0, Math.round(((color >> c & 255) - low * 0.6f * by) * (1 - by)));
        }
        return out;
    }

    static int mix(int from, int to, float by) {
        int out = 0xFF;
        for (int c = 16; c >= 0; c -= 8) {
            int a = from >> c & 255, b = to >> c & 255;
            out = out << 8 | Math.round(a + (b - a) * by);
        }
        return out;
    }

    /** how far from grey, 0 to 1. */
    private static float vivid(int color) {
        int r = color >> 16 & 255, g = color >> 8 & 255, b = color & 255;
        return (Math.max(r, Math.max(g, b)) - Math.min(r, Math.min(g, b))) / 255f;
    }

    /** how light to the eye, 0 to 1. */
    static float light(int color) {
        double sum = 0;
        double[] part = {0.2126, 0.7152, 0.0722};
        for (int c = 0; c < 3; c++) {
            double v = (color >> 16 - 8 * c & 255) / 255.0;
            sum += part[c] * (v <= 0.04045 ? v / 12.92 : Math.pow((v + 0.055) / 1.055, 2.4));
        }
        return (float) sum;
    }

    static float contrast(int a, int b) {
        float x = light(a), y = light(b);
        return (Math.max(x, y) + 0.05f) / (Math.min(x, y) + 0.05f);
    }

    private static float apart(int a, int b) {
        float r = (a >> 16 & 255) - (b >> 16 & 255), g = (a >> 8 & 255) - (b >> 8 & 255), u = (a & 255) - (b & 255);
        return (float) Math.sqrt(r * r + g * g + u * u);
    }

    private static float apart(int a, float[] b) {
        float r = (a >> 16 & 255) - b[0], g = (a >> 8 & 255) - b[1], u = (a & 255) - b[2];
        return (float) Math.sqrt(r * r + g * g + u * u);
    }

    // ---- drawing it

    /** the picture, so many pixels square; its ground clear, or filled in for one shown edge to edge. */
    Bitmap draw(int size, boolean filled) {
        byte[] from = filled ? whole : at;
        int[] inks = java.util.Arrays.copyOf(colors, INKS + 1);
        inks[INKS] = 0;
        // each place takes the ink most of what's round it is, near weighing more: the staircases go, the corners stay
        final int reach = 3;
        float[][] weigh = new float[size][2 * reach + 1];
        int[] middle = new int[size];
        for (int i = 0; i < size; i++) {
            float spot = (i + 0.5f) * SIDE / size - 0.5f;
            middle[i] = Math.round(spot);
            for (int d = -reach; d <= reach; d++) {
                float off = middle[i] + d - spot;
                weigh[i][d + reach] = (float) Math.exp(-off * off / (2 * 0.86f * 0.86f));
            }
        }
        // where all that's round a pixel is one ink there's nothing to weigh
        boolean[] plain = new boolean[from.length];
        for (int y = 0; y < SIDE; y++) {
            for (int x = 0; x < SIDE; x++) {
                boolean one = true;
                for (int b = -reach; b <= reach && one; b++) {
                    for (int a = -reach; a <= reach && one; a++) {
                        one = from[hold(y + b) * SIDE + hold(x + a)] == from[y * SIDE + x];
                    }
                }
                plain[y * SIDE + x] = one;
            }
        }
        // how much one pixel of the poster changes the weights by, for its edges' softness
        float soft = 0.9f * SIDE / size;
        int[] out = new int[size * size];
        float[] sum = new float[INKS + 1];
        for (int y = 0; y < size; y++) {
            int cy = hold(middle[y]);
            for (int x = 0; x < size; x++) {
                int cx = hold(middle[x]);
                if (plain[cy * SIDE + cx]) {
                    out[y * size + x] = inks[from[cy * SIDE + cx]];
                    continue;
                }
                java.util.Arrays.fill(sum, 0);
                float all = 0;
                for (int b = -reach; b <= reach; b++) {
                    int line = hold(middle[y] + b) * SIDE;
                    for (int a = -reach; a <= reach; a++) {
                        float w = weigh[y][b + reach] * weigh[x][a + reach];
                        sum[from[line + hold(middle[x] + a)]] += w;
                        all += w;
                    }
                }
                int first = 0, second = -1;
                for (int k = 1; k <= INKS; k++) {
                    if (sum[k] > sum[first]) {
                        second = first;
                        first = k;
                    } else if (second < 0 || sum[k] > sum[second]) {
                        second = k;
                    }
                }
                float lead = (sum[first] - sum[second]) / all / soft;
                out[y * size + x] = lead >= 1 || sum[second] == 0 ? inks[first] : blend(inks[first], inks[second], 0.5f - 0.5f * lead);
            }
        }
        Bitmap made = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        made.setPixels(out, 0, size, 0, 0, size, size);
        return made;
    }

    private static int hold(int at) {
        return at < 0 ? 0 : at >= SIDE ? SIDE - 1 : at;
    }

    /** two inks mixed, one of them maybe clear. */
    private static int blend(int a, int b, float by) {
        if (a == 0) {
            return Math.round(by * 255) << 24 | b & 0xFFFFFF;
        }
        if (b == 0) {
            return Math.round((1 - by) * 255) << 24 | a & 0xFFFFFF;
        }
        return mix(a, b, by);
    }

    /** the icon in blocks, so many across, each the ink nearest to what it covers: the picture still coming. */
    Bitmap blocks(int across) {
        int[] out = new int[across * across];
        for (int y = 0; y < across; y++) {
            for (int x = 0; x < across; x++) {
                int x0 = x * SIDE / across, x1 = Math.max(x0 + 1, (x + 1) * SIDE / across), y0 = y * SIDE / across, y1 = Math.max(y0 + 1, (y + 1) * SIDE / across);
                float[] sum = new float[3];
                for (int b = y0; b < y1; b++) {
                    for (int a = x0; a < x1; a++) {
                        for (int c = 0; c < 3; c++) {
                            sum[c] += (pixels[b * SIDE + a] >> 16 - 8 * c & 255) / (float) ((x1 - x0) * (y1 - y0));
                        }
                    }
                }
                int best = 0;
                for (int k = 1; k < INKS; k++) {
                    best = apart(colors[k], sum) < apart(colors[best], sum) ? k : best;
                }
                out[y * across + x] = colors[best];
            }
        }
        Bitmap made = Bitmap.createBitmap(across, across, Bitmap.Config.ARGB_8888);
        made.setPixels(out, 0, across, 0, 0, across, across);
        return made;
    }
}
