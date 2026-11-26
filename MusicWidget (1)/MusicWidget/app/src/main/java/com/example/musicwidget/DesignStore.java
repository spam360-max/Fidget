package com.example.musicwidget;

import android.content.Context;
import java.io.*;
import java.nio.charset.StandardCharsets;
import org.json.JSONException;
import org.json.JSONObject;

class DesignStore {
    static JSONObject load(Context c) throws IOException, JSONException {
        String saved = c.getSharedPreferences("widget", 0).getString("json", null);
        if (saved == null) {
            try (InputStream in = c.getAssets().open("default.json")) { saved = read(in); }
        }
        return new JSONObject(saved);
    }

    /** Rejects files that are not widget designs before saving them. */
    static void save(Context c, String json) throws JSONException {
        JSONObject d = new JSONObject(json);
        if (d.getDouble("width") <= 0 || d.getDouble("height") <= 0)
            throw new JSONException("width and height must be positive");
        d.getJSONObject("background");
        d.getJSONArray("layers");
        c.getSharedPreferences("widget", 0).edit().putString("json", json).apply();
    }

    /** Forgets edits and imports, going back to the built-in design. */
    static void reset(Context c) {
        c.getSharedPreferences("widget", 0).edit().remove("json").apply();
    }

    static String read(InputStream in) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        for (int n; (n = in.read(buf)) != -1; ) out.write(buf, 0, n);
        return new String(out.toByteArray(), StandardCharsets.UTF_8);
    }
}
