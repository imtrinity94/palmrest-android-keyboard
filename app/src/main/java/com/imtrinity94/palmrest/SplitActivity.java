package com.imtrinity94.palmrest;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.SystemClock;
import android.view.Gravity;
import android.widget.TextView;
import android.widget.Toast;

/**
 * Splits the screen: the app on top, the keyboard below. Android puts what is opened "beside" into the second half,
 * so this page takes the first half for a moment, opens the keyboard beside itself, and gives its own place to the app.
 */
public final class SplitActivity extends Activity {
    static final String APP = "app";
    private static final int NEXT_TO = 0x1000;      // Intent.FLAG_ACTIVITY_LAUNCH_ADJACENT

    /** Only since Android 12L can an app split the screen by itself. */
    static final boolean WORKS = android.os.Build.VERSION.SDK_INT >= 32;

    private static final int SETTLE_MS = 2000;      // for more than a second after a split starts, Android does not listen to "beside"

    private final Handler main = new Handler();
    private long since;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        if (b != null) { finish(); return; }
        BoardView.Colors c = PalmrestIme.colors(this, new Prefs(this));
        TextView t = new TextView(this);
        t.setText("Splitting the screen");
        t.setTextSize(16); t.setTextColor(c.dim); t.setBackgroundColor(c.bg); t.setGravity(Gravity.CENTER);
        setContentView(t);
        main.postDelayed(new Runnable() { public void run() {
            since = SystemClock.uptimeMillis();
            startActivity(new Intent(SplitActivity.this, SideActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | NEXT_TO));
            main.postDelayed(ready, 300);
        } }, 350);
    }

    private final Runnable ready = new Runnable() { public void run() {
        boolean there = SideActivity.now != null && SideActivity.split(SideActivity.now);
        if (!there && SystemClock.uptimeMillis() - since < 2500) { main.postDelayed(this, 100); return; }
        if (!there) { sorry(); return; }
        main.postDelayed(app, SETTLE_MS);
    } };

    private final Runnable app = new Runnable() { public void run() {
        String name = getIntent().getStringExtra(APP);
        Intent i = name == null ? null : getPackageManager().getLaunchIntentForPackage(name);
        SideActivity keys = SideActivity.now;
        if (i == null || keys == null) { sorry(); return; }
        i.setPackage(null);      // the same as the home screen's own, so the running app comes back instead of opening a second time
        // Asked for by the lower half, "beside" means the upper one. Started from here, the app would take the whole screen.
        try { keys.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | NEXT_TO)); } catch (RuntimeException e) { sorry(); return; }
        main.postDelayed(new Runnable() { public void run() {
            if (SideActivity.now == null || !SideActivity.split(SideActivity.now)) sorry(); else finish();
        } }, 900);
    } };

    private void sorry() {
        Toast.makeText(getApplicationContext(), "This app could not share the screen", Toast.LENGTH_LONG).show();
        finish();
    }
}
