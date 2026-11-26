package com.example.musicwidget;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.provider.Settings;
import android.widget.*;
import java.io.InputStream;

public class MainActivity extends Activity {
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setFitsSystemWindows(true);
        int pad = (int) (24 * getResources().getDisplayMetrics().density);
        root.setPadding(pad, pad, pad, pad);

        TextView help = new TextView(this);
        help.setText("1. Allow notification access (needed to read the current song).\n"
            + "2. Import your widget JSON.\n"
            + "3. Long-press your home screen, tap Widgets, and add Music Widget.");
        root.addView(help);

        Button access = new Button(this);
        access.setText("Allow notification access");
        access.setOnClickListener(v ->
            startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)));
        root.addView(access);

        Button load = new Button(this);
        load.setText("Import widget JSON");
        load.setOnClickListener(v -> startActivityForResult(
            new Intent(Intent.ACTION_OPEN_DOCUMENT)
                .addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"), 1));
        root.addView(load);
        Button edit = new Button(this);
        edit.setText("Edit widget");
        edit.setOnClickListener(v -> startActivity(new Intent(this, EditorActivity.class)));
        root.addView(edit);
        setContentView(root);
    }

    @Override protected void onActivityResult(int request, int result, Intent data) {
        if (request != 1 || result != RESULT_OK || data == null) return;
        try (InputStream in = getContentResolver().openInputStream(data.getData())) {
            DesignStore.save(this, DesignStore.read(in));
            MusicWidgetProvider.redraw(this);
            Toast.makeText(this, "Widget imported", Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            Toast.makeText(this, "Not a valid widget file: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }
}
