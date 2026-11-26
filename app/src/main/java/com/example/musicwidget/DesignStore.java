package com.example.musicwidget;

import android.content.Context;
import android.content.SharedPreferences;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** The widget library, plus which design each home screen widget shows. */
class DesignStore {
    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("widget", 0);
    }

    /** Design keys in the order added. The library is filled on first use. */
    static List<String> list(Context c) {
        List<String> keys = new ArrayList<>();
        try {
            JSONArray a = new JSONArray(prefs(c).getString("keys", "[]"));
            for (int i = 0; i < a.length(); i++) keys.add(a.getString(i));
            if (keys.isEmpty()) {
                // Keep the design saved by the previous version, if any.
                String first = prefs(c).getString("json", null);
                if (first == null) {
                    try (InputStream in = c.getAssets().open("default.json")) { first = read(in); }
                }
                keys.add(add(c, first));
            }
        } catch (IOException | JSONException e) {
            android.util.Log.e("MusicWidget", "Could not read library", e);
        }
        return keys;
    }

    static String add(Context c, String json) throws JSONException {
        validate(json);
        String key = UUID.randomUUID().toString();
        JSONArray keys = new JSONArray(prefs(c).getString("keys", "[]"));
        keys.put(key);
        prefs(c).edit().putString("design_" + key, json).putString("keys", keys.toString())
            .putString("default", key).apply();
        return key;
    }

    static void save(Context c, String key, String json) throws JSONException {
        validate(json);
        prefs(c).edit().putString("design_" + key, json).apply();
    }

    static JSONObject load(Context c, String key) throws JSONException {
        return new JSONObject(prefs(c).getString("design_" + key, "{}"));
    }

    static void delete(Context c, String key) {
        List<String> keys = list(c);
        keys.remove(key);
        prefs(c).edit().remove("design_" + key)
            .putString("keys", new JSONArray(keys).toString()).apply();
    }

    /** Used by widgets added from the phone's widget menu. */
    static void setDefault(Context c, String key) {
        prefs(c).edit().putString("default", key).apply();
    }

    static void bind(Context c, int widgetId, String key) {
        prefs(c).edit().putString("widget_" + widgetId, key).apply();
    }

    static void unbind(Context c, int widgetId) {
        prefs(c).edit().remove("widget_" + widgetId).apply();
    }

    /** A widget keeps the design it first showed, unless that design is deleted. */
    static JSONObject forWidget(Context c, int widgetId) throws JSONException {
        List<String> keys = list(c);
        String key = prefs(c).getString("widget_" + widgetId, null);
        if (!keys.contains(key)) {
            key = prefs(c).getString("default", null);
            if (!keys.contains(key)) key = keys.get(0);
            bind(c, widgetId, key);
        }
        return load(c, key);
    }

    /** Rejects files that are not widget designs. */
    private static void validate(String json) throws JSONException {
        JSONObject d = new JSONObject(json);
        if (d.getDouble("width") <= 0 || d.getDouble("height") <= 0)
            throw new JSONException("width and height must be positive");
        d.getJSONObject("background");
        JSONArray layers = d.getJSONArray("layers");
        for (int i = 0; i < layers.length(); i++) layers.getJSONObject(i);
    }

    static String read(InputStream in) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        for (int n; (n = in.read(buf)) != -1; ) out.write(buf, 0, n);
        return new String(out.toByteArray(), StandardCharsets.UTF_8);
    }
}
