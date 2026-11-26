package com.example.musicwidget;

/** Picks widget colors from album art pixels. Plain Java, no Android classes. */
class ArtPalette {
    final int dominant, secondary;

    ArtPalette(int[] pixels) {
        // Group similar colors into 512 buckets and count each.
        int[] count = new int[512];
        long[] r = new long[512], g = new long[512], b = new long[512];
        for (int c : pixels) {
            if ((c >>> 24) < 128) continue;
            int red = c >> 16 & 255, green = c >> 8 & 255, blue = c & 255;
            int i = (red >> 5) << 6 | (green >> 5) << 3 | blue >> 5;
            count[i]++; r[i] += red; g[i] += green; b[i] += blue;
        }
        int[] color = new int[512];
        int first = -1;
        for (int i = 0; i < 512; i++) {
            if (count[i] == 0) continue;
            color[i] = rgb((int) (r[i] / count[i]), (int) (g[i] / count[i]), (int) (b[i] / count[i]));
            if (first < 0 || count[i] > count[first]) first = i;
        }
        dominant = first < 0 ? 0xFF808080 : color[first];
        // Secondary: a common color that looks clearly different from the dominant one.
        int second = -1;
        double best = 0;
        for (int i = 0; i < 512; i++) {
            if (count[i] < Math.max(1, pixels.length / 100)) continue;
            double d = distance(color[i], dominant);
            if (d < 60) continue;
            double score = count[i] * d;
            if (score > best) { best = score; second = i; }
        }
        // One-color covers get a shifted version of the dominant color.
        secondary = second >= 0 ? color[second]
            : mix(dominant, luminance(dominant) < 0.18 ? 0xFFFFFFFF : 0xFF000000, 0.4);
    }

    /**
     * rule: complement, dominant, secondary or contrast.
     * readable: lighten or darken until it stands out from the dominant color.
     */
    int pick(String rule, boolean readable) {
        if (rule.equals("contrast"))
            return contrast(0xFFFFFFFF, dominant) >= contrast(0xFF111111, dominant)
                ? 0xFFFFFFFF : 0xFF111111;
        int c = rule.equals("dominant") ? dominant
            : rule.equals("secondary") ? secondary : complement(dominant);
        if (!readable) return c;
        int target = contrast(0xFFFFFFFF, dominant) >= contrast(0xFF000000, dominant)
            ? 0xFFFFFFFF : 0xFF000000;
        int out = c;
        for (int step = 1; step <= 20 && contrast(out, dominant) < 3.0; step++)
            out = mix(c, target, step / 20.0);
        return out;
    }

    /** Opposite hue: mirroring each channel within the color's own min-max range. */
    static int complement(int c) {
        int red = c >> 16 & 255, green = c >> 8 & 255, blue = c & 255;
        int sum = Math.max(red, Math.max(green, blue)) + Math.min(red, Math.min(green, blue));
        return rgb(sum - red, sum - green, sum - blue);
    }

    static double contrast(int a, int b) {
        double x = luminance(a), y = luminance(b);
        return (Math.max(x, y) + 0.05) / (Math.min(x, y) + 0.05);
    }

    private static double luminance(int c) {
        return 0.2126 * linear(c >> 16 & 255) + 0.7152 * linear(c >> 8 & 255)
            + 0.0722 * linear(c & 255);
    }

    private static double linear(int v) {
        double s = v / 255.0;
        return s <= 0.04045 ? s / 12.92 : Math.pow((s + 0.055) / 1.055, 2.4);
    }

    private static double distance(int a, int b) {
        int x = (a >> 16 & 255) - (b >> 16 & 255), y = (a >> 8 & 255) - (b >> 8 & 255),
            z = (a & 255) - (b & 255);
        return Math.sqrt(x * x + y * y + z * z);
    }

    private static int mix(int a, int b, double t) {
        return rgb(channel(a >> 16, b >> 16, t), channel(a >> 8, b >> 8, t), channel(a, b, t));
    }

    private static int channel(int a, int b, double t) {
        return (int) Math.round((a & 255) * (1 - t) + (b & 255) * t);
    }

    private static int rgb(int r, int g, int b) { return 0xFF000000 | r << 16 | g << 8 | b; }
}
