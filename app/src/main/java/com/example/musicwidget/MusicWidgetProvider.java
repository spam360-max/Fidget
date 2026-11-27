package com.example.musicwidget;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.*;
import android.graphics.*;
import android.media.session.MediaController;
import android.media.session.PlaybackState;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.RemoteViews;
import java.util.ArrayList;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONObject;

public class MusicWidgetProvider extends AppWidgetProvider {
    private static final String PREV = "prev", PLAY = "play", NEXT = "next";

    @Override public void onUpdate(Context c, AppWidgetManager m, int[] ids) { redraw(c); }

    @Override public void onDeleted(Context c, int[] ids) {
        for (int id : ids) DesignStore.unbind(c, id);
    }

    @Override public void onAppWidgetOptionsChanged(Context c, AppWidgetManager m, int id, Bundle o) {
        redraw(c);
    }

    @Override public void onReceive(Context c, Intent intent) {
        super.onReceive(c, intent);
        String action = intent.getAction();
        MediaListener listener = MediaListener.instance;
        if (action == null || listener == null) return;
        if (!action.equals(PREV) && !action.equals(PLAY) && !action.equals(NEXT)) return;
        MediaController media = listener.current();
        if (media == null) return;
        MediaController.TransportControls t = media.getTransportControls();
        if (action.equals(PREV)) t.skipToPrevious();
        else if (action.equals(NEXT)) t.skipToNext();
        else {
            PlaybackState s = media.getPlaybackState();
            if (s != null && s.getState() == PlaybackState.STATE_PLAYING) t.pause();
            else t.play();
        }
    }

    static final Class<?>[] SIZES = {Widget2x1.class, Widget2x2.class, Widget4x1.class,
        MusicWidgetProvider.class, Widget4x3.class, Widget4x4.class};
    static final String[] SIZE_NAMES = {"2 x 1", "2 x 2", "4 x 1", "4 x 2", "4 x 3", "4 x 4"};

    private static List<Integer> allIds(Context c, AppWidgetManager manager) {
        List<Integer> ids = new ArrayList<>();
        for (Class<?> size : SIZES)
            for (int id : manager.getAppWidgetIds(new ComponentName(c, size))) ids.add(id);
        return ids;
    }

    static void redraw(Context c) {
        if (MediaListener.instance != null) MediaListener.instance.refresh(true);
        else draw(c, LastPlayed.load(c));
    }

    static void draw(Context c, NowPlaying now) {
        AppWidgetManager manager = AppWidgetManager.getInstance(c);
        float density = c.getResources().getDisplayMetrics().density;
        for (int id : allIds(c, manager)) {
            try {
                JSONObject design = DesignStore.forWidget(c, id);
                Bundle o = manager.getAppWidgetOptions(id);
                boolean portrait = c.getResources().getConfiguration().orientation == 1;
                int wDp = o.getInt(portrait ? AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH
                    : AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH);
                int hDp = o.getInt(portrait ? AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT
                    : AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT);
                float baseW = (float) design.getDouble("width");
                float baseH = (float) design.getDouble("height");
                float viewW = (wDp > 0 ? wDp : baseW) * density;
                float viewH = (hDp > 0 ? hDp : baseH) * density;
                design = Fit.toShape(design, viewW, viewH);
                float dw = (float) design.getDouble("width"), dh = (float) design.getDouble("height");

                // Cap the bitmap size: oversized widget bitmaps are rejected by Android.
                float k = Math.min(1, 800 / Math.max(viewW, viewH));
                int bw = Math.max(1, Math.round(viewW * k)), bh = Math.max(1, Math.round(viewH * k));
                float scale = Math.min(bw / dw, bh / dh);
                Bitmap bitmap = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888);
                Canvas canvas = new Canvas(bitmap);
                canvas.translate((bw - dw * scale) / 2, (bh - dh * scale) / 2);
                canvas.scale(scale, scale);
                Renderer.draw(canvas, design, now, c.getAssets());

                RemoteViews views = new RemoteViews(c.getPackageName(), R.layout.widget);
                views.setImageViewBitmap(R.id.canvas, bitmap);
                placeControls(c, views, design, viewW, viewH);
                // Taps outside the control areas land here.
                views.setOnClickPendingIntent(R.id.canvas, openApp(c, design.optString("openApp")));
                manager.updateAppWidget(id, views);
            } catch (Exception e) {
                Log.e("MusicWidget", "Could not draw widget", e);
            }
        }
    }

    /** Opens the chosen app, or does nothing if none is chosen or it was uninstalled. */
    private static PendingIntent openApp(Context c, String packageName) {
        Intent launch = packageName.isEmpty() ? null
            : c.getPackageManager().getLaunchIntentForPackage(packageName);
        if (launch == null) return button(c, "none");
        return PendingIntent.getActivity(c, 0, launch,
            PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    /** Pads the row of tap areas so it covers the design's "controls" layer. */
    private static void placeControls(Context c, RemoteViews views, JSONObject design,
            float viewW, float viewH) throws Exception {
        JSONArray layers = design.getJSONArray("layers");
        views.setViewVisibility(R.id.controls, View.GONE);
        for (int i = 0; i < layers.length(); i++) {
            JSONObject l = layers.getJSONObject(i);
            if (!l.optString("type").equals("controls")) continue;
            float dw = (float) design.getDouble("width"), dh = (float) design.getDouble("height");
            float s = Math.min(viewW / dw, viewH / dh);
            float left = (viewW - dw * s) / 2 + (float) l.getDouble("x") * s;
            float top = (viewH - dh * s) / 2 + (float) l.getDouble("y") * s;
            float right = viewW - left - (float) l.getDouble("w") * s;
            float bottom = viewH - top - (float) l.getDouble("h") * s;
            views.setViewPadding(R.id.controls, Math.max(0, (int) left), Math.max(0, (int) top),
                Math.max(0, (int) right), Math.max(0, (int) bottom));
            views.setViewVisibility(R.id.controls, View.VISIBLE);
            views.setOnClickPendingIntent(R.id.prev, button(c, PREV));
            views.setOnClickPendingIntent(R.id.play, button(c, PLAY));
            views.setOnClickPendingIntent(R.id.next, button(c, NEXT));
        }
    }

    private static PendingIntent button(Context c, String action) {
        Intent i = new Intent(c, MusicWidgetProvider.class).setAction(action);
        return PendingIntent.getBroadcast(c, 0, i, PendingIntent.FLAG_IMMUTABLE);
    }
}
