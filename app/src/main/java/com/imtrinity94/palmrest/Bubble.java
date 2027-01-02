package com.imtrinity94.palmrest;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.view.View;

/**
 * The pressed letter, bigger, above the finger. It is drawn in the keyboard's own window, in the same frame as the pressed key.
 * A small window of its own would be slid from key to key by Android, and trail behind fast typing.
 */
final class Bubble {
    /** Room the keyboard's window needs above the keys, so that the top row's letters fit. */
    static final int ROOM_DP = 64;
    private static final long LINGER_MS = 70;

    private final View board;
    private final float d;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    Typeface font = Typeface.create("sans-serif", Typeface.NORMAL);
    private final int[] at = new int[2], from = new int[2];
    private View face;             // covers the keys and the room above them, if the keyboard has such a room
    private BoardView.Colors col;
    private String text = "";
    private Key key;

    private final Runnable hide = new Runnable() { public void run() { key = null; redraw(); } };

    Bubble(View board, float density) { this.board = board; d = density; }

    /** The see-through layer to put over the whole keyboard. It takes no touches. */
    View layer() {
        face = new View(board.getContext()) {
            // As big as the keyboard it lies over, and never the reason for its size.
            @Override protected void onMeasure(int w, int h) {
                setMeasuredDimension(MeasureSpec.getSize(w), MeasureSpec.getMode(h) == MeasureSpec.EXACTLY ? MeasureSpec.getSize(h) : 0);
            }
            @Override protected void onDraw(Canvas c) {
                if (key == null) return;
                board.getLocationInWindow(at);
                getLocationInWindow(from);
                paint(c, at[0] - from[0], at[1] - from[1]);
            }
        };
        face.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        return face;
    }

    /** Without that layer the keys draw it themselves, and the top row's letters stay inside. */
    void drawInside(Canvas c) { if (face == null && key != null) paint(c, 0, 0); }

    private void redraw() { if (face != null) face.invalidate(); else board.invalidate(); }

    void show(Key k, String s, BoardView.Colors colors) {
        board.removeCallbacks(hide);
        key = k; text = s; col = colors;
        redraw();
    }

    /** The finger left this key. A quick tap still shows the letter for a moment. */
    void release(Key k) {
        if (key == null || k != key) return;
        board.removeCallbacks(hide);
        board.postDelayed(hide, LINGER_MS);
    }

    void hideNow() { if (key != null) { board.removeCallbacks(hide); hide.run(); } }

    private void paint(Canvas c, float dx, float dy) {
        if (col == null) return;
        float w = Math.max(50 * d, (key.r - key.l) * 1.3f), h = 56 * d, r = 12 * d;
        float l = dx + Math.max(2 * d, Math.min(board.getWidth() - w - 2 * d, (key.l + key.r - w) / 2));
        float t = Math.max(d, dy + key.t - 5 * d - h);
        p.setStyle(Paint.Style.FILL);
        p.setColor(col.line);
        c.drawRoundRect(l, t, l + w, t + h, r, r, p);
        p.setColor(col.lightBar ? col.key : col.pressed);
        c.drawRoundRect(l + d, t + d, l + w - d, t + h - d, r - d, r - d, p);
        p.setColor(col.text);
        p.setTypeface(font);
        p.setTextAlign(Paint.Align.CENTER);
        p.setTextSize(34 * d);
        c.drawText(text, l + w / 2, t + h / 2 - (p.ascent() + p.descent()) / 2, p);
    }
}
