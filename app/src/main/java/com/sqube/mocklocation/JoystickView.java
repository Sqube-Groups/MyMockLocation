package com.sqube.mocklocation;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;

/** Drag the knob to walk; further from the centre is faster, up to the chosen speed. */
public class JoystickView extends View {
    interface OnMove { void onMove(float heading, float strength); }

    private final Paint base = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint knob = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final int[] origin = new int[2];
    private float dx, dy;
    /** Keep moving in the last direction after the finger lifts; tap the stick to stop. */
    private boolean hold;
    OnMove onMove;

    public JoystickView(Context c, AttributeSet a) {
        super(c, a);
        base.setColor(c.getColor(R.color.surface));
        base.setAlpha(225);
        knob.setColor(c.getColor(R.color.accent));
    }

    void setHold(boolean on) {
        hold = on;
        if (!on) release();
    }

    void release() {
        dx = dy = 0;
        send(0);
        invalidate();
    }

    @Override protected void onDraw(Canvas canvas) {
        float r = getWidth() / 2f;
        canvas.drawCircle(r, r, r, base);
        canvas.drawCircle(r + dx, r + dy, r * 0.42f, knob);
    }

    @SuppressLint("ClickableViewAccessibility") // continuous control, has no click action
    @Override public boolean onTouchEvent(MotionEvent e) {
        float r = getWidth() / 2f, reach = r * 0.58f;
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                getParent().requestDisallowInterceptTouchEvent(true);
                getLocationOnScreen(origin); // fixed for the gesture, even if the layout shifts
                performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
            case MotionEvent.ACTION_MOVE:
                dx = e.getRawX() - origin[0] - r;
                dy = e.getRawY() - origin[1] - r;
                float len = (float) Math.hypot(dx, dy);
                if (len > reach) {
                    dx *= reach / len;
                    dy *= reach / len;
                    len = reach;
                }
                float strength = len / reach;
                send(strength < 0.15f ? 0 : strength);
                break;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                if (!hold || Math.hypot(dx, dy) < reach * 0.15f) release();
                break;
            default:
                return true;
        }
        invalidate();
        return true;
    }

    private void send(float strength) {
        if (onMove != null) onMove.onMove((float) Math.toDegrees(Math.atan2(dx, -dy)), strength);
    }
}
