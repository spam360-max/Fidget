package com.example.musicwidget;

import android.appwidget.AppWidgetManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.widget.Toast;

/** Called once the home screen has added a widget requested from the app. */
public class PinReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent intent) {
        int id = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID);
        String key = intent.getStringExtra("key");
        if (id == AppWidgetManager.INVALID_APPWIDGET_ID || key == null) return;
        DesignStore.bind(c, id, key);
        MusicWidgetProvider.redraw(c);
        Toast.makeText(c, "Added to home screen", Toast.LENGTH_SHORT).show();
    }
}
