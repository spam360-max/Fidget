package com.example.musicwidget;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Rearranges a design to fill a widget of a different shape without stretching text or icons. */
class Fit {
    static JSONObject toShape(JSONObject design, float viewW, float viewH) throws JSONException {
        if (!design.optBoolean("fillWidget", true)) return design;
        double w = design.getDouble("width"), h = design.getDouble("height");
        double unit = Math.min(viewW / w, viewH / h);
        double newW = viewW / unit, newH = viewH / unit;
        JSONObject out = new JSONObject(design.toString());
        out.put("width", newW).put("height", newH);
        JSONArray layers = out.getJSONArray("layers");
        for (int i = 0; i < layers.length(); i++) {
            JSONObject l = layers.getJSONObject(i);
            double x = l.optDouble("x", 0), y = l.optDouble("y", 0);
            double lw = l.optDouble("w", 0), lh = l.optDouble("h", 0);
            if (l.optString("type").equals("album")) {
                // Art grows with the widget; it is cropped when drawn, not distorted.
                l.put("x", x * newW / w).put("w", lw * newW / w);
                l.put("y", y * newH / h).put("h", lh * newH / h);
            } else {
                l.put("x", move(x, lw, w, newW));
                l.put("y", move(y, lh, h, newH));
            }
        }
        return out;
    }

    /** Parts near an edge keep their margin to it; parts in the middle stay proportional. */
    static double move(double start, double size, double oldSpan, double newSpan) {
        double center = start + size / 2;
        if (center < oldSpan / 3) return start;
        if (center > oldSpan * 2 / 3) return start + newSpan - oldSpan;
        return center * newSpan / oldSpan - size / 2;
    }
}
