package com.imtrinity94.palmrest;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.SystemClock;

/**
 * Splits the screen: the app on top, the keyboard below. Android puts what is opened "beside" into the second half,
 * so this page takes the first half for a moment, opens the keyboard beside itself, and gives its own place to the app.
 */
public final class SplitActivity extends Activity {
    static final String APP = "app";
    private static final int NEXT_TO = 0x1000;      // Intent.FLAG_ACTIVITY_LAUNCH_ADJACENT

    private final Handler main = new Handler();
    private long since;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        if (b != null) { finish(); return; }
        main.postDelayed(new Runnable() { public void run() {
            since = SystemClock.uptimeMillis();
            startActivity(new Intent(SplitActivity.this, SideActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | NEXT_TO));
            main.postDelayed(ready, 300);
        } }, 350);
    }

    private final Runnable ready = new Runnable() { public void run() {
        boolean there = SideActivity.now != null && SideActivity.split(SplitActivity.this);
        if (!there && SystemClock.uptimeMillis() - since < 2500) { main.postDelayed(this, 100); return; }
        main.postDelayed(new Runnable() { public void run() {
            String app = getIntent().getStringExtra(APP);
            Intent i = app == null ? null : getPackageManager().getLaunchIntentForPackage(app);
            if (i != null) try { startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); } catch (RuntimeException ignored) { }
            main.postDelayed(new Runnable() { public void run() { finish(); } }, 700);
        } }, 350);
    } };
}
