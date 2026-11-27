package com.example.musicwidget;

import android.content.ComponentName;
import android.media.session.*;
import android.os.Handler;
import android.os.Looper;
import android.service.notification.NotificationListenerService;
import java.util.List;

/** Notification access is what lets an app see other apps' media sessions. */
public class MediaListener extends NotificationListenerService {
    static MediaListener instance;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private MediaSessionManager manager;
    private String lastState = "";

    // Check once a second; redraw only when something visible changed.
    private final Runnable tick = new Runnable() {
        @Override public void run() {
            refresh(false);
            handler.postDelayed(this, 1000);
        }
    };

    @Override public void onListenerConnected() {
        instance = this;
        manager = getSystemService(MediaSessionManager.class);
        handler.post(tick);
    }

    @Override public void onListenerDisconnected() {
        handler.removeCallbacks(tick);
        instance = null;
    }

    @Override public void onDestroy() {
        handler.removeCallbacks(tick);
        instance = null;
        super.onDestroy();
    }

    /** The playing session if there is one, otherwise the most recent. */
    MediaController current() {
        if (manager == null) return null;
        List<MediaController> list =
            manager.getActiveSessions(new ComponentName(this, MediaListener.class));
        for (MediaController c : list) {
            PlaybackState s = c.getPlaybackState();
            if (s != null && s.getState() == PlaybackState.STATE_PLAYING) return c;
        }
        return list.isEmpty() ? null : list.get(0);
    }

    void refresh(boolean force) {
        NowPlaying now = LastPlayed.resolve(this, current());
        String state = now.title + "|" + now.artist + "|" + (int) (now.progress * 200)
            + "|" + now.artId;
        if (force || !state.equals(lastState)) {
            lastState = state;
            MusicWidgetProvider.draw(this, now);
        }
    }
}
