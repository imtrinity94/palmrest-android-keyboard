package com.imtrinity94.palmrest;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;

/** The small round button that opens the trackpad or the keyboard from any app. */
@SuppressLint("ViewConstructor")
final class FloatButton extends View {
    interface Host {
        void tap();
        void held();
        void drag(int phase, float rawX, float rawY); // 0 start, 1 move, 2 end
    }

    private final Host host;
    private final BoardView.Colors col;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float d;
    private float x0, y0;
    private boolean down, dragging, done;
    private final Runnable hold = new Runnable() {
        public void run() { done = true; performHapticFeedback(HapticFeedbackConstants.LONG_PRESS); host.held(); }
    };

    FloatButton(Context c, BoardView.Colors col, Host h) {
        super(c);
        host = h; this.col = col;
        d = c.getResources().getDisplayMetrics().density;
        setAlpha(.8f);
        setContentDescription("Open the trackpad");
    }

    @Override protected void onDraw(Canvas c) {
        float x = getWidth() / 2f, y = getHeight() / 2f, r = x - d;
        p.setStyle(Paint.Style.FILL);
        p.setColor(col.line);
        c.drawCircle(x, y, r, p);
        p.setColor(down ? col.pressed : col.pad);
        c.drawCircle(x, y, r - d, p);
        p.setColor(col.text);
        Icons.draw(c, p, Key.PAD, x, y, 9 * d, false);
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                x0 = e.getRawX(); y0 = e.getRawY();
                down = true; dragging = done = false;
                host.drag(0, x0, y0);
                postDelayed(hold, 450);
                break;
            case MotionEvent.ACTION_MOVE:
                if (done) break;
                if (!dragging && Math.hypot(e.getRawX() - x0, e.getRawY() - y0) > 9 * d) { dragging = true; removeCallbacks(hold); }
                if (dragging) host.drag(1, e.getRawX(), e.getRawY());
                break;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                removeCallbacks(hold);
                down = false;
                if (dragging) host.drag(2, 0, 0);
                else if (!done && e.getActionMasked() == MotionEvent.ACTION_UP) host.tap();
                break;
        }
        invalidate();
        return true;
    }
}
