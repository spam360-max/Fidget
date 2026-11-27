package com.example.musicwidget;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.media.MediaMetadata;
import android.media.session.MediaController;
import android.media.session.PlaybackState;
import android.os.SystemClock;

class NowPlaying {
    String title = "Nothing playing";
    String artist = "";
    Bitmap art;
    float progress;
    boolean hasTrack;
    /** Changes when the picture changes; each metadata read gives a new Bitmap object. */
    int artId;

    /** The current or last played song, or a sample if nothing has played yet. */
    static NowPlaying preview(android.content.Context context) {
        NowPlaying last = MediaListener.instance == null ? LastPlayed.load(context)
            : LastPlayed.resolve(context, MediaListener.instance.current());
        if (last.art != null) return last;
        NowPlaying n = new NowPlaying();
        n.art = Bitmap.createBitmap(200, 200, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(n.art);
        c.drawColor(0xFFB8BEA6);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(0xFF7F8C6A);
        c.drawCircle(150, 150, 80, p);
        n.title = "Sage Water";
        n.artist = "Lumen";
        n.progress = 0.3f;
        return n;
    }

    static NowPlaying from(MediaController c) {
        NowPlaying n = new NowPlaying();
        if (c == null) return n;
        MediaMetadata m = c.getMetadata();
        if (m == null) return n;
        CharSequence t = m.getText(MediaMetadata.METADATA_KEY_TITLE);
        CharSequence a = m.getText(MediaMetadata.METADATA_KEY_ARTIST);
        if (t == null || t.length() == 0) return n;
        n.title = t.toString();
        n.hasTrack = true;
        if (a != null) n.artist = a.toString();
        n.art = m.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART);
        if (n.art == null) n.art = m.getBitmap(MediaMetadata.METADATA_KEY_ART);
        if (n.art == null) n.art = m.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON);
        if (n.art != null) {
            // A small software copy is cheap to draw, compare and save.
            Bitmap soft = n.art.copy(Bitmap.Config.ARGB_8888, false);
            float k = Math.min(1, 512f / Math.max(soft.getWidth(), soft.getHeight()));
            n.art = Bitmap.createScaledBitmap(soft, Math.max(1, Math.round(soft.getWidth() * k)),
                Math.max(1, Math.round(soft.getHeight() * k)), true);
            Bitmap tiny = Bitmap.createScaledBitmap(n.art, 16, 16, true);
            int[] pixels = new int[256];
            tiny.getPixels(pixels, 0, 16, 0, 0, 16, 16);
            n.artId = java.util.Arrays.hashCode(pixels);
        }
        PlaybackState s = c.getPlaybackState();
        long length = m.getLong(MediaMetadata.METADATA_KEY_DURATION);
        if (s != null && length > 0) {
            long pos = s.getPosition();
            if (s.getState() == PlaybackState.STATE_PLAYING)
                pos += (long) ((SystemClock.elapsedRealtime() - s.getLastPositionUpdateTime())
                    * s.getPlaybackSpeed());
            n.progress = Math.max(0, Math.min(1, pos / (float) length));
        }
        return n;
    }
}
