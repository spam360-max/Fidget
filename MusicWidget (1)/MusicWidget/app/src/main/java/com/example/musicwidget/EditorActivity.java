package com.example.musicwidget;

import android.app.Activity;
import android.graphics.*;
import android.os.Bundle;
import android.view.View;
import android.widget.*;
import java.util.function.DoubleConsumer;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class EditorActivity extends Activity {
    private static final String[] COLOR_NAMES = {"Fixed (original color)", "Complementary",
        "Secondary", "Dominant", "Black or white (most readable)"};
    private static final String[] COLOR_RULES = {"", "complement", "secondary", "dominant", "contrast"};

    private JSONObject design;
    private EditorView preview;
    private LinearLayout options;
    private Spinner picker;
    private int selected = 0;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        try {
            String draft = state == null ? null : state.getString("draft");
            design = draft != null ? new JSONObject(draft) : DesignStore.load(this);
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

    private void build() throws JSONException {
        LinearLayout root = column();
        root.setFitsSystemWindows(true);
        int pad = (int) (12 * getResources().getDisplayMetrics().density);
        root.setPadding(pad, pad, pad, pad);

        preview = new EditorView(this, design, previewSong(), new EditorView.Listener() {
            @Override public void onSelected(int index) { picker.setSelection(index); show(index); }
            @Override public void onResized() { show(selected); }
        });
        root.addView(preview);

        JSONArray layers = design.getJSONArray("layers");
        String[] names = new String[layers.length()];
        for (int i = 0; i < names.length; i++) {
            JSONObject l = layers.getJSONObject(i);
            names[i] = l.optString("id", l.optString("type"));
        }
        picker = spinner(names, selected, this::choose);
        root.addView(picker);

        // Only the options scroll, so the preview stays in view.
        options = column();
        ScrollView scroll = new ScrollView(this);
        scroll.addView(options);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));

        LinearLayout buttons = new LinearLayout(this);
        buttons.addView(button("Save", v -> {
            try {
                DesignStore.save(this, design.toString());
                MusicWidgetProvider.redraw(this);
                Toast.makeText(this, "Saved", Toast.LENGTH_SHORT).show();
                finish();
            } catch (JSONException e) {
                Toast.makeText(this, e.getMessage(), Toast.LENGTH_LONG).show();
            }
        }), new LinearLayout.LayoutParams(0, -2, 1));
        buttons.addView(button("Reset to built-in", v -> new android.app.AlertDialog.Builder(this)
            .setMessage("Replace your saved design with the built-in one?")
            .setPositiveButton("Reset", (d, w) -> {
                DesignStore.reset(this);
                MusicWidgetProvider.redraw(this);
                finish();
            })
            .setNegativeButton("Cancel", null).show()), new LinearLayout.LayoutParams(0, -2, 1));
        root.addView(buttons);
        setContentView(root);
        if (names.length > 0) choose(Math.min(selected, names.length - 1));
    }

    private void choose(int index) {
        preview.select(index);
        show(index);
    }

    /** Rebuilds the option controls for one layer. */
    private void show(int index) {
        selected = index;
        options.removeAllViews();
        JSONObject l = design.optJSONArray("layers").optJSONObject(index);
        String type = l.optString("type");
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
        if (!type.equals("album")) {
            label("Color from album cover");
            int current = 0;
            if (l.optString("colorMode").equals("art"))
                for (int i = 1; i < COLOR_RULES.length; i++)
                    if (COLOR_RULES[i].equals(l.optString("colorRule", "complement"))) current = i;
            options.addView(spinner(COLOR_NAMES, current, i -> {
                put(l, "colorMode", i == 0 ? "fixed" : "art");
                if (i > 0) put(l, "colorRule", COLOR_RULES[i]);
            }));
            check("Adjust color to stay readable", l.optBoolean("readable", true),
                on -> put(l, "readable", on));
        }
    }

    private void put(JSONObject l, String key, Object value) {
        try { l.put(key, value); } catch (JSONException ignored) { }
        preview.invalidate();
    }

    /** The current song, or a sample so colors can be previewed with nothing playing. */
    private NowPlaying previewSong() {
        NowPlaying now = MediaListener.instance == null ? new NowPlaying()
            : NowPlaying.from(MediaListener.instance.current());
        if (now.art == null) {
            now.art = Bitmap.createBitmap(200, 200, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(now.art);
            c.drawColor(0xFFB8BEA6);
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            p.setColor(0xFF7F8C6A);
            c.drawCircle(150, 150, 80, p);
            now.title = "Sage Water";
            now.artist = "Lumen";
            now.progress = 0.3f;
        }
        return now;
    }

    private LinearLayout column() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    private TextView label(String text) {
        TextView t = new TextView(this);
        t.setText(text);
        options.addView(t);
        return t;
    }

    private Button button(String text, View.OnClickListener click) {
        Button b = new Button(this);
        b.setText(text);
        b.setOnClickListener(click);
        return b;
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
                if (i == last[0] && s != picker) return;
                if (i == last[0] && i == selected) return;
                last[0] = i;
                change.accept(i);
            }
            @Override public void onNothingSelected(AdapterView<?> p) { }
        });
        return s;
    }
}
