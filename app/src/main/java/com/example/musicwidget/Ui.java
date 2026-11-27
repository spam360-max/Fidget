package com.example.musicwidget;

import android.app.Activity;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/** The app's look: near-black background, glass-style panels and lime accents. */
class Ui {
    static final int LIME = 0xFFC6FF3D, TEXT = 0xFFF2F6EA, MUTED = 0xFF9AA392, DARK = 0xFF0A0C09;

    static int dp(Context c, float value) {
        return Math.round(value * c.getResources().getDisplayMetrics().density);
    }

    /** Translucent panel with a light top edge, which reads as glass on a dark background. */
    static GradientDrawable glass(Context c, float radius) {
        GradientDrawable d = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
            new int[] {0x24FFFFFF, 0x0DFFFFFF, 0x12C6FF3D});
        d.setCornerRadius(dp(c, radius));
        d.setStroke(dp(c, 1), 0x30FFFFFF);
        return d;
    }

    private static GradientDrawable solid(Context c, int color, float radius) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(c, radius));
        return d;
    }

    static Button button(Context c, String text, boolean primary, View.OnClickListener click) {
        Button b = new Button(c);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextSize(14);
        b.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        b.setTextColor(primary ? DARK : TEXT);
        b.setBackground(new RippleDrawable(ColorStateList.valueOf(0x40C6FF3D),
            primary ? solid(c, LIME, 16) : glass(c, 16), null));
        b.setStateListAnimator(null);
        b.setMinHeight(dp(c, 48));
        b.setMinimumHeight(dp(c, 48));
        b.setPadding(dp(c, 14), 0, dp(c, 14), 0);
        b.setOnClickListener(click);
        return b;
    }

    static TextView text(Context c, String value, float size, int color) {
        TextView t = new TextView(c);
        t.setText(value);
        t.setTextSize(size);
        t.setTextColor(color);
        if (size >= 17) t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        return t;
    }

    static LinearLayout column(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    /** Full-width layout parameters with a gap above. */
    static LinearLayout.LayoutParams gap(Context c, float top) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.topMargin = dp(c, top);
        return p;
    }

    /** Equal-width cell for a row of buttons. */
    static LinearLayout.LayoutParams cell(Context c) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -2, 1);
        p.setMargins(dp(c, 3), 0, dp(c, 3), 0);
        return p;
    }

    /** Shows content over the background, kept clear of the system bars. */
    static void setScreen(Activity a, View content) {
        GradientDrawable glow = new GradientDrawable();
        glow.setColors(new int[] {0xFF25310F, DARK});
        glow.setGradientType(GradientDrawable.RADIAL_GRADIENT);
        glow.setGradientCenter(0.9f, 0.05f);
        glow.setGradientRadius(dp(a, 420));
        FrameLayout frame = new FrameLayout(a);
        frame.setBackground(glow);
        frame.setFitsSystemWindows(true);
        frame.addView(content, new FrameLayout.LayoutParams(-1, -1));
        a.setContentView(frame);
    }
}
