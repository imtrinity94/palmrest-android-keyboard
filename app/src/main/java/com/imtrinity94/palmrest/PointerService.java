package com.imtrinity94.palmrest;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.GestureDescription;
import android.app.KeyguardManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.res.Configuration;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Point;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;

/**
 * Draws the mouse pointer over every app and touches the screen where it points.
 * It asks for no access to window content, so it cannot read what is on the screen.
 */
public final class PointerService extends AccessibilityService {
    static PointerService instance;

    private static final long IDLE_MS = 9000;
    private final Handler main = new Handler(Looper.getMainLooper());
    private WindowManager wm;
    private PointerView pointer;
    private BoardView panel;
    private float x = -1, y = -1, d;
    private int sw, sh;
    private long lastTouch;
    private float ownX = -99, ownY = -99;
    private long ownUntil;

    private final List<float[]> trail = new ArrayList<float[]>();
    private boolean dragging;
    private long dragT0;
    private float scrollX, scrollY;

    private final Runnable idle = new Runnable() { public void run() { hidePointer(); } };

    // ---- life ----

    @Override protected void onServiceConnected() {
        super.onServiceConnected();
        if (new Prefs(this).agreed()) begin(); else waiting = this;
    }

    /** Switched on in Android's settings, but our own question has not been answered yet. Until then it does nothing. */
    static PointerService waiting;

    static void agreed() { if (waiting != null) waiting.begin(); }

    private void begin() {
        waiting = null;
        instance = this;
        wm = (WindowManager) getSystemService(Context.WINDOW_SERVICE);
        measure();
        PalmrestIme.restyle(); PalmrestIme.refresh();
        imeUp = PalmrestIme.visible();
        IntentFilter f = new IntentFilter(Intent.ACTION_SCREEN_OFF);
        f.addAction(Intent.ACTION_USER_PRESENT);
        f.addAction(Intent.ACTION_SCREEN_ON);
        registerReceiver(screen, f);
        updateButton();
    }

    @Override public boolean onUnbind(Intent i) { stop(); return super.onUnbind(i); }

    @Override public void onDestroy() { stop(); super.onDestroy(); }

    private void stop() {
        if (waiting == this) waiting = null;
        if (instance != this) return;
        instance = null;
        try { unregisterReceiver(screen); } catch (RuntimeException ignored) { }
        hidePointer();
        removePanel();
        removeButton();
        removeLow();
        PalmrestIme.restyle(); PalmrestIme.refresh();
    }

    @Override public void onAccessibilityEvent(AccessibilityEvent e) { }

    @Override public void onInterrupt() { }

    /** Folding or turning the phone: keep the pointer at the same relative spot. */
    @Override public void onConfigurationChanged(Configuration c) {
        super.onConfigurationChanged(c);
        if (wm == null) return;
        float fx = sw > 0 ? x / sw : .5f, fy = sh > 0 ? y / sh : .4f;
        boolean had = x >= 0;
        measure();
        if (had) { x = fx * sw; y = fy * sh; }
        dragCancel();
        if (pointer != null) { hidePointer(); show(); }
        removeButton();
        updateButton();
        if (panel != null) {
            boolean keys = panel.lay.floating;
            removePanel();
            if (keys) showKeys(); else showPanel();
        }
    }

    private void measure() {
        Point s = new Point();
        wm.getDefaultDisplay().getRealSize(s);
        sw = s.x; sh = s.y;
        d = getResources().getDisplayMetrics().density;
    }

    // ---- pointer ----

    private void show() {
        if (x < 0) { x = sw / 2f; y = sh * .35f; }
        if (pointer == null) {
            PointerView v = new PointerView(this);
            WindowManager.LayoutParams lp = new WindowManager.LayoutParams(-1, -1,
                    WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                            | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                    PixelFormat.TRANSLUCENT);
            lp.gravity = Gravity.TOP | Gravity.LEFT;
            lp.setTitle("Palmrest pointer");
            coverCutout(lp);
            try { wm.addView(v, lp); pointer = v; } catch (RuntimeException e) { return; }
        }
        pointer.removeCallbacks(idle);
        pointer.postDelayed(idle, IDLE_MS);
        pointer.invalidate();
    }

    /** Lets the pointer reach the area around the camera hole. */
    private static void coverCutout(WindowManager.LayoutParams lp) {
        try {
            WindowManager.LayoutParams.class.getField("layoutInDisplayCutoutMode").setInt(lp, Build.VERSION.SDK_INT >= 30 ? 3 : 1);
            if (Build.VERSION.SDK_INT >= 30)
                WindowManager.LayoutParams.class.getMethod("setFitInsetsTypes", int.class).invoke(lp, 0);
        } catch (Exception ignored) { }
    }

    /** Our own keyboard, if the pointer is over it. */
    private BoardView boardUnderPointer() {
        BoardView[] all = {panel, PalmrestIme.shownBoard()};
        for (BoardView b : all) {
            if (b == null || !b.isAttachedToWindow()) continue;
            b.getLocationOnScreen(at);
            if (x >= at[0] && y >= at[1] && x < at[0] + b.getWidth() && y < at[1] + b.getHeight()) return b;
        }
        return null;
    }

    private final int[] at = new int[2];
    private BoardView hovered;

    private void hover() {
        BoardView b = pointer == null ? null : boardUnderPointer();
        if (hovered != null && hovered != b) hovered.hoverOff();
        hovered = b;
        if (b != null) b.hoverAt(x - at[0], y - at[1]);
    }

    void hidePointer() {
        if (hovered != null) { hovered.hoverOff(); hovered = null; }
        if (pointer == null) return;
        pointer.removeCallbacks(idle);
        try { wm.removeView(pointer); } catch (RuntimeException ignored) { }
        pointer = null;
    }

    void move(float dx, float dy) {
        if (x < 0) show();
        x = Math.max(0, Math.min(sw - 1, x + dx));
        y = Math.max(0, Math.min(sh - 1, y + dy));
        if (dragging) trail.add(new float[]{x, y});
        show();
        hover();
    }

    // ---- touching the screen ----

    private static Path dot(float px, float py) { Path p = new Path(); p.moveTo(Math.round(px), Math.round(py)); return p; }

    private boolean send(GestureDescription.StrokeDescription s, GestureResultCallback cb) {
        lastTouch = SystemClock.uptimeMillis();
        return dispatchGesture(new GestureDescription.Builder().addStroke(s).build(), cb, null);
    }

    /** Remember where our own touch lands, so the pad never reacts to its own click. */
    private void mark(float px, float py, long ms) {
        ownX = px; ownY = py; ownUntil = SystemClock.uptimeMillis() + ms + 400;
    }

    boolean isOwnTouch(float rx, float ry) {
        return SystemClock.uptimeMillis() < ownUntil && Math.abs(rx - ownX) < 2 && Math.abs(ry - ownY) < 2;
    }

    void click() { press(45); }

    void longPress() { press(650); }

    private void press(long ms) {
        show();
        BoardView b = boardUnderPointer();
        if (b != null) {
            float bx = x - at[0], by = y - at[1];
            long before = lastTouch;
            lastTouch = SystemClock.uptimeMillis();   // so the pad stays if this key closes the keyboard, like Send
            pulse();
            if (b.pointerPress(bx, by, ms > 400)) { hover(); return; }
            lastTouch = before;
        }
        mark(x, y, ms);
        send(new GestureDescription.StrokeDescription(dot(x, y), 0, ms), null);
        pulse();
    }

    private void pulse() { if (pointer != null) pointer.pulse(); }

    void scrollPreview(float dx, float dy) {
        BoardView e = boardUnderPointer();
        if (e != null && e.emojiScroll(x - at[0], y - at[1], (dy - emojiDone) * 1.6f)) {   // our own list can follow live
            emojiDone = dy;
            overEmoji = true;
            show();
            return;
        }
        if (overEmoji) { emojiDone = 0; overEmoji = false; }
        scrollX = dx; scrollY = dy;
        show();
    }

    private float emojiDone;
    private boolean overEmoji;

    void scroll(float dx, float dy, long ms) {
        scrollX = scrollY = 0;
        show();
        if (overEmoji) { overEmoji = false; emojiDone = 0; return; }
        // Mostly up and down or mostly sideways: keep it straight, so pages don't wobble.
        if (Math.abs(dy) > 1.7f * Math.abs(dx)) dx = 0;
        else if (Math.abs(dx) > 1.7f * Math.abs(dy)) dy = 0;
        dx *= 2.2f; dy *= 2.2f;
        float m = 30 * d;
        dx = Math.max(-(sw - 2 * m), Math.min(sw - 2 * m, dx));
        dy = Math.max(-(sh * .6f), Math.min(sh * .6f, dy));
        float ax = fit(x, dx, m, sw - m), ay = fit(y, dy, m, sh - m);
        Path p = dot(ax, ay);
        p.lineTo(ax + dx, ay + dy);
        long dur = Math.max(70, Math.min(450, ms));
        mark(ax, ay, dur);
        send(new GestureDescription.StrokeDescription(p, 0, dur), null);
    }

    /** Start at the pointer, or just far enough from it that the whole swipe stays on the screen. */
    static float fit(float at, float delta, float lo, float hi) {
        float a = Math.max(lo, Math.min(hi, at));
        if (a + delta > hi) a = hi - delta;
        if (a + delta < lo) a = lo - delta;
        return a;
    }

    void dragStart() {
        show();
        trail.clear();
        trail.add(new float[]{x, y});
        dragging = true;
        dragT0 = SystemClock.uptimeMillis();
    }

    void dragCancel() {
        dragging = false;
        trail.clear();
        if (pointer != null) pointer.invalidate();
    }

    void dragEnd(boolean holdFirst) {
        if (!dragging || trail.size() < 2) { dragCancel(); return; }
        final Path p = new Path();
        float[] a = trail.get(0);
        p.moveTo(Math.round(a[0]), Math.round(a[1])); // must match where the hold ended exactly
        for (int i = 1; i < trail.size(); i++) p.lineTo(trail.get(i)[0], trail.get(i)[1]);
        final long dur = Math.max(250, Math.min(1500, SystemClock.uptimeMillis() - dragT0));
        dragCancel();
        mark(a[0], a[1], dur + 600);
        if (!holdFirst) {
            send(new GestureDescription.StrokeDescription(p, 0, dur), null);
            return;
        }
        // Press, wait for the app to pick the item up, then carry on with the same touch.
        final GestureDescription.StrokeDescription hold =
                new GestureDescription.StrokeDescription(dot(a[0], a[1]), 0, 600, true);
        send(hold, new GestureResultCallback() {
            @Override public void onCompleted(GestureDescription g) { send(hold.continueStroke(p, 0, dur, false), null); }
        });
    }

    // ---- the pad that stays when a click closes the keyboard ----

    boolean justTouched() { return SystemClock.uptimeMillis() - lastTouch < 1800; }

    boolean panelOpen() { return panel != null; }

    private boolean padBefore;   // the small pad was in use when the keyboard took its place

    /** The keyboard is taking the place of the small pad. */
    private void notePad() { if (panel != null && !panel.lay.floating) padBefore = true; }

    /** The keyboard came up, so the pad makes room. */
    void keyboardUp() { notePad(); imeShown(true); hidePanel(); }

    /** The keyboard is closing: brings the small pad back if it was in use before. False if it was not. */
    boolean padBack() {
        if (!padBefore) return false;
        if (((KeyguardManager) getSystemService(KEYGUARD_SERVICE)).isKeyguardLocked()) { padBefore = false; return false; }
        keysToPad();
        return true;
    }

    void showPanel() {
        padBefore = false;
        if (panel != null) return;
        final Prefs prefs = new Prefs(this);
        BoardView v = new BoardView(this, new PadHost(this) {
            @Override public void onDragPad(int phase, float rx, float ry) { dragPanel(phase, rx, ry); }
            @Override public void onSizePad(int phase, float rx, float ry) { sizePanel(phase, rx, ry); }
            @Override public void onClose() { hidePanel(); hidePointer(); }
            @Override public void onKeys() { openKeys(); }
            @Override public void onBack() { performGlobalAction(GLOBAL_ACTION_BACK); }
            @Override public int boardHeight(int w) { return padHeight(); }
        }, PadHost.OUT);
        v.lay.panel = true;
        v.apply(PalmrestIme.colors(this, prefs), prefs);
        try { panelAt = padParams(prefs); v.lay.mini = mini; v.lay.sizeRight = onLeft(); wm.addView(v, panelAt); panel = v; } catch (RuntimeException ignored) { }
        updateButton();
    }

    // ---- the keyboard without a text box ----

    private long keysAsked = -9999;

    /** Ask Android for the real keyboard first. With no text box it may refuse, so show our own copy then. */
    private void openKeys() {
        keysAsked = SystemClock.uptimeMillis();
        if (!PalmrestIme.showSelf()) { keysOrPad(); return; }
        main.postDelayed(new Runnable() {
            public void run() { if (!PalmrestIme.visible() && (panel == null || !panel.lay.floating)) keysOrPad(); }
        }, 350);
    }

    /** With another keyboard in use only the pad can open, so at least open that. */
    private void keysOrPad() { showKeys(); if (panel == null) { showPanel(); show(); } }

    /** True just after Keys was pressed: Android opened the keyboard and closed it again by itself. */
    boolean keysJustAsked() { return SystemClock.uptimeMillis() - keysAsked < 1500; }

    void showKeys() {
        BoardView v = PalmrestIme.floatingBoard(this);
        if (v == null) {
            Toast.makeText(this, "Choose Palmrest as your keyboard first", Toast.LENGTH_SHORT).show();
            return;
        }
        notePad();
        removePanel();
        WindowManager.LayoutParams lp = overlay(-1);
        lp.gravity = Gravity.BOTTOM;
        lp.setTitle("Palmrest keys");
        try { wm.addView(v, lp); panel = v; } catch (RuntimeException ignored) { }
        updateButton();
    }

    /** From the full keyboard back to the small pad. */
    void keysToPad() { keysAsked = -9999; removePanel(); showPanel(); show(); }

    void redrawPanel() { if (panel != null) panel.invalidate(); }

    private WindowManager.LayoutParams overlay(int w) {
        return new WindowManager.LayoutParams(w, -2, WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, PixelFormat.TRANSLUCENT);
    }

    // ---- the small pad: it goes wherever it is dragged ----

    private WindowManager.LayoutParams panelAt;
    private float grabX, grabY;

    private boolean big() { return sw >= BoardLayout.WIDE_DP * d; }
    // Its size: the one set by the resize corner, or the usual one. Shrunk all the way, only Back and Keys are left.
    private static final float MINI_W = 150, MINI_H = 94, LEAST_W = 184, LEAST_H = 140;
    private float fullW, fullH;
    private boolean mini;
    private void readSize(Prefs prefs) {
        float w = prefs.padW(big()), h = prefs.padH(big());
        fullW = keepW(w > 0 ? w * d : 320 * d);
        fullH = h > 0 ? keepH(h * d) : Math.min(236 * d, sh * .42f);
        mini = prefs.padMini(big());
    }
    private float keepW(float w) { return Math.max(LEAST_W * d, Math.min(Math.min(sw - 24 * d, 640 * d), w)); }
    private float keepH(float h) { return Math.max(LEAST_H * d, Math.min(sh * .7f, h)); }
    private int padWidth() { return (int) (mini ? MINI_W * d : fullW); }
    private int padHeight() { return (int) (mini ? MINI_H * d : fullH); }
    /** The pad is in the left half, so it grows to the right. */
    private boolean onLeft() { return panelAt.x + padWidth() / 2f < sw / 2f; }
    private float roomX() { return Math.max(1, sw - padWidth()); }
    private float topY() { return 24 * d; }                       // clear of the status bar
    private float roomY() { return Math.max(1, sh - padHeight() - 24 * d - topY()); } // and of the gesture bar

    private WindowManager.LayoutParams padParams(Prefs prefs) {
        readSize(prefs);
        WindowManager.LayoutParams lp = overlay(padWidth());
        lp.flags |= WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS;
        coverCutout(lp);
        lp.gravity = Gravity.TOP | Gravity.LEFT;
        lp.x = Math.round(prefs.padX(big()) * roomX());
        lp.y = Math.round(topY() + prefs.padY(big()) * roomY());
        lp.setTitle("Palmrest pad");
        return lp;
    }

    private void dragPanel(int phase, float rx, float ry) {
        if (panel == null || panel.lay.floating || panelAt == null) return;
        if (phase == 0) { grabX = rx - panelAt.x; grabY = ry - panelAt.y; return; }
        if (phase == 2) {
            savePad();
            return;
        }
        int nx = Math.round(Math.max(0, Math.min(roomX(), rx - grabX)));
        int ny = Math.round(Math.max(topY(), Math.min(topY() + roomY(), ry - grabY)));
        if (nx == panelAt.x && ny == panelAt.y) return;
        panelAt.x = nx; panelAt.y = ny;
        try { wm.updateViewLayout(panel, panelAt); } catch (RuntimeException ignored) { }
    }

    private void savePad() {
        Prefs prefs = new Prefs(this);
        prefs.padAt(big(), panelAt.x / roomX(), (panelAt.y - topY()) / roomY());
        prefs.padSize(big(), fullW / d, fullH / d, mini);
        panel.lay.sizeRight = onLeft();
        panel.relayout();
    }

    private float sizeW, sizeH, wasW, wasH;    // at the start of the drag
    private float edgeX, edgeY;                // the corner that stays where it is
    private boolean fromLeft, moved;

    /** The resize corner was dragged. A tap on it shrinks the pad to Back and Keys, or brings it back. */
    private void sizePanel(int phase, float rx, float ry) {
        if (panel == null || panel.lay.floating || panelAt == null) return;
        if (phase == 0) {
            grabX = rx; grabY = ry; moved = false;
            fromLeft = panel.lay.sizeRight;
            wasW = fullW; wasH = fullH;
            sizeW = mini ? LEAST_W * d - 12 * d : fullW;      // a short pull opens it again
            sizeH = mini ? LEAST_H * d - 12 * d : fullH;
            edgeX = panelAt.x + (fromLeft ? 0 : padWidth()); edgeY = panelAt.y + padHeight();
            return;
        }
        if (phase == 1) {
            if (!moved && Math.hypot(rx - grabX, ry - grabY) < 8 * d) return;
            moved = true;
            float w = sizeW + (fromLeft ? rx - grabX : grabX - rx), h = sizeH + grabY - ry;
            mini = w < LEAST_W * d || h < LEAST_H * d;
            fullW = mini ? wasW : keepW(w); fullH = mini ? wasH : keepH(h);
        } else if (phase == 2 && !moved) mini = !mini;
        resized();
        if (phase > 1) savePad();
    }

    private void resized() {
        panelAt.width = padWidth();
        panelAt.x = Math.round(Math.max(0, Math.min(roomX(), fromLeft ? edgeX : edgeX - padWidth())));
        panelAt.y = Math.round(Math.max(topY(), Math.min(topY() + roomY(), edgeY - padHeight())));
        panel.lay.mini = mini;
        panel.relayout();
        panel.requestLayout();
        try { wm.updateViewLayout(panel, panelAt); } catch (RuntimeException ignored) { }
    }

    void hidePanel() { removePanel(); updateButton(); }

    // ---- touches for the tools under the keys ----

    private View low;
    private BoardView lowBoard;

    /** An invisible layer exactly over those tools. It leaves Android's two icons and the home bar alone. */
    void catchLow(BoardView b) {
        if (b == null || instance != this) { removeLow(); return; }
        b.getLocationOnScreen(at);
        WindowManager.LayoutParams lp = overlay(Math.round(b.lay.lowR - b.lay.lowL));
        lp.height = Math.round(b.lay.lowB - b.lay.lowT);
        lp.flags |= WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS;
        coverCutout(lp);
        lp.gravity = Gravity.TOP | Gravity.LEFT;
        lp.x = Math.round(at[0] + b.lay.lowL);
        lp.y = Math.round(at[1] + b.lay.lowT);
        lp.setTitle("Palmrest tools");
        lowBoard = b;
        try {
            if (low == null) { View v = new LowTouch(this); wm.addView(v, lp); low = v; }
            else {
                WindowManager.LayoutParams o = (WindowManager.LayoutParams) low.getLayoutParams();
                if (o.x != lp.x || o.y != lp.y || o.width != lp.width || o.height != lp.height) wm.updateViewLayout(low, lp);
            }
        } catch (RuntimeException ignored) { }
    }

    private void removeLow() {
        lowBoard = null;
        if (low == null) return;
        try { wm.removeView(low); } catch (RuntimeException ignored) { }
        low = null;
    }

    private final class LowTouch extends View {
        private float x0, y0;
        private float ox, oy;      // from this layer to the keyboard as they are on the screen now, even if the layer is out of place
        private final int[] own = new int[2];
        private boolean tap;
        private final Runnable held = new Runnable() { public void run() {   // holding the gear key turns terminal mode on or off
            BoardView b = lowBoard;
            if (!tap || b == null) return;
            tap = false;
            b.lowReleased();
            b.pointerPress(x0 + ox, y0 + oy, true);
        } };

        LowTouch(Context c) { super(c); }

        @Override public boolean onTouchEvent(MotionEvent e) {
            BoardView b = lowBoard;
            if (b == null) return false;
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    x0 = e.getX(); y0 = e.getY(); tap = true;
                    b.getLocationOnScreen(own);
                    ox = e.getRawX() - e.getX() - own[0]; oy = e.getRawY() - e.getY() - own[1];
                    b.lowPressed(x0 + ox, y0 + oy);
                    if (Math.abs(ox - b.lay.lowL) > 2 || Math.abs(oy - b.lay.lowT) > 2) post(new Runnable() { public void run() { PalmrestIme.placeLow(); } });
                    removeCallbacks(held);
                    postDelayed(held, 500);
                    break;
                case MotionEvent.ACTION_MOVE:          // a swipe up from here is still the way home
                    if (tap && Math.hypot(e.getX() - x0, e.getY() - y0) > 14 * d) { tap = false; b.lowReleased(); }
                    break;
                case MotionEvent.ACTION_UP:
                    removeCallbacks(held);
                    b.lowReleased();
                    if (tap) b.pointerPress(x0 + ox, y0 + oy, false);
                    break;
                case MotionEvent.ACTION_CANCEL:
                    removeCallbacks(held);
                    tap = false;
                    b.lowReleased();
                    break;
            }
            return true;
        }
    }

    // ---- the floating button ----

    private FloatButton button;
    private WindowManager.LayoutParams buttonAt;
    private float holdX, holdY;
    private boolean imeUp;

    /** Not on the lock screen: the button and the pad go away with the screen and the button returns after unlocking. */
    private final BroadcastReceiver screen = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            if (Intent.ACTION_SCREEN_OFF.equals(i.getAction())) { padBefore = false; hidePointer(); removePanel(); removeButton(); removeLow(); }
            else {
                updateButton();
                if (!((KeyguardManager) getSystemService(KEYGUARD_SERVICE)).isKeyguardLocked()) PalmrestIme.placeLow();
            }
        }
    };

    void imeShown(boolean up) { imeUp = up; updateButton(); }

    /** The button shows only when there is no keyboard or pad to press instead. */
    void updateButton() {
        if (instance != this || wm == null) return;
        Prefs prefs = new Prefs(this);
        boolean locked = ((KeyguardManager) getSystemService(KEYGUARD_SERVICE)).isKeyguardLocked();
        boolean want = prefs.button() && panel == null && !imeUp && !locked;
        if (!want) { removeButton(); return; }
        if (button != null) return;
        FloatButton b = new FloatButton(this, PalmrestIme.colors(this, prefs), new FloatButton.Host() {
            public void tap() { open(new Prefs(PointerService.this).opens() == 1); }
            public void held() { open(new Prefs(PointerService.this).opens() != 1); }
            public void drag(int phase, float x, float y) { dragButton(phase, x, y); }
        });
        int size = (int) (48 * d);
        WindowManager.LayoutParams lp = overlay(size);
        lp.height = size;
        lp.flags |= WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS;
        coverCutout(lp);
        lp.gravity = Gravity.TOP | Gravity.LEFT;
        lp.x = Math.round(prefs.buttonX(big()) < .5f ? 10 * d : sw - size - 10 * d);
        lp.y = Math.round(40 * d + prefs.buttonY(big()) * (sh - size - 80 * d));
        lp.setTitle("Palmrest button");
        try { wm.addView(b, lp); button = b; buttonAt = lp; } catch (RuntimeException ignored) { }
    }

    /** After a change in the settings screen. */
    void restyle() { removeButton(); updateButton(); }

    private void removeButton() {
        if (button == null) return;
        try { wm.removeView(button); } catch (RuntimeException ignored) { }
        button = null;
    }

    private void open(final boolean keys) {
        main.post(new Runnable() { public void run() {   // after the button has finished with this touch
            if (keys) openKeys(); else { showPanel(); show(); }
        } });
    }

    private void dragButton(int phase, float rx, float ry) {
        if (button == null) return;
        float size = 48 * d;
        if (phase == 0) { holdX = rx - buttonAt.x; holdY = ry - buttonAt.y; return; }
        if (phase == 1) {
            buttonAt.x = Math.round(Math.max(0, Math.min(sw - size, rx - holdX)));
            buttonAt.y = Math.round(Math.max(40 * d, Math.min(sh - size - 40 * d, ry - holdY)));
        } else {
            boolean left = buttonAt.x + size / 2 < sw / 2f;  // rest against the nearer side
            buttonAt.x = Math.round(left ? 10 * d : sw - size - 10 * d);
            new Prefs(this).buttonAt(big(), left ? 0 : 1, (buttonAt.y - 40 * d) / Math.max(1, sh - size - 80 * d));
        }
        try { wm.updateViewLayout(button, buttonAt); } catch (RuntimeException ignored) { }
    }

    private void removePanel() {
        if (panel == null) return;
        try { wm.removeView(panel); } catch (RuntimeException ignored) { }
        panel = null;
    }

    // ---- drawing the pointer ----

    private final class PointerView extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path arrow = new Path();
        private final int[] loc = new int[2];
        private long pulse;

        PointerView(Context c) { super(c); }

        void pulse() { pulse = SystemClock.uptimeMillis(); invalidate(); }

        @Override protected void onDraw(Canvas c) {
            getLocationOnScreen(loc);
            c.translate(-loc[0], -loc[1]);
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setStrokeJoin(Paint.Join.ROUND);
            if (dragging && trail.size() > 1) {
                Path t = new Path();
                t.moveTo(trail.get(0)[0], trail.get(0)[1]);
                for (int i = 1; i < trail.size(); i++) t.lineTo(trail.get(i)[0], trail.get(i)[1]);
                outline(c, t, 2.5f * d);
            }
            if (scrollX != 0 || scrollY != 0) {
                // A small arrow beside the pointer: which way the page will go when the fingers lift.
                boolean up = Math.abs(scrollY) >= Math.abs(scrollX);
                float s = 5 * d, cx = x + (x > sw - 44 * d ? -16 : 30) * d, cy = y + 12 * d;
                float g = Math.signum(up ? scrollY : scrollX) * s;
                Path t = new Path();
                if (up) { t.moveTo(cx - s, cy - g / 2); t.lineTo(cx, cy + g / 2); t.lineTo(cx + s, cy - g / 2); }
                else { t.moveTo(cx - g / 2, cy - s); t.lineTo(cx + g / 2, cy); t.lineTo(cx - g / 2, cy + s); }
                outline(c, t, 2 * d);
            }
            long age = SystemClock.uptimeMillis() - pulse;
            if (age < 180) {
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(2 * d);
                p.setColor(0xFF808080);
                c.drawCircle(x, y, (6 + 10 * age / 180f) * d, p);
                postInvalidateOnAnimation();
            }
            Icons.pointer(arrow, x, y, 24 * d);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(3 * d);
            p.setColor(0xFFFFFFFF);
            c.drawPath(arrow, p);
            p.setStyle(Paint.Style.FILL);
            p.setColor(0xFF000000);
            c.drawPath(arrow, p);
        }

        private void outline(Canvas c, Path t, float w) {
            p.setStyle(Paint.Style.STROKE);
            p.setColor(0xFF000000); p.setStrokeWidth(w + 2 * d); c.drawPath(t, p);
            p.setColor(0xFFFFFFFF); p.setStrokeWidth(w); c.drawPath(t, p);
        }
    }
}
