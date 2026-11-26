package com.example.musicwidget;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.content.ClipData;
import android.content.ComponentName;
import android.content.Intent;
import android.graphics.*;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.View;
import android.widget.*;
import java.io.InputStream;
import java.util.List;
import org.json.JSONException;
import org.json.JSONObject;

/** The widget library: preview, add to home screen, edit and delete. */
public class MainActivity extends Activity {
    private LinearLayout library;
    private float density;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        density = getResources().getDisplayMetrics().density;
        LinearLayout root = column();
        int pad = (int) (16 * density);
        root.setPadding(pad, pad, pad, pad);
        root.addView(button("Allow notification access", v ->
            startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))));
        root.addView(button("Import widget JSON", v -> startActivityForResult(
            new Intent(Intent.ACTION_OPEN_DOCUMENT)
                .addCategory(Intent.CATEGORY_OPENABLE).setType("*/*")
                .putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true), 1)));
        library = column();
        root.addView(library);
        ScrollView scroll = new ScrollView(this);
        scroll.setFitsSystemWindows(true);
        scroll.addView(root);
        setContentView(scroll);
    }

    // Also runs when returning from the editor, so previews stay current.
    @Override protected void onResume() {
        super.onResume();
        showLibrary();
    }

    private void showLibrary() {
        library.removeAllViews();
        List<String> keys = DesignStore.list(this);
        NowPlaying song = NowPlaying.preview();
        for (String key : keys) {
            TextView name = new TextView(this);
            name.setTextSize(18);
            name.setPadding(0, (int) (24 * density), 0, (int) (8 * density));
            library.addView(name);
            try {
                JSONObject design = DesignStore.load(this, key);
                name.setText(design.optString("name", "Widget"));
                ImageView image = new ImageView(this);
                image.setImageBitmap(render(design, song));
                image.setAdjustViewBounds(true);
                library.addView(image, new LinearLayout.LayoutParams(-1, -2));
            } catch (Exception e) {
                name.setText("Can't preview this widget: " + e.getMessage());
            }
            library.addView(button("Add to home screen", v -> addToHome(key)));
            LinearLayout row = new LinearLayout(this);
            row.addView(button("Edit", v -> startActivity(
                new Intent(this, EditorActivity.class).putExtra("key", key))),
                new LinearLayout.LayoutParams(0, -2, 1));
            Button delete = button("Delete", v -> confirmDelete(key));
            delete.setEnabled(keys.size() > 1);
            row.addView(delete, new LinearLayout.LayoutParams(0, -2, 1));
            library.addView(row);
        }
    }

    private Bitmap render(JSONObject design, NowPlaying song) throws JSONException {
        float w = (float) design.getDouble("width"), h = (float) design.getDouble("height");
        float scale = 800 / Math.max(w, h);
        Bitmap bitmap = Bitmap.createBitmap(Math.max(1, Math.round(w * scale)),
            Math.max(1, Math.round(h * scale)), Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        canvas.scale(scale, scale);
        Renderer.draw(canvas, design, song, getAssets());
        return bitmap;
    }

    private void addToHome(String key) {
        DesignStore.setDefault(this, key);
        AppWidgetManager manager = getSystemService(AppWidgetManager.class);
        if (manager.isRequestPinAppWidgetSupported()) {
            // The system adds the new widget's ID, so this PendingIntent must be mutable.
            int flags = PendingIntent.FLAG_UPDATE_CURRENT
                | (Build.VERSION.SDK_INT >= 31 ? PendingIntent.FLAG_MUTABLE : 0);
            Intent done = new Intent(this, PinReceiver.class)
                .setData(Uri.parse("musicwidget://pin/" + key))
                .putExtra("key", key);
            if (manager.requestPinAppWidget(new ComponentName(this, MusicWidgetProvider.class),
                    null, PendingIntent.getBroadcast(this, 0, done, flags))) return;
        }
        new AlertDialog.Builder(this)
            .setMessage("Your home screen can't add it from here. Long-press an empty spot, "
                + "tap Widgets, and add Music Widget. It will use this design.")
            .setPositiveButton("OK", null).show();
    }

    private void confirmDelete(String key) {
        new AlertDialog.Builder(this)
            .setMessage("Delete this widget? Home screen copies will switch to another design.")
            .setPositiveButton("Delete", (d, w) -> {
                DesignStore.delete(this, key);
                MusicWidgetProvider.redraw(this);
                showLibrary();
            })
            .setNegativeButton("Cancel", null).show();
    }

    @Override protected void onActivityResult(int request, int result, Intent data) {
        if (request != 1 || result != RESULT_OK || data == null) return;
        DesignStore.list(this); // make sure the built-in design is in the library first
        ClipData many = data.getClipData();
        int count = many == null ? 1 : many.getItemCount(), added = 0;
        String error = null;
        for (int i = 0; i < count; i++) {
            Uri uri = many == null ? data.getData() : many.getItemAt(i).getUri();
            try (InputStream in = getContentResolver().openInputStream(uri)) {
                DesignStore.add(this, DesignStore.read(in));
                added++;
            } catch (Exception e) {
                error = e.getMessage();
            }
        }
        showLibrary();
        Toast.makeText(this, error == null ? "Imported " + added
            : "Imported " + added + ". A file failed: " + error, Toast.LENGTH_LONG).show();
    }

    private LinearLayout column() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    private Button button(String text, View.OnClickListener click) {
        Button b = new Button(this);
        b.setText(text);
        b.setOnClickListener(click);
        return b;
    }
}
