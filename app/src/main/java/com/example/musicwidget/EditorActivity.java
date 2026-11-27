package com.example.musicwidget;

import android.app.Activity;
import android.graphics.Color;
import android.os.Bundle;
import android.view.View;
import android.widget.*;
import java.util.ArrayList;
import java.util.List;
import java.util.function.DoubleConsumer;
import java.util.function.IntConsumer;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class EditorActivity extends Activity {
    private static final String[] COLOR_NAMES = {"Custom (your color)", "Complementary",
        "Secondary", "Dominant", "Black or white (most readable)"};
    private static final String[] COLOR_RULES = {"", "complement", "secondary", "dominant", "contrast"};

    private JSONObject design;
    private EditorView preview;
    private LinearLayout options;
    private LinearLayout chips;
    private int selected = 0;
    private String key;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        try {
            String draft = state == null ? null : state.getString("draft");
            key = getIntent().getStringExtra("key");
            design = draft != null ? new JSONObject(draft) : DesignStore.load(this, key);
            if (state != null) selected = state.getInt("selected");
            build();
        } catch (Exception e) {
            Toast.makeText(this, "Could not open design: " + e.getMessage(), Toast.LENGTH_LONG).show();
            finish();
        }
    }

    @Override protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        if (design != null) out.putString("draft", design.toString());
        out.putInt("selected", selected);
    }

    private final List<Button> tabs = new ArrayList<>();

    private void build() throws JSONException {
        LinearLayout root = Ui.column(this);
        int pad = Ui.dp(this, 12);
        root.setPadding(pad, Ui.dp(this, 6), pad, Ui.dp(this, 6));

        LinearLayout bar = new LinearLayout(this);
        bar.addView(Ui.button(this, "Cancel", false, v -> finish()), Ui.cell(this));
        bar.addView(Ui.button(this, "Fit view", false, v -> preview.resetZoom()), Ui.cell(this));
        bar.addView(Ui.button(this, "Save", true, v -> save()), Ui.cell(this));
        root.addView(bar);

        preview = new EditorView(this, design, NowPlaying.preview(this), new EditorView.Listener() {
            @Override public void onSelected(int index) { choose(index); }
            @Override public void onResized() { show(selected); }
        });
        preview.setBackground(Ui.glass(this, 22));
        preview.setClipToOutline(true);
        // The canvas and the options share the remaining height equally.
        LinearLayout.LayoutParams half = new LinearLayout.LayoutParams(-1, 0, 1);
        half.topMargin = Ui.dp(this, 8);
        root.addView(preview, half);
        root.addView(Ui.text(this, "Pinch to zoom. Use two fingers to move the view.", 12, Ui.MUTED),
            Ui.gap(this, 4));

        JSONArray layers = design.getJSONArray("layers");
        chips = new LinearLayout(this);
        tabs.clear();
        // Index -1 is the background; the rest match the design's layers.
        for (int i = -1; i < layers.length(); i++) {
            final int index = i;
            String name = "background";
            if (i >= 0) {
                JSONObject l = layers.getJSONObject(i);
                name = l.optString("id", l.optString("type"));
            }
            Button tab = Ui.button(this, name, false, v -> choose(index));
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-2, -2);
            p.rightMargin = Ui.dp(this, 6);
            chips.addView(tab, p);
            tabs.add(tab);
        }
        HorizontalScrollView sideways = new HorizontalScrollView(this);
        sideways.setHorizontalScrollBarEnabled(false);
        sideways.addView(chips);
        root.addView(sideways, Ui.gap(this, 6));

        options = Ui.column(this);
        options.setPadding(pad, pad, pad, pad);
        // Takes focus so the HEX field doesn't open the keyboard by itself.
        options.setFocusableInTouchMode(true);
        ScrollView scroll = new ScrollView(this);
        scroll.setBackground(Ui.glass(this, 22));
        scroll.setClipToOutline(true);
        scroll.addView(options);
        LinearLayout.LayoutParams other = new LinearLayout.LayoutParams(-1, 0, 1);
        other.topMargin = Ui.dp(this, 8);
        root.addView(scroll, other);
        Ui.setScreen(this, root);
        choose(Math.max(-1, Math.min(selected, layers.length() - 1)));
    }

    private void save() {
        try {
            DesignStore.save(this, key, design.toString());
            MusicWidgetProvider.redraw(this);
            Toast.makeText(this, "Saved", Toast.LENGTH_SHORT).show();
            finish();
        } catch (JSONException e) {
            Toast.makeText(this, e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private void choose(int index) {
        for (int i = 0; i < tabs.size(); i++) {
            boolean on = i - 1 == index;
            tabs.get(i).setTextColor(on ? Ui.LIME : Ui.MUTED);
        }
        preview.select(index);
        show(index);
    }

    /** Rebuilds the option controls for one layer, or for the background. */
    private void show(int index) {
        selected = index;
        options.removeAllViews();
        check("Fill the whole widget (all parts)", design.optBoolean("fillWidget", true), on -> {
            try { design.put("fillWidget", on); } catch (JSONException ignored) { }
        });
        if (index < 0) {
            showBackground();
            return;
        }
        JSONObject l = design.optJSONArray("layers").optJSONObject(index);
        String type = l.optString("type");
        if (!type.equals("album")) {
            heading("Color");
            colorRow(Renderer.color(l.optString("color"), Color.BLACK), color -> {
                // A picked color replaces any color taken from the album cover.
                put(l, "color", HexColor.format(color));
                put(l, "colorMode", "fixed");
                show(selected);
            });
            if (type.equals("progress")) {
                label("Track color (behind the progress)");
                int track = Renderer.color(l.optString("trackColor"), 0x1F000000);
                colorRow(track, color -> {
                    // Keep the track as see-through as it was.
                    put(l, "trackColor", "rgba(" + Color.red(color) + "," + Color.green(color) + ","
                        + Color.blue(color) + "," + Color.alpha(track) / 255f + ")");
                    show(selected);
                });
            }
            label("Color source");
            int current = 0;
            if (l.optString("colorMode").equals("art"))
                for (int i = 1; i < COLOR_RULES.length; i++)
                    if (COLOR_RULES[i].equals(l.optString("colorRule", "complement"))) current = i;
            options.addView(spinner(COLOR_NAMES, current, i -> {
                put(l, "colorMode", i == 0 ? "fixed" : "art");
                if (i > 0) put(l, "colorRule", COLOR_RULES[i]);
                show(selected);
            }));
            if (current > 0)
                check("Adjust color to stay readable", l.optBoolean("readable", true),
                    on -> put(l, "readable", on));
        }
        heading("Size and style");
        slider("Width", 8, 500, l.optDouble("w"), v -> put(l, "w", v));
        slider("Height", 2, 300, l.optDouble("h"), v -> put(l, "h", v));
        if (type.equals("text"))
            slider("Text size", 6, 48, l.optDouble("fontSize", 12), v -> put(l, "fontSize", v));
        if (type.equals("album") || type.equals("progress"))
            slider("Corner roundness", 0, 60, l.optDouble("radius"), v -> put(l, "radius", v));
        if (type.equals("controls")) {
            check("Show button icons", !l.optBoolean("invisible"), on -> put(l, "invisible", !on));
            check("Previous icon", l.optBoolean("showPrev", true), on -> put(l, "showPrev", on));
            check("Next icon", l.optBoolean("showNext", true), on -> put(l, "showNext", on));
            slider("Icon size (0 = automatic)", 0, 64, l.optDouble("iconSize", 0), v -> put(l, "iconSize", v));
        }
        slider("Opacity %", 0, 100, l.optDouble("opacity", 1) * 100, v -> put(l, "opacity", v / 100));
    }

    private void showBackground() {
        JSONObject bg = design.optJSONObject("background");
        heading("Background color");
        colorRow(Renderer.color(bg.optString("color"), Color.WHITE), color -> {
            put(bg, "color", HexColor.format(color));
            put(bg, "useGradient", false);
            show(selected);
        });
        label("Visible only where the album art doesn't cover it.");
        slider("Corner roundness", 0, 80, bg.optDouble("radius", 0), v -> put(bg, "radius", v));
    }

    /** A swatch that opens the picker, a HEX field and an Apply button. */
    private void colorRow(int color, IntConsumer apply) {
        LinearLayout row = new LinearLayout(this);
        View swatch = new View(this);
        swatch.setBackground(ColorPicker.dot(this, color | 0xFF000000));
        swatch.setContentDescription("Open color picker");
        swatch.setOnClickListener(v -> ColorPicker.show(this, color | 0xFF000000, apply));
        row.addView(swatch, new LinearLayout.LayoutParams(Ui.dp(this, 48), Ui.dp(this, 48)));
        EditText hex = ColorPicker.hexField(this, color);
        row.addView(hex, new LinearLayout.LayoutParams(0, -2, 1));
        row.addView(Ui.button(this, "Apply", false, v -> {
            Integer typed = HexColor.parse(hex.getText().toString());
            if (typed == null) hex.setError("Enter a HEX code such as #C6FF3D");
            else apply.accept(typed);
        }));
        options.addView(row, Ui.gap(this, 6));
        options.addView(Ui.button(this, "Open color picker", false,
            v -> ColorPicker.show(this, color | 0xFF000000, apply)), Ui.gap(this, 6));
    }

    private void put(JSONObject l, String key, Object value) {
        try { l.put(key, value); } catch (JSONException ignored) { }
        preview.invalidate();
    }

    private void heading(String text) {
        options.addView(Ui.text(this, text, 17, Ui.LIME), Ui.gap(this, 14));
    }

    private TextView label(String text) {
        TextView t = Ui.text(this, text, 13, Ui.MUTED);
        options.addView(t, Ui.gap(this, 10));
        return t;
    }

    private void slider(String name, int min, int max, double value, DoubleConsumer change) {
        int start = (int) Math.round(Math.max(min, Math.min(max, value)));
        TextView t = label(name + ": " + start);
        SeekBar bar = new SeekBar(this);
        bar.setMin(min);
        bar.setMax(max);
        bar.setProgress(start);
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar s, int v, boolean fromUser) {
                if (!fromUser) return;
                t.setText(name + ": " + v);
                change.accept(v);
            }
            @Override public void onStartTrackingTouch(SeekBar s) { }
            @Override public void onStopTrackingTouch(SeekBar s) { }
        });
        bar.setProgressTintList(android.content.res.ColorStateList.valueOf(Ui.LIME));
        bar.setThumbTintList(android.content.res.ColorStateList.valueOf(Ui.LIME));
        options.addView(bar);
    }

    private void check(String name, boolean value, java.util.function.Consumer<Boolean> change) {
        CheckBox box = new CheckBox(this);
        box.setText(name);
        box.setChecked(value);
        box.setOnCheckedChangeListener((v, on) -> change.accept(on));
        options.addView(box);
    }

    private Spinner spinner(String[] items, int start, java.util.function.IntConsumer change) {
        Spinner s = new Spinner(this);
        ArrayAdapter<String> a = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, items);
        a.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        s.setAdapter(a);
        s.setSelection(start, false);
        final int[] last = {start};
        s.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> p, View v, int i, long id) {
                if (i == last[0]) return;
                last[0] = i;
                change.accept(i);
            }
            @Override public void onNothingSelected(AdapterView<?> p) { }
        });
        return s;
    }
}
