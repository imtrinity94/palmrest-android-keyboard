package com.imtrinity94.palmrest;

import android.app.Activity;
import android.content.res.Configuration;
import android.os.Bundle;
import android.os.Handler;
import android.view.Gravity;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.TextView;
import android.widget.Toast;

/**
 * The keyboard as one half of a split screen, so the other app really gets a smaller screen and nothing is covered.
 * This window never takes the focus: the other app keeps its text box, and the keyboard service types into it as always.
 */
public final class SideActivity extends Activity {
    /** The one on the screen now. */
    static SideActivity now;

    private final Handler main = new Handler();
    private BoardView keys;
    private TextView hint;
    private boolean wasSplit;

    static boolean split(Activity a) {
        try { return (Boolean) Activity.class.getMethod("isInMultiWindowMode").invoke(a); }
        catch (Exception e) { return false; }
    }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE);
    }

    @Override protected void onStart() {
        super.onStart();
        now = this;
        if (split(this)) wasSplit = true;
        if (!build()) {
            Toast.makeText(this, "Choose Palmrest as your keyboard first", Toast.LENGTH_LONG).show();
            finish();
        }
    }

    boolean build() {
        keys = PalmrestIme.beside(this);
        if (keys == null) return false;
        BoardView.Colors c = PalmrestIme.colors(this, new Prefs(this));
        FrameLayout f = new FrameLayout(this);
        f.setBackgroundColor(c.bg);
        f.setFitsSystemWindows(true);
        f.addView(keys, new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM));
        hint = new TextView(this);
        hint.setText("The screen is not split. Open Recents, tap the icon of your app and choose split screen.");
        hint.setTextColor(c.text);
        hint.setBackgroundColor(c.bg);
        hint.setTextSize(16);
        hint.setGravity(Gravity.CENTER);
        int room = (int) (24 * getResources().getDisplayMetrics().density);
        hint.setPadding(room, room, room, room);
        hint.setVisibility(TextView.GONE);
        f.addView(hint, new FrameLayout.LayoutParams(-1, -2, Gravity.TOP));
        setContentView(f);
        getWindow().setStatusBarColor(c.bg);
        getWindow().setNavigationBarColor(c.bg);
        int light = 0x2000 | 0x10;      // dark system icons, above and below
        f.setSystemUiVisibility(c.lightBar ? light : 0);
        look();
        return true;
    }

    /** Alone on the screen for a while: say what is missing. */
    private void look() {
        main.removeCallbacks(alone);
        if (hint != null) hint.setVisibility(TextView.GONE);
        main.postDelayed(alone, 3000);
    }

    private final Runnable alone = new Runnable() { public void run() {
        if (hint != null && !split(SideActivity.this)) hint.setVisibility(TextView.VISIBLE);
    } };

    @Override public void onConfigurationChanged(Configuration c) {
        super.onConfigurationChanged(c);
        if (now == this) build();
    }

    /** The other half was closed, so there is nothing left to type into. */
    public void onMultiWindowModeChanged(boolean in) {
        if (in) { wasSplit = true; look(); }
        else if (wasSplit) finish();
    }

    @Override protected void onStop() {
        super.onStop();
        main.removeCallbacks(alone);
        if (now == this) { now = null; PalmrestIme.besideGone(); }
    }
}
