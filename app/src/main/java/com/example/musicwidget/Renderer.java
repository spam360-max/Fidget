package com.example.musicwidget;

import android.content.res.AssetManager;
import android.graphics.*;
import android.text.TextPaint;
import android.text.TextUtils;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Draws the exported design onto a bitmap, in the design's own coordinates. */
class Renderer {
    static void draw(Canvas canvas, JSONObject design, NowPlaying now, AssetManager assets) throws JSONException {
        float width = (float) design.getDouble("width");
        float height = (float) design.getDouble("height");
        RectF bounds = new RectF(0, 0, width, height);
        JSONObject bg = design.getJSONObject("background");
        float radius = (float) bg.optDouble("radius", 0);

        Path clip = new Path();
        clip.addRoundRect(bounds, radius, radius, Path.Direction.CW);
        canvas.clipPath(clip);

        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setColor(color(bg.optString("color"), Color.WHITE));
        if (bg.optBoolean("useGradient")) {
            // CSS angles: 0 points up, 90 points right.
            double r = Math.toRadians(bg.optDouble("angle", 180));
            float dx = (float) Math.sin(r), dy = (float) -Math.cos(r);
            float half = (Math.abs(width * dx) + Math.abs(height * dy)) / 2;
            float cx = width / 2, cy = height / 2;
            paint.setColor(Color.BLACK);
            paint.setShader(new LinearGradient(cx - dx * half, cy - dy * half,
                cx + dx * half, cy + dy * half,
                color(bg.optString("from"), Color.WHITE),
                color(bg.optString("to"), Color.WHITE), Shader.TileMode.CLAMP));
        }
        canvas.drawRect(bounds, paint);

        JSONArray layers = design.getJSONArray("layers");
        for (int i = 0; i < layers.length(); i++) {
            JSONObject l = layers.getJSONObject(i);
            float x = (float) l.optDouble("x"), y = (float) l.optDouble("y");
            RectF box = new RectF(x, y, x + (float) l.optDouble("w"), y + (float) l.optDouble("h"));
            switch (l.optString("type")) {
                case "album": album(canvas, l, box, now.art); break;
                case "text": text(canvas, l, box, now, assets); break;
                case "progress": progress(canvas, l, box, now); break;
                case "controls": controls(canvas, l, box, now); break;
            }
        }
    }

    private static Paint fill(int color, double opacity) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(color);
        p.setAlpha((int) (Color.alpha(color) * opacity));
        return p;
    }

    private static void album(Canvas canvas, JSONObject l, RectF box, Bitmap art) {
        float r = (float) l.optDouble("radius");
        Paint p = fill(art == null ? 0xFFD8D2C4 : Color.BLACK, l.optDouble("opacity", 1));
        if (art != null) {
            // Center-crop the art to fill the box.
            BitmapShader shader = new BitmapShader(art, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
            float s = Math.max(box.width() / art.getWidth(), box.height() / art.getHeight());
            Matrix m = new Matrix();
            m.setScale(s, s);
            m.postTranslate(box.centerX() - art.getWidth() * s / 2,
                box.centerY() - art.getHeight() * s / 2);
            shader.setLocalMatrix(m);
            p.setShader(shader);
            p.setFilterBitmap(true);
        }
        canvas.drawRoundRect(box, r, r, p);
    }

    private static void text(Canvas canvas, JSONObject l, RectF box, NowPlaying now,
            AssetManager assets) {
        String bind = l.optString("bind");
        String value = bind.equals("title") ? now.title
            : bind.equals("artist") ? now.artist : l.optString("text");
        TextPaint p = new TextPaint(fill(layerColor(l, now.art), l.optDouble("opacity", 1)));
        float size = (float) l.optDouble("fontSize", 12);
        p.setTextSize(size);
        p.setTypeface(typeface(assets, l.optString("font"), l.optInt("weight", 400)));
        p.setLetterSpacing((float) l.optDouble("letterSpacing", 0) / size);
        String shown = TextUtils.ellipsize(value, p, box.width(), TextUtils.TruncateAt.END).toString();
        float x = box.left;
        String align = l.optString("align");
        if (align.equals("center")) x = box.centerX() - p.measureText(shown) / 2;
        if (align.equals("right")) x = box.right - p.measureText(shown);
        canvas.drawText(shown, x, box.centerY() - (p.ascent() + p.descent()) / 2, p);
    }

    /** Uses assets/fonts/heading.ttf or body.ttf if present, else the system font. */
    private static Typeface typeface(AssetManager assets, String role, int weight) {
        try {
            Typeface font = new Typeface.Builder(assets, "fonts/" + role + ".ttf")
                .setFontVariationSettings("'wght' " + weight).build();
            if (font != null) return font;
        } catch (RuntimeException e) {
            // Fall through to the system font.
        }
        return Typeface.create(weight >= 600 ? "sans-serif-medium" : "sans-serif", Typeface.NORMAL);
    }

    private static void progress(Canvas canvas, JSONObject l, RectF box, NowPlaying now) {
        float r = (float) l.optDouble("radius");
        double o = l.optDouble("opacity", 1);
        canvas.drawRoundRect(box, r, r, fill(color(l.optString("trackColor"), 0x1F000000), o));
        RectF done = new RectF(box);
        done.right = box.left + box.width() * now.progress;
        canvas.drawRoundRect(done, r, r, fill(layerColor(l, now.art), o));
    }

    private static void controls(Canvas canvas, JSONObject l, RectF box, NowPlaying now) {
        if (l.optBoolean("invisible")) return; // tap areas still work
        Paint p = fill(layerColor(l, now.art), l.optDouble("opacity", 1));
        p.setTextAlign(Paint.Align.CENTER);
        float iconSize = (float) l.optDouble("iconSize", 0); // 0 means automatic
        p.setTextSize(iconSize > 0 ? iconSize : box.height() * 0.4f);
        String[] icons = {l.optBoolean("showPrev", true) ? "⏮︎" : "",
            "⏯︎", l.optBoolean("showNext", true) ? "⏭︎" : ""};
        for (int i = 0; i < 3; i++)
            canvas.drawText(icons[i], box.left + box.width() * (i + 0.5f) / 3,
                box.centerY() - (p.ascent() + p.descent()) / 2, p);
    }

    /** "art" color mode: derive the color from the album art. */
    private static int layerColor(JSONObject l, Bitmap art) {
        int base = color(l.optString("color"), Color.BLACK);
        if (art == null || !l.optString("colorMode").equals("art")) return base;
        return palette(art).pick(l.optString("colorRule", "complement"),
            l.optBoolean("readable", true));
    }

    private static Bitmap paletteArt;
    private static ArtPalette paletteCache;

    private static synchronized ArtPalette palette(Bitmap art) {
        if (art != paletteArt) {
            Bitmap soft = art.copy(Bitmap.Config.ARGB_8888, false);
            Bitmap small = Bitmap.createScaledBitmap(soft, 64, 64, true);
            int[] pixels = new int[64 * 64];
            small.getPixels(pixels, 0, 64, 0, 0, 64, 64);
            paletteCache = new ArtPalette(pixels);
            paletteArt = art;
        }
        return paletteCache;
    }

    /** Handles #RRGGBB and CSS rgb()/rgba(). */
    static int color(String s, int fallback) {
        try {
            if (s.startsWith("rgb")) {
                String[] v = s.substring(s.indexOf('(') + 1, s.indexOf(')')).split(",");
                float a = v.length > 3 ? Float.parseFloat(v[3].trim()) : 1;
                return Color.argb(Math.round(a * 255), Integer.parseInt(v[0].trim()),
                    Integer.parseInt(v[1].trim()), Integer.parseInt(v[2].trim()));
            }
            return Color.parseColor(s);
        } catch (RuntimeException e) {
            return fallback;
        }
    }
}
