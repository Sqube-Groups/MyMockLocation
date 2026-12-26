package com.sqube.mocklocation;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PointF;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** Transparent sheet over the map: one finger draws a route, two fingers move and zoom the map below. */
public class DrawView extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final float gap = 4 * getResources().getDisplayMetrics().density;
    private List<PointF> points = new ArrayList<>();
    Consumer<List<PointF>> onStroke;
    /** View below, the same size as this one, that gets two-finger gestures. */
    View below;
    private boolean navigating;

    public DrawView(Context c, AttributeSet a) {
        super(c, a);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(gap * 1.4f);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeJoin(Paint.Join.ROUND);
        paint.setColor(0xFF1A73E8);
    }

    @Override protected void onDraw(Canvas canvas) { canvas.drawPath(path, paint); }

    @SuppressLint("ClickableViewAccessibility") // drawing has no click equivalent; stops can be added by pin
    @Override public boolean onTouchEvent(MotionEvent e) {
        int action = e.getActionMasked();
        if (action == MotionEvent.ACTION_POINTER_DOWN && !navigating && below != null) {
            navigating = true;
            points = new ArrayList<>(); // the first finger was not drawing after all
            path.reset();
            invalidate();
            MotionEvent first = MotionEvent.obtain(e.getDownTime(), e.getEventTime(),
                    MotionEvent.ACTION_DOWN, e.getX(0), e.getY(0), e.getMetaState());
            below.dispatchTouchEvent(first); // the map needs a complete gesture from its start
            first.recycle();
        }
        if (navigating) {
            below.dispatchTouchEvent(e);
            if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) navigating = false;
            return true;
        }
        switch (action) {
            case MotionEvent.ACTION_DOWN:
                points = new ArrayList<>();
                path.reset();
                path.moveTo(e.getX(), e.getY());
                points.add(new PointF(e.getX(), e.getY()));
                break;
            case MotionEvent.ACTION_MOVE:
                for (int i = 0; i < e.getHistorySize(); i++) add(e.getHistoricalX(i), e.getHistoricalY(i));
                add(e.getX(), e.getY());
                break;
            case MotionEvent.ACTION_UP:
                List<PointF> done = points;
                points = new ArrayList<>();
                path.reset();
                if (done.size() > 2 && onStroke != null) onStroke.accept(done);
                break;
            case MotionEvent.ACTION_CANCEL:
                points = new ArrayList<>();
                path.reset();
                break;
            default:
                return true;
        }
        invalidate();
        return true;
    }

    private void add(float x, float y) {
        if (points.isEmpty()) return;
        PointF last = points.get(points.size() - 1);
        if (Math.hypot(x - last.x, y - last.y) < gap) return;
        points.add(new PointF(x, y));
        path.lineTo(x, y);
    }
}
