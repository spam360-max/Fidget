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

    /** The current song, or a sample so previews work with nothing playing. */
    static NowPlaying preview() {
        NowPlaying n = from(MediaListener.instance == null ? null : MediaListener.instance.current());
        if (n.art != null) return n;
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
        if (t != null) n.title = t.toString();
        if (a != null) n.artist = a.toString();
        n.art = m.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART);
        if (n.art == null) n.art = m.getBitmap(MediaMetadata.METADATA_KEY_ART);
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
