package com.example.musicwidget;

import android.content.Context;
import android.graphics.*;
import android.view.MotionEvent;
import android.view.View;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Live preview. Tap to select, drag to move, drag the round handle to resize. */
class EditorView extends View {
    interface Listener { void onSelected(int index); void onResized(); }

    private final JSONObject design;
    private final NowPlaying preview;
    private final Listener listener;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float density;
    private int selected = 0;
    private float scale = 1, originX, originY, lastX, lastY;
    private boolean moving, resizing;

    EditorView(Context c, JSONObject design, NowPlaying preview, Listener listener) {
        super(c);
        this.design = design;
        this.preview = preview;
        this.listener = listener;
        density = c.getResources().getDisplayMetrics().density;
    }

    void select(int index) { selected = index; invalidate(); }

    @Override protected void onMeasure(int widthSpec, int heightSpec) {
        int w = MeasureSpec.getSize(widthSpec);
        float ratio = (float) (design.optDouble("height", 1) / design.optDouble("width", 1));
        setMeasuredDimension(w, Math.round((w - 32 * density) * ratio + 32 * density));
    }

    private JSONObject layer() {
        JSONArray layers = design.optJSONArray("layers");
        return layers == null ? null : layers.optJSONObject(selected);
    }

    private static RectF box(JSONObject l) {
        float x = (float) l.optDouble("x", 0), y = (float) l.optDouble("y", 0);
        return new RectF(x, y, x + (float) l.optDouble("w", 0), y + (float) l.optDouble("h", 0));
    }

    @Override protected void onDraw(Canvas canvas) {
        float margin = 16 * density;
        scale = (getWidth() - 2 * margin) / (float) design.optDouble("width", 1);
        originX = originY = margin;
        canvas.save();
        canvas.translate(originX, originY);
        canvas.scale(scale, scale);
        try {
            Renderer.draw(canvas, design, preview, getContext().getAssets());
        } catch (JSONException e) {
            // The design was validated on load; skip a bad frame.
        }
        canvas.restore();
        JSONObject l = layer();
        if (l == null) return;
        RectF b = box(l);
        RectF s = new RectF(originX + b.left * scale, originY + b.top * scale,
            originX + b.right * scale, originY + b.bottom * scale);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(2 * density);
        paint.setColor(0xFFFF4081);
        canvas.drawRect(s, paint);
        paint.setStyle(Paint.Style.FILL);
        canvas.drawCircle(handleX(s.right), handleY(s.bottom), 9 * density, paint);
    }

    // Keep the handle on screen even when a layer (such as the art) overflows.
    private float handleX(float x) { return Math.max(10 * density, Math.min(getWidth() - 10 * density, x)); }
    private float handleY(float y) { return Math.max(10 * density, Math.min(getHeight() - 10 * density, y)); }

    @Override public boolean onTouchEvent(MotionEvent e) {
        float x = (e.getX() - originX) / scale, y = (e.getY() - originY) / scale;
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN: {
                getParent().requestDisallowInterceptTouchEvent(true);
                JSONObject l = layer();
                resizing = false;
                if (l != null) {
                    RectF b = box(l);
                    resizing = Math.hypot(e.getX() - handleX(originX + b.right * scale),
                        e.getY() - handleY(originY + b.bottom * scale)) < 24 * density;
                }
                if (!resizing) {
                    // The smallest layer under the finger wins, so large art doesn't block others.
                    JSONArray layers = design.optJSONArray("layers");
                    int hit = -1;
                    float smallest = Float.MAX_VALUE;
                    for (int i = 0; layers != null && i < layers.length(); i++) {
                        RectF b = box(layers.optJSONObject(i));
                        float area = b.width() * b.height();
                        if (b.contains(x, y) && area < smallest) { hit = i; smallest = area; }
                    }
                    // A layer already selected stays draggable even if a smaller one overlaps it.
                    boolean keep = l != null && box(l).contains(x, y);
                    if (!keep && hit >= 0) { selected = hit; listener.onSelected(hit); }
                    moving = keep || hit >= 0;
                }
                lastX = x; lastY = y;
                invalidate();
                return true;
            }
            case MotionEvent.ACTION_MOVE: {
                JSONObject l = layer();
                if (l == null || (!moving && !resizing)) return true;
                try {
                    if (resizing) {
                        l.put("w", Math.max(8, l.optDouble("w") + x - lastX));
                        l.put("h", Math.max(2, l.optDouble("h") + y - lastY));
                        listener.onResized();
                    } else {
                        l.put("x", l.optDouble("x") + x - lastX);
                        l.put("y", l.optDouble("y") + y - lastY);
                    }
                } catch (JSONException ignored) { }
                lastX = x; lastY = y;
                invalidate();
                return true;
            }
            default:
                moving = resizing = false;
                return true;
        }
    }
}
