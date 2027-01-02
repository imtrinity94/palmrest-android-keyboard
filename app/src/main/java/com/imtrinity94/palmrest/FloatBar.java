package com.imtrinity94.palmrest;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.MotionEvent;
import android.view.View;

/** The edges of the floating keyboard: the bar on top moves it and has its three buttons, the thin one below has the resize corner. */
final class FloatBar extends View {
    static final int DOCK = 1, CLEAR = 2, CLOSE = 3;
    static final int TOP_DP = 34, FOOT_DP = 22;

    interface Host {
        void tap(int button);
        void move(int phase, float rawX, float rawY);   // 0 start, 1 move, 2 end
        void size(int phase, float rawX, float rawY);
    }

    private static final int NONE = 0, MOVE = 10, SIZE = 11;
    private final Host host;
    private final boolean foot;
    private final float d;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private BoardView.Colors col = BoardView.Colors.dark();
    private int held = NONE;

    FloatBar(Context c, boolean foot, Host h) {
        super(c);
        host = h; this.foot = foot;
        d = c.getResources().getDisplayMetrics().density;
        if (!foot) setContentDescription("Move the keyboard");
    }

    void colors(BoardView.Colors c) { col = c; invalidate(); }

    private int at(float x) {
        float w = getWidth();
        if (foot) return x > w - 64 * d ? SIZE : NONE;
        return x < 52 * d ? DOCK : x > w - 48 * d ? CLOSE : x > w - 96 * d ? CLEAR : MOVE;
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                held = at(e.getX());
                if (held == NONE) return true;
                break;
            case MotionEvent.ACTION_MOVE: break;
            case MotionEvent.ACTION_UP:
                int was = held;
                held = NONE;
                if (was == MOVE) host.move(2, e.getRawX(), e.getRawY());
                else if (was == SIZE) host.size(2, e.getRawX(), e.getRawY());
                else if (was != NONE && at(e.getX()) == was) host.tap(was);
                invalidate();
                return true;
            case MotionEvent.ACTION_CANCEL:
                if (held == MOVE) host.move(2, e.getRawX(), e.getRawY());
                if (held == SIZE) host.size(2, e.getRawX(), e.getRawY());
                held = NONE;
                invalidate();
                return true;
            default: return true;
        }
        int phase = e.getActionMasked() == MotionEvent.ACTION_DOWN ? 0 : 1;
        if (held == MOVE) host.move(phase, e.getRawX(), e.getRawY());
        if (held == SIZE) host.size(phase, e.getRawX(), e.getRawY());
        invalidate();
        return true;
    }

    private void stroke(int button) {
        p.setColor(held == button ? col.text : col.dim);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(1.7f * d);
        p.setStrokeCap(Paint.Cap.ROUND);
    }

    @Override protected void onDraw(Canvas c) {
        c.drawColor(col.bg);
        float w = getWidth(), y = getHeight() / 2f;
        if (foot) {
            stroke(SIZE);
            float x = w - 17 * d, s = 4 * d;
            c.drawLine(x - s, y - s, x + s, y + s, p);
            c.drawLine(x + s, y + s, x + s, y - s * .2f, p);
            c.drawLine(x + s, y + s, x - s * .2f, y + s, p);
            return;
        }
        stroke(DOCK);                                // a screen with the keyboard at its bottom
        float x = 24 * d;
        c.drawRoundRect(x - 8 * d, y - 6.5f * d, x + 8 * d, y + 6.5f * d, 2 * d, 2 * d, p);
        c.drawLine(x - 8 * d, y + 1.5f * d, x + 8 * d, y + 1.5f * d, p);
        stroke(CLEAR);
        x = w - 72 * d;
        c.drawCircle(x, y, 6.5f * d, p);
        p.setStyle(Paint.Style.FILL);
        c.drawArc(x - 6.5f * d, y - 6.5f * d, x + 6.5f * d, y + 6.5f * d, -90, 180, true, p);
        stroke(CLOSE);
        x = w - 24 * d;
        c.drawLine(x - 5 * d, y - 5 * d, x + 5 * d, y + 5 * d, p);
        c.drawLine(x - 5 * d, y + 5 * d, x + 5 * d, y - 5 * d, p);
        p.setStyle(Paint.Style.FILL);
        p.setColor(held == MOVE ? col.text : col.dim);
        float m = (52 * d + w - 96 * d) / 2;
        c.drawRoundRect(m - 20 * d, y - 2 * d, m + 20 * d, y + 2 * d, 2 * d, 2 * d, p);
    }
}
