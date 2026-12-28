package com.imtrinity94.palmrest;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.widget.PopupWindow;

/**
 * The pressed letter, bigger, above the finger. It has its own small window, because over the top row it is higher than the keyboard.
 * The window stays for a moment between letters, so fast typing does not open a new one for each.
 */
final class Bubble {
    private static final long LINGER_MS = 70, IDLE_MS = 700;

    private final View board;
    private final float d;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Typeface normal = Typeface.create("sans-serif", Typeface.NORMAL);
    private final int[] at = new int[2];
    private final View face;
    private PopupWindow win;
    private BoardView.Colors col;
    private String text = "";
    private Key key;

    private final Runnable hide = new Runnable() { public void run() { key = null; face.setVisibility(View.INVISIBLE); board.postDelayed(close, IDLE_MS); } };
    private final Runnable close = new Runnable() { public void run() { close(); } };

    Bubble(View board, float density) {
        this.board = board; d = density;
        face = new View(board.getContext()) {
            @Override protected void onDraw(Canvas c) { paint(c, getWidth(), getHeight()); }
        };
        face.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    void show(Key k, String s, BoardView.Colors colors) {
        if (board.getWindowToken() == null) return;
        board.removeCallbacks(hide);
        board.removeCallbacks(close);
        key = k; text = s; col = colors;
        int w = Math.round(Math.max(50 * d, (k.r - k.l) * 1.3f)), h = Math.round(56 * d);
        board.getLocationInWindow(at);
        float x = Math.max(2 * d, Math.min(board.getWidth() - w - 2 * d, (k.l + k.r - w) / 2));
        int left = at[0] + Math.round(x), top = at[1] + Math.round(k.t - 5 * d) - h;
        try {
            if (win == null) {
                win = new PopupWindow(face, w, h, false);
                win.setTouchable(false);
                win.setClippingEnabled(false);
                win.setAnimationStyle(0);
                win.setInputMethodMode(PopupWindow.INPUT_METHOD_NOT_NEEDED);
                win.showAtLocation(board, Gravity.TOP | Gravity.LEFT, left, top);
            } else win.update(left, top, w, h);
        } catch (RuntimeException e) { close(); return; }
        face.setVisibility(View.VISIBLE);
        face.invalidate();
    }

    /** The finger left this key. A quick tap still shows the letter for a moment. */
    void release(Key k) {
        if (key == null || k != key) return;
        board.removeCallbacks(hide);
        board.postDelayed(hide, LINGER_MS);
    }

    void hideNow() { if (key != null) { board.removeCallbacks(hide); hide.run(); } }

    void close() {
        board.removeCallbacks(hide);
        board.removeCallbacks(close);
        key = null;
        PopupWindow w = win;
        win = null;
        if (w != null) try { w.dismiss(); } catch (RuntimeException ignored) { }
    }

    private void paint(Canvas c, int w, int h) {
        if (col == null) return;
        float r = 12 * d;
        p.setStyle(Paint.Style.FILL);
        p.setColor(col.line);
        c.drawRoundRect(0, 0, w, h, r, r, p);
        p.setColor(col.lightBar ? col.key : col.pressed);
        c.drawRoundRect(d, d, w - d, h - d, r - d, r - d, p);
        p.setColor(col.text);
        p.setTypeface(normal);
        p.setTextAlign(Paint.Align.CENTER);
        p.setTextSize(34 * d);
        c.drawText(text, w / 2f, h / 2f - (p.ascent() + p.descent()) / 2, p);
    }
}
