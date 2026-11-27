package com.example.musicwidget;

import android.app.AlertDialog;
import android.content.Context;
import android.graphics.*;
import android.text.Editable;
import android.text.InputFilter;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.MotionEvent;
import android.view.View;
import android.widget.*;
import java.util.function.IntConsumer;

/** A color square, a hue strip, quick swatches and a HEX field. */
class ColorPicker {
    private static final int[] SWATCHES =
        {0xFFFFFFFF, 0xFF111111, Ui.LIME, 0xFF4656B8, 0xFFFF5C7A, 0xFFFFB547};

    private final float[] hsv = new float[3];
    private EditText hex;
    private View sample, square, strip;
    private boolean writing;

    static void show(Context c, int start, IntConsumer done) {
        new ColorPicker().open(c, start, done);
    }

    static EditText hexField(Context c, int color) {
        EditText e = new EditText(c);
        e.setSingleLine(true);
        e.setText(HexColor.format(color));
        e.setTextColor(Ui.TEXT);
        e.setHint("#RRGGBB");
        e.setHintTextColor(Ui.MUTED);
        e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        e.setFilters(new InputFilter[] {new InputFilter.LengthFilter(7)});
        return e;
    }

    private void open(Context c, int start, IntConsumer done) {
        Color.colorToHSV(start, hsv);
        LinearLayout root = Ui.column(c);
        int pad = Ui.dp(c, 20);
        root.setPadding(pad, pad / 2, pad, 0);

        square = new Pad(c, false);
        root.addView(square, new LinearLayout.LayoutParams(-1, Ui.dp(c, 180)));
        strip = new Pad(c, true);
        root.addView(strip, new LinearLayout.LayoutParams(-1, Ui.dp(c, 36)) {{
            topMargin = Ui.dp(c, 12);
        }});

        LinearLayout swatches = new LinearLayout(c);
        for (int color : SWATCHES) {
            View s = new View(c);
            s.setBackground(dot(c, color));
            s.setContentDescription(HexColor.format(color));
            s.setOnClickListener(v -> {
                Color.colorToHSV(color, hsv);
                update(true);
            });
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, Ui.dp(c, 36), 1);
            p.setMargins(Ui.dp(c, 4), 0, Ui.dp(c, 4), 0);
            swatches.addView(s, p);
        }
        root.addView(swatches, Ui.gap(c, 12));

        LinearLayout row = new LinearLayout(c);
        sample = new View(c);
        row.addView(sample, new LinearLayout.LayoutParams(Ui.dp(c, 44), Ui.dp(c, 44)));
        hex = hexField(c, start);
        row.addView(hex, new LinearLayout.LayoutParams(0, -2, 1));
        root.addView(row, Ui.gap(c, 12));
        hex.addTextChangedListener(new TextWatcher() {
            @Override public void afterTextChanged(Editable s) {
                Integer color = HexColor.parse(s.toString());
                if (writing || color == null) return;
                Color.colorToHSV(color, hsv);
                update(false);
            }
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int d) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int d) { }
        });
        update(false);

        ScrollView scroll = new ScrollView(c);
        scroll.addView(root);
        AlertDialog dialog = new AlertDialog.Builder(c).setTitle("Pick a color").setView(scroll)
            .setPositiveButton("Use color", null)
            .setNegativeButton("Cancel", null).create();
        dialog.show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            if (HexColor.parse(hex.getText().toString()) == null) {
                hex.setError("Enter a HEX code such as #C6FF3D");
                return;
            }
            done.accept(Color.HSVToColor(hsv));
            dialog.dismiss();
        });
    }

    private void update(boolean writeHex) {
        if (writeHex) {
            writing = true;
            hex.setText(HexColor.format(Color.HSVToColor(hsv)));
            hex.setError(null);
            writing = false;
        }
        sample.setBackground(dot(sample.getContext(), Color.HSVToColor(hsv)));
        square.invalidate();
        strip.invalidate();
    }

    static android.graphics.drawable.GradientDrawable dot(Context c, int color) {
        android.graphics.drawable.GradientDrawable d = new android.graphics.drawable.GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(Ui.dp(c, 12));
        d.setStroke(Ui.dp(c, 1), 0x60FFFFFF);
        return d;
    }

    /** The hue strip, or the saturation (across) and brightness (down) square. */
    private class Pad extends View {
        private final boolean hueStrip;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        Pad(Context c, boolean hueStrip) {
            super(c);
            this.hueStrip = hueStrip;
        }

        @Override protected void onDraw(Canvas canvas) {
            float w = getWidth(), h = getHeight();
            paint.setStyle(Paint.Style.FILL);
            if (hueStrip) {
                int[] hues = new int[7];
                for (int i = 0; i < 7; i++) hues[i] = Color.HSVToColor(new float[] {i * 60 % 360, 1, 1});
                paint.setShader(new LinearGradient(0, 0, w, 0, hues, null, Shader.TileMode.CLAMP));
                canvas.drawRect(0, 0, w, h, paint);
            } else {
                int pure = Color.HSVToColor(new float[] {hsv[0], 1, 1});
                paint.setShader(new LinearGradient(0, 0, w, 0, Color.WHITE, pure, Shader.TileMode.CLAMP));
                canvas.drawRect(0, 0, w, h, paint);
                paint.setShader(new LinearGradient(0, 0, 0, h, Color.TRANSPARENT, Color.BLACK,
                    Shader.TileMode.CLAMP));
                canvas.drawRect(0, 0, w, h, paint);
            }
            paint.setShader(null);
            float x = hueStrip ? hsv[0] / 360 * w : hsv[1] * w;
            float y = hueStrip ? h / 2 : (1 - hsv[2]) * h;
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(Ui.dp(getContext(), 4));
            paint.setColor(Color.BLACK);
            canvas.drawCircle(x, y, Ui.dp(getContext(), 9), paint);
            paint.setStrokeWidth(Ui.dp(getContext(), 2));
            paint.setColor(Color.WHITE);
            canvas.drawCircle(x, y, Ui.dp(getContext(), 9), paint);
        }

        @Override public boolean onTouchEvent(MotionEvent e) {
            getParent().requestDisallowInterceptTouchEvent(true);
            float x = Math.max(0, Math.min(1, e.getX() / getWidth()));
            float y = Math.max(0, Math.min(1, e.getY() / getHeight()));
            if (hueStrip) hsv[0] = x * 359.9f;
            else {
                hsv[1] = x;
                hsv[2] = 1 - y;
            }
            update(true);
            return true;
        }
    }
}
