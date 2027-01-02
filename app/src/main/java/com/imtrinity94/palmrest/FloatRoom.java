package com.imtrinity94.palmrest;

import android.content.Context;
import android.graphics.Outline;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.widget.FrameLayout;
import android.widget.LinearLayout;

/**
 * Holds the keyboard. Usually it is just the keys at the bottom of the screen, with some empty room on top for the bigger letter.
 * While the keyboard floats, this covers the whole screen, see-through, and the keys are a card that can be put anywhere in it.
 */
final class FloatRoom extends FrameLayout {
    static final float LEAST_W = 270, MOST_W = BoardLayout.WIDE_DP - 10, LEAST_H = 190, MOST_H = 420;
    private static final float[] CLEAR = {1, .8f, .6f, .4f};

    private final float d;
    private final Prefs prefs;
    private final LinearLayout card;
    private final FloatBar bar, foot;
    private final Runnable changed;
    final boolean big;                       // the unfolded screen, which has settings of its own
    boolean on;
    private float fx, fy, w, h;              // place as 0..1 of the free room, width and height of the keys in dp
    private float freeX, freeY;
    private float fromX, fromY, was1, was2;  // at the start of a drag

    /** changed: the keys are at another place or have another size. tap: a button of the bar. */
    FloatRoom(Context c, Prefs prefs, LinearLayout card, final FloatBar.Host tap, Runnable changed) {
        super(c);
        this.prefs = prefs; this.card = card; this.changed = changed;
        d = c.getResources().getDisplayMetrics().density;
        big = c.getResources().getDisplayMetrics().widthPixels >= BoardLayout.WIDE_DP * d;
        FloatBar.Host hand = new FloatBar.Host() {
            public void tap(int b) { if (b == FloatBar.CLEAR) clearer(); else tap.tap(b); }
            public void move(int phase, float x, float y) { drag(phase, x, y); }
            public void size(int phase, float x, float y) { resize(phase, x, y); }
        };
        bar = new FloatBar(c, false, hand);
        foot = new FloatBar(c, true, hand);
        card.addView(bar, 0, new LinearLayout.LayoutParams(-1, Math.round(FloatBar.TOP_DP * d)));
        card.addView(foot, new LinearLayout.LayoutParams(-1, Math.round(FloatBar.FOOT_DP * d)));
        addView(card, new LayoutParams(-1, -2));
        card.setOutlineProvider(new ViewOutlineProvider() {
            @Override public void getOutline(View v, Outline o) { o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), 16 * d); }
        });
        fx = prefs.floatAt(big, "X", big ? 1 : .5f); fy = prefs.floatAt(big, "Y", .6f);
        w = prefs.floatAt(big, "W", 0); h = prefs.floatAt(big, "H", 0);
        set(prefs.floats(big));
    }

    void set(boolean floating) {
        on = floating;
        bar.setVisibility(on ? VISIBLE : GONE);
        foot.setVisibility(on ? VISIBLE : GONE);
        card.setClipToOutline(on);
        card.setElevation(on ? 10 * d : 0);
        card.setAlpha(on ? CLEAR[prefs.clear() % CLEAR.length] : 1);
        LayoutParams lp = (LayoutParams) card.getLayoutParams();
        lp.gravity = Gravity.TOP | Gravity.LEFT;
        lp.leftMargin = 0;
        lp.topMargin = on ? 0 : Math.round(Bubble.ROOM_DP * d);
        lp.width = -1;
        card.setLayoutParams(lp);
        requestLayout();
    }

    void colors(BoardView.Colors c) {
        bar.colors(c); foot.colors(c);
        GradientDrawable edge = new GradientDrawable();
        edge.setCornerRadius(16 * d);
        edge.setStroke(Math.max(1, Math.round(d)), c.line);
        card.setForeground(on ? edge : null);
    }

    /** The height for the keys in pixels. */
    int keysHeight() { return Math.round(tall() * d); }

    private float tall() { return Math.max(LEAST_H, Math.min(roomH(), h > 0 ? h : 268)); }
    private float roomH() {
        float all = getMeasuredHeight() > 0 ? getMeasuredHeight() : getResources().getDisplayMetrics().heightPixels;
        return Math.min(MOST_H, all / d - FloatBar.TOP_DP - FloatBar.FOOT_DP - 24);
    }
    private float wide(float screen) { return Math.max(LEAST_W, Math.min(Math.min(MOST_W, screen - 8), w > 0 ? w : Math.min(380, screen * .9f))); }

    @Override protected void onMeasure(int ws, int hs) {
        if (!on) { super.onMeasure(ws, hs); return; }
        int sw = MeasureSpec.getSize(ws), sh = MeasureSpec.getMode(hs) == MeasureSpec.UNSPECIFIED ? getResources().getDisplayMetrics().heightPixels : MeasureSpec.getSize(hs);
        LayoutParams lp = (LayoutParams) card.getLayoutParams();
        lp.width = Math.round(wide(sw / d) * d);
        lp.leftMargin = lp.topMargin = 0;
        int full = MeasureSpec.makeMeasureSpec(sh, MeasureSpec.EXACTLY);
        super.onMeasure(ws, full);
        float edge = 4 * d;
        freeX = Math.max(1, sw - card.getMeasuredWidth() - 2 * edge);
        freeY = Math.max(1, sh - card.getMeasuredHeight() - 5 * edge);      // and clear of the gesture bar
        lp.leftMargin = Math.round(edge + fx * freeX);
        lp.topMargin = Math.round(edge + fy * freeY);
    }

    @Override protected void onLayout(boolean c, int l, int t, int r, int b) { super.onLayout(c, l, t, r, b); changed.run(); int[] o = new int[2]; card.getLocationOnScreen(o); if (on) android.util.Log.i("CARD", o[0] + " " + o[1] + " " + card.getWidth() + " " + card.getHeight()); }

    private void clearer() {
        int n = (prefs.clear() + 1) % CLEAR.length;
        prefs.set("floatClear", n);
        card.setAlpha(CLEAR[n]);
    }

    private static float part(float v) { return Math.max(0, Math.min(1, v)); }

    private void drag(int phase, float x, float y) {
        if (phase == 0) { fromX = x; fromY = y; was1 = fx; was2 = fy; return; }
        if (phase == 2) { save(); return; }
        fx = part(was1 + (x - fromX) / freeX);
        fy = part(was2 + (y - fromY) / freeY);
        requestLayout();
    }

    private float left, top;                 // the corner that stays while the other one is pulled

    private void resize(int phase, float x, float y) {
        if (phase == 0) {
            fromX = x; fromY = y; was1 = wide(getWidth() / d); was2 = tall();
            left = card.getLeft(); top = card.getTop();
            return;
        }
        if (phase == 2) { save(); return; }
        float nw = Math.max(LEAST_W, Math.min(Math.min(MOST_W, (getWidth() - 4 * d - left) / d), was1 + (x - fromX) / d));
        float most = Math.min(roomH(), (getHeight() - 20 * d - top - card.getHeight()) / d + tall());     // down to the bottom of the screen
        float nh = Math.max(LEAST_H, Math.min(most, was2 + (y - fromY) / d));
        float grownW = (nw - wide(getWidth() / d)) * d, grownH = (nh - tall()) * d;
        w = nw; h = nh;
        float edge = 4 * d;
        fx = part((left - edge) / Math.max(1, freeX - grownW));
        fy = part((top - edge) / Math.max(1, freeY - grownH));
        for (int i = 0; i < card.getChildCount(); i++) card.getChildAt(i).requestLayout();
    }

    private void save() { prefs.floatAt(big, fx, fy, w, h); }
}
