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
    private boolean moving, resizing, dragging, pinched;
    private float zoom = 1, panX, panY, span, focusX, focusY, downX, downY;

    EditorView(Context c, JSONObject design, NowPlaying preview, Listener listener) {
        super(c);
        this.design = design;
        this.preview = preview;
        this.listener = listener;
        density = c.getResources().getDisplayMetrics().density;
    }

    void select(int index) { selected = index; invalidate(); }

    void resetZoom() {
        zoom = 1;
        panX = panY = 0;
        invalidate();
    }

    /** Fits the design in the view, then applies the user's zoom and pan. */
    private void placeCanvas() {
        float w = (float) design.optDouble("width", 1), h = (float) design.optDouble("height", 1);
        float margin = 14 * density;
        scale = Math.min((getWidth() - 2 * margin) / w, (getHeight() - 2 * margin) / h) * zoom;
        originX = (getWidth() - w * scale) / 2 + panX;
        originY = (getHeight() - h * scale) / 2 + panY;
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
        placeCanvas();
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
        paint.setColor(Ui.LIME);
        canvas.drawRect(s, paint);
        paint.setStyle(Paint.Style.FILL);
        canvas.drawCircle(handleX(s.right), handleY(s.bottom), 9 * density, paint);
    }

    // Keep the handle on screen even when a layer (such as the art) overflows.
    private float handleX(float x) { return Math.max(10 * density, Math.min(getWidth() - 10 * density, x)); }
    private float handleY(float y) { return Math.max(10 * density, Math.min(getHeight() - 10 * density, y)); }

    private boolean pinch(MotionEvent e) {
        float fx = (e.getX(0) + e.getX(1)) / 2, fy = (e.getY(0) + e.getY(1)) / 2;
        float now = (float) Math.hypot(e.getX(0) - e.getX(1), e.getY(0) - e.getY(1));
        if (e.getActionMasked() == MotionEvent.ACTION_MOVE && pinched && span > 0) {
            float next = Math.max(0.5f, Math.min(6, zoom * now / span));
            float ratio = next / zoom;
            // Keep the point between the fingers under them.
            panX = fx - getWidth() / 2f - (focusX - getWidth() / 2f - panX) * ratio;
            panY = fy - getHeight() / 2f - (focusY - getHeight() / 2f - panY) * ratio;
            zoom = next;
            placeCanvas();
            invalidate();
        }
        pinched = true;
        moving = resizing = false;
        span = now;
        focusX = fx;
        focusY = fy;
        return true;
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        if (e.getPointerCount() >= 2) return pinch(e);
        // After a pinch, wait for all fingers to lift so nothing moves by accident.
        if (pinched && e.getActionMasked() != MotionEvent.ACTION_DOWN) return true;
        float x = (e.getX() - originX) / scale, y = (e.getY() - originY) / scale;
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN: {
                getParent().requestDisallowInterceptTouchEvent(true);
                JSONObject l = layer();
                resizing = false;
                moving = false;
                dragging = false;
                pinched = false;
                downX = e.getX();
                downY = e.getY();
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
                // Ignore tiny movements so a tap doesn't nudge a part.
                if (!dragging && Math.hypot(e.getX() - downX, e.getY() - downY) < 6 * density)
                    return true;
                dragging = true;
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
