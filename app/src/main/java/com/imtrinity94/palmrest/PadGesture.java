package com.imtrinity94.palmrest;

/**
 * Turns fingers on the pad into mouse actions. No Android code in here.
 *
 * Android cancels an app's own touches while a real finger is on the glass, so clicks,
 * scrolls and drags are all handed over only once the last finger has lifted.
 */
final class PadGesture {
    interface Out {
        void move(float dx, float dy);
        void click();
        void longPress();
        void scrollPreview(float dx, float dy);
        void scroll(float dx, float dy, long ms);
        void dragStart();
        void dragEnd(boolean holdFirst);
        void dragCancel();
    }

    static final int NONE = 0, CLICK = 1, HOLD = 2;
    private static final long TAP_MS = 230;

    private final float d;
    private final Out out;
    private float gain = 1;

    private final int[] id = {-1, -1};
    private final float[] x = new float[2], y = new float[2];
    private float sx, sy, slop;
    private long t0, lastT, scrollT0;
    private int most;
    private boolean moved, scrolling, strip;
    private float scrollX, scrollY, travel;

    private int button = NONE, buttonId = -1;
    private boolean dragging;

    PadGesture(float density, Out out) { d = density; slop = 7 * density; this.out = out; }

    /** 0..100 from the settings screen. */
    void setSpeed(int s) { gain = 0.5f + s / 100f; }

    int button() { return button; }
    boolean dragging() { return dragging; }
    private int fingers() { return (id[0] >= 0 ? 1 : 0) + (id[1] >= 0 ? 1 : 0); }

    void buttonDown(int which, int pid) {
        if (button != NONE) return;
        button = which; buttonId = pid;
        int s = id[0] >= 0 ? 0 : 1;
        if (id[s] >= 0) { sx = x[s]; sy = y[s]; moved = false; } // a resting finger must really move to start a drag
    }

    void down(int pid, float px, float py, long t) {
        int s = id[0] < 0 ? 0 : id[1] < 0 ? 1 : -1;
        if (s < 0) return;
        boolean first = fingers() == 0;
        id[s] = pid; x[s] = px; y[s] = py;
        if (first) { strip = false; t0 = t; most = 1; moved = scrolling = false; travel = 0; sx = px; sy = py; }
        else { most = 2; scrollX = scrollY = 0; }
        lastT = t;
    }

    /** A finger on the scroll strip: it only ever scrolls up or down. */
    void stripDown(int pid, float px, float py, long t) {
        if (fingers() > 0 || button != NONE) return;
        down(pid, px, py, t);
        strip = true;
        scrollX = scrollY = 0;
    }

    void move(int pid, float px, float py, long t) {
        int s = pid == id[0] ? 0 : pid == id[1] ? 1 : -1;
        if (s < 0) return;
        float dx = px - x[s], dy = py - y[s];
        if (dx == 0 && dy == 0) return;
        x[s] = px; y[s] = py;
        if (pending != 0) return;                 // already released, waiting for the last finger
        if (strip) {
            if (pid != id[0]) return;
            scrollY += dy;
            if (!scrolling && Math.abs(scrollY) > slop) { scrolling = true; scrollT0 = t; }
            if (scrolling) { lastT = t; out.scrollPreview(0, scrollY); }
            return;
        }
        if (most == 2 && button == NONE) {
            if (fingers() < 2) return;            // one finger left after a scroll: wait for it to lift
            scrollX += dx / 2; scrollY += dy / 2;
            if (!scrolling && Math.hypot(scrollX, scrollY) > slop) {
                scrolling = true; scrollT0 = t;
            }
            if (scrolling) { lastT = t; out.scrollPreview(scrollX, scrollY); }
            return;
        }
        if (!moved) {
            if (Math.hypot(px - sx, py - sy) < slop) return;
            moved = true; lastT = t;
            dx = 0; dy = 0;
            if (button != NONE && !dragging) { dragging = true; out.dragStart(); }
            return;
        }
        float ms = Math.max(4, t - lastT), v = (float) Math.hypot(dx, dy) / d / ms; // dp per ms
        lastT = t;
        float g = gain * (0.8f + 1.5f * Math.min(v, 1.6f));
        out.move(dx * g, dy * g);
    }

    /** last = no finger at all is left on the keyboard. */
    void up(int pid, long t, boolean last) {
        if (pid == buttonId) {
            int b = button;
            button = NONE; buttonId = -1;
            if (dragging) {
                dragging = false;
                pending = b == HOLD ? P_DRAG_HOLD : P_DRAG;
                most = 0; moved = true;
            } else pending = b == HOLD ? P_LONG : P_CLICK;
            flush(last);
            return;
        }
        int s = pid == id[0] ? 0 : pid == id[1] ? 1 : -1;
        if (s >= 0) {
            id[s] = -1;
            if (fingers() == 0 && button == NONE && pending == 0) {
                if (scrolling) { pending = P_SCROLL; scrollMs = Math.max(1, lastT - scrollT0); }
                else if (!strip && !moved && t - t0 <= TAP_MS) pending = most == 2 ? P_LONG : most == 1 ? P_CLICK : 0;
                scrolling = false;
            }
        }
        flush(last);
    }

    private static final int P_CLICK = 1, P_LONG = 2, P_SCROLL = 3, P_DRAG = 4, P_DRAG_HOLD = 5;
    private int pending;
    private long scrollMs;

    private void flush(boolean last) {
        if (!last || pending == 0) return;
        int p = pending;
        pending = 0;
        if (p == P_CLICK) out.click();
        else if (p == P_LONG) out.longPress();
        else if (p == P_SCROLL) out.scroll(scrollX, scrollY, scrollMs);
        else out.dragEnd(p == P_DRAG_HOLD);
    }

    void cancel() {
        id[0] = id[1] = -1;
        button = NONE; buttonId = -1;
        pending = 0;
        if (dragging) out.dragCancel();
        if (scrolling) out.scrollPreview(0, 0);
        dragging = scrolling = moved = false;
        most = 0;
    }
}
