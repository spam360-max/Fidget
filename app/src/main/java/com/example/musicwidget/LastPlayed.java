package com.example.musicwidget;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.media.session.MediaController;
import android.media.session.PlaybackState;
import android.util.Log;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;

/**
 * Remembers the last song that actually played, including across restarts.
 * A paused or closed player can't replace it with a different song.
 */
class LastPlayed {
    private static NowPlaying memory;

    static synchronized NowPlaying resolve(Context c, MediaController controller) {
        NowPlaying live = NowPlaying.from(controller);
        NowPlaying saved = load(c);
        if (!live.hasTrack) return saved;
        PlaybackState state = controller.getPlaybackState();
        boolean playing = state != null && state.getState() == PlaybackState.STATE_PLAYING;
        boolean same = saved.hasTrack && saved.title.equals(live.title)
            && saved.artist.equals(live.artist);
        // Only playback can change songs. (With nothing saved yet, take what's there.)
        if (!playing && !same && saved.hasTrack) return saved;
        // Some players drop the art when paused, or send it a moment after the title.
        if (same && live.art == null) {
            live.art = saved.art;
            live.artId = saved.artId;
        }
        if (!same || live.artId != saved.artId) saveArt(c, live.art);
        if (!same || live.artId != saved.artId || Math.abs(live.progress - saved.progress) >= 0.005f)
            prefs(c).edit().putString("title", live.title).putString("artist", live.artist)
                .putFloat("progress", live.progress).putInt("artId", live.artId).apply();
        else live.progress = saved.progress;
        memory = live;
        return live;
    }

    static synchronized NowPlaying load(Context c) {
        if (memory != null) return memory;
        NowPlaying n = new NowPlaying();
        SharedPreferences p = prefs(c);
        String title = p.getString("title", null);
        if (title != null) {
            n.hasTrack = true;
            n.title = title;
            n.artist = p.getString("artist", "");
            n.progress = p.getFloat("progress", 0);
            n.artId = p.getInt("artId", 0);
            n.art = BitmapFactory.decodeFile(artFile(c).getPath());
        }
        memory = n;
        return n;
    }

    private static void saveArt(Context c, Bitmap art) {
        File file = artFile(c);
        if (art == null) {
            file.delete();
            return;
        }
        File temp = new File(file.getPath() + ".tmp");
        try (FileOutputStream out = new FileOutputStream(temp)) {
            art.compress(Bitmap.CompressFormat.PNG, 100, out);
        } catch (IOException e) {
            Log.e("MusicWidget", "Could not save album art", e);
            return;
        }
        if (!temp.renameTo(file)) Log.e("MusicWidget", "Could not replace album art");
    }

    private static File artFile(Context c) { return new File(c.getFilesDir(), "last_art.png"); }

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("last_played", 0);
    }
}
