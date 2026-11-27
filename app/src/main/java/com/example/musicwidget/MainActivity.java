package com.example.musicwidget;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.content.ClipData;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.*;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.service.notification.NotificationListenerService;
import android.provider.Settings;
import android.view.View;
import android.widget.*;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.json.JSONException;
import org.json.JSONObject;

/** The widget library: preview, add to home screen, edit and delete. */
public class MainActivity extends Activity {
    private LinearLayout library;
    private Button setup;
    private TextView status;
    private boolean prompted;
    private String exportKey;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        if (state != null) exportKey = state.getString("exportKey");
        LinearLayout root = Ui.column(this);
        int pad = Ui.dp(this, 18);
        root.setPadding(pad, pad, pad, pad);
        root.addView(Ui.text(this, "Music Widget", 28, Ui.TEXT));
        status = Ui.text(this, "", 13, Ui.MUTED);
        root.addView(status, Ui.gap(this, 4));
        setup = Ui.button(this, "Set up notification access", false, v -> showAccessPrompt());
        root.addView(setup, Ui.gap(this, 12));
        root.addView(Ui.button(this, "+  Import widget JSON", true, v -> startActivityForResult(
            new Intent(Intent.ACTION_OPEN_DOCUMENT)
                .addCategory(Intent.CATEGORY_OPENABLE).setType("*/*")
                .putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true), 1)), Ui.gap(this, 14));
        library = Ui.column(this);
        root.addView(library);
        ScrollView scroll = new ScrollView(this);
        scroll.addView(root);
        Ui.setScreen(this, scroll);
    }

    @Override protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putString("exportKey", exportKey);
    }

    // Also runs when returning from the editor, so previews stay current.
    @Override protected void onResume() {
        super.onResume();
        showLibrary();
        boolean granted = hasAccess();
        status.setText(granted ? "\u25CF  Notification access: ON" : "\u25CB  Notification access: OFF");
        status.setTextColor(granted ? Ui.LIME : Ui.MUTED);
        setup.setVisibility(granted ? View.GONE : View.VISIBLE);
        if (granted) {
            // Some phones don't reconnect the listener by themselves.
            if (MediaListener.instance == null)
                NotificationListenerService.requestRebind(
                    new ComponentName(this, MediaListener.class));
        } else if (!prompted) {
            prompted = true;
            showAccessPrompt();
        }
    }

    private boolean hasAccess() {
        String enabled = Settings.Secure.getString(getContentResolver(),
            "enabled_notification_listeners");
        if (enabled == null) return false;
        ComponentName mine = new ComponentName(this, MediaListener.class);
        for (String entry : enabled.split(":"))
            if (mine.equals(ComponentName.unflattenFromString(entry))) return true;
        return false;
    }

    /** Only the user can grant this, so the prompt links to the two settings screens. */
    private void showAccessPrompt() {
        new AlertDialog.Builder(this)
            .setTitle("Notification access")
            .setMessage("Music Widget needs this to show your music and use the controls.\n\n"
                + "1. Tap Notification access and try to turn on Music Widget.\n"
                + "2. If it is blocked, come back, tap App info, and choose "
                + "Allow restricted settings (it may be in a top-right menu).\n"
                + "3. Try Notification access again.")
            .setPositiveButton("Notification access", (d, w) ->
                open(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)))
            .setNeutralButton("App info", (d, w) ->
                open(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.fromParts("package", getPackageName(), null))))
            .setNegativeButton("Later", null)
            .show();
    }

    private void open(Intent intent) {
        try {
            startActivity(intent);
        } catch (android.content.ActivityNotFoundException e) {
            Toast.makeText(this, "Open this screen from your phone's Settings",
                Toast.LENGTH_LONG).show();
        }
    }

    private void showLibrary() {
        library.removeAllViews();
        List<String> keys = DesignStore.list(this);
        NowPlaying song = NowPlaying.preview(this);
        for (String key : keys) {
            LinearLayout card = Ui.column(this);
            card.setBackground(Ui.glass(this, 24));
            int pad = Ui.dp(this, 14);
            card.setPadding(pad, pad, pad, pad);
            library.addView(card, Ui.gap(this, 16));
            TextView name = Ui.text(this, "", 17, Ui.TEXT);
            card.addView(name);
            try {
                JSONObject design = DesignStore.load(this, key);
                name.setText(design.optString("name", "Widget"));
                ImageView image = new ImageView(this);
                image.setImageBitmap(render(design, song));
                image.setAdjustViewBounds(true);
                card.addView(image, Ui.gap(this, 12));
            } catch (Exception e) {
                name.setText("Can't preview this widget: " + e.getMessage());
            }
            card.addView(Ui.button(this, "Add to home screen", true,
                v -> new AlertDialog.Builder(this)
                    .setTitle("Choose a size (width x height)")
                    .setItems(MusicWidgetProvider.SIZE_NAMES,
                        (d, which) -> addToHome(key, MusicWidgetProvider.SIZES[which]))
                    .show()), Ui.gap(this, 12));
            card.addView(Ui.button(this, "Tap opens: " + appName(key), false,
                v -> chooseApp(key)), Ui.gap(this, 8));
            LinearLayout row = new LinearLayout(this);
            row.addView(Ui.button(this, "Edit", false, v -> startActivity(
                new Intent(this, EditorActivity.class).putExtra("key", key))), Ui.cell(this));
            row.addView(Ui.button(this, "Export", false, v -> startExport(key)), Ui.cell(this));
            Button delete = Ui.button(this, "Delete", false, v -> confirmDelete(key));
            delete.setEnabled(keys.size() > 1);
            delete.setAlpha(keys.size() > 1 ? 1 : 0.35f);
            row.addView(delete, Ui.cell(this));
            card.addView(row, Ui.gap(this, 8));
        }
    }

    private String appName(String key) {
        try {
            String chosen = DesignStore.load(this, key).optString("openApp");
            if (chosen.isEmpty()) return "Nothing";
            PackageManager pm = getPackageManager();
            return pm.getApplicationLabel(pm.getApplicationInfo(chosen, 0)).toString();
        } catch (JSONException | PackageManager.NameNotFoundException e) {
            return "App not found";
        }
    }

    private void chooseApp(String key) {
        PackageManager pm = getPackageManager();
        List<ResolveInfo> apps = pm.queryIntentActivities(
            new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0);
        apps.sort((a, b) -> a.loadLabel(pm).toString()
            .compareToIgnoreCase(b.loadLabel(pm).toString()));
        String[] names = new String[apps.size() + 1];
        names[0] = "Nothing";
        for (int i = 0; i < apps.size(); i++)
            names[i + 1] = apps.get(i).loadLabel(pm).toString();
        new AlertDialog.Builder(this)
            .setTitle("Tapping this widget opens")
            .setItems(names, (d, which) -> {
                try {
                    JSONObject design = DesignStore.load(this, key);
                    if (which == 0) design.remove("openApp");
                    else design.put("openApp", apps.get(which - 1).activityInfo.packageName);
                    DesignStore.save(this, key, design.toString());
                    MusicWidgetProvider.redraw(this);
                    showLibrary();
                } catch (JSONException e) {
                    Toast.makeText(this, e.getMessage(), Toast.LENGTH_LONG).show();
                }
            }).show();
    }

    /** Asks where to save; the file is written in onActivityResult. */
    private void startExport(String key) {
        try {
            String name = DesignStore.load(this, key).optString("name", "widget")
                .replaceAll("[\\\\/:*?\"<>|]", "_");
            exportKey = key;
            startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT)
                .addCategory(Intent.CATEGORY_OPENABLE).setType("application/json")
                .putExtra(Intent.EXTRA_TITLE, name + ".json"), 2);
        } catch (JSONException | android.content.ActivityNotFoundException e) {
            Toast.makeText(this, "Could not export: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private void finishExport(Uri uri) {
        try (OutputStream out = getContentResolver().openOutputStream(uri, "wt")) {
            out.write(DesignStore.load(this, exportKey).toString(2)
                .getBytes(StandardCharsets.UTF_8));
        } catch (Exception e) {
            Toast.makeText(this, "Could not export: " + e.getMessage(), Toast.LENGTH_LONG).show();
            return;
        }
        Toast.makeText(this, "Widget exported", Toast.LENGTH_SHORT).show();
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

    private void addToHome(String key, Class<?> size) {
        DesignStore.setDefault(this, key);
        AppWidgetManager manager = getSystemService(AppWidgetManager.class);
        if (manager.isRequestPinAppWidgetSupported()) {
            // The system adds the new widget's ID, so this PendingIntent must be mutable.
            int flags = PendingIntent.FLAG_UPDATE_CURRENT
                | (Build.VERSION.SDK_INT >= 31 ? PendingIntent.FLAG_MUTABLE : 0);
            Intent done = new Intent(this, PinReceiver.class)
                .setData(Uri.parse("musicwidget://pin/" + key))
                .putExtra("key", key);
            if (manager.requestPinAppWidget(new ComponentName(this, size),
                    null, PendingIntent.getBroadcast(this, 0, done, flags))) return;
        }
        new AlertDialog.Builder(this)
            .setMessage("Your home screen can't add it from here. Long-press an empty spot, "
                + "tap Widgets, open Music Widget and pick a size. It will use this design.")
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
        if (result != RESULT_OK || data == null) return;
        if (request == 2) {
            finishExport(data.getData());
            return;
        }
        if (request != 1) return;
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
}
