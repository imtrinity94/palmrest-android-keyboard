package com.imtrinity94.palmrest;

import android.app.Activity;
import android.content.Intent;
import android.content.res.Configuration;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** Says what the pointer uses Android's Accessibility Service for, and asks before anything is switched on. */
public final class ConsentActivity extends Activity {
    private float d;
    private int ink, dim, card, bg;
    private LinearLayout col;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        d = getResources().getDisplayMetrics().density;
        boolean night = (getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
        ink = night ? 0xFFF5F5F5 : 0xFF111113; dim = night ? 0xFFB4B4BA : 0xFF4A4C53; card = night ? 0xFF161618 : 0xFFF1F2F5;
        bg = night ? 0xFF000000 : 0xFFFFFFFF;
        getWindow().setStatusBarColor(bg);
        getWindow().setNavigationBarColor(bg);

        LinearLayout all = new LinearLayout(this);
        all.setOrientation(LinearLayout.VERTICAL);
        all.setBackgroundColor(bg);
        all.setFitsSystemWindows(true);
        if (!night) all.setSystemUiVisibility(0x2010); // dark icons in the status and navigation bars
        int side = (int) Math.max(20 * d, (getResources().getDisplayMetrics().widthPixels - 560 * d) / 2);
        col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(side, px(28), side, px(16));
        ScrollView sv = new ScrollView(this);
        sv.setId(1);            // Android keeps the place of a view that has an id
        sv.addView(col);
        all.addView(sv, new LinearLayout.LayoutParams(-1, 0, 1));

        words("Turn on the trackpad pointer?", 26, ink, 0);
        words("Palmrest uses Android's Accessibility Service API for one thing: the mouse pointer that you move with the trackpad.", 16, ink, 10);
        words("What it does", 17, ink, 22);
        words("It shows the pointer and a small floating button over your apps. When you click, scroll or drag on the trackpad, it touches the screen where the pointer is. The Back button on the small trackpad goes back.", 15, dim, 4);
        words("Your data", 17, ink, 22);
        words("Through this service Palmrest does not read, collect or share any data. It cannot see what is on your screen or what you do in other apps. Palmrest has no internet access.", 15, dim, 4);
        words("Your choice", 17, ink, 22);
        words("The keyboard works without it, but the trackpad then has no pointer. You can switch it off at any time in Android's Accessibility settings.", 15, dim, 4);
        words("If you agree, Android's Accessibility settings open. Choose Palmrest pointer there and switch it on.", 15, ink, 22);

        LinearLayout row = new LinearLayout(this);
        row.setPadding(side, px(10), side, px(16));
        button(row, "Not now", false, new View.OnClickListener() { public void onClick(View v) { finish(); } });
        button(row, "Agree", true, new View.OnClickListener() { public void onClick(View v) { agree(); } });
        all.addView(row);
        setContentView(all);
    }

    @Override public boolean onKeyDown(int code, KeyEvent e) {
        if (code != KeyEvent.KEYCODE_ESCAPE) return super.onKeyDown(code, e);
        finish();               // the same as Not now
        return true;
    }

    private void agree() {
        new Prefs(this).set(Prefs.AGREED, true);
        if (PointerService.waiting != null) PointerService.agreed();   // already switched on in Android's settings
        else try { startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)); } catch (RuntimeException ignored) { }
        finish();
    }

    private int px(float v) { return (int) (v * d + .5f); }

    private void words(String s, float size, int color, int top) {
        TextView t = new TextView(this);
        t.setText(s); t.setTextSize(size); t.setTextColor(color); t.setLineSpacing(3 * d, 1);
        if (size > 16) t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = px(top);
        col.addView(t, lp);
    }

    private void button(LinearLayout row, String s, boolean main, View.OnClickListener go) {
        TextView t = new TextView(this);
        t.setText(s); t.setTextSize(16); t.setGravity(Gravity.CENTER);
        t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        t.setTextColor(main ? bg : ink);
        GradientDrawable g = new GradientDrawable();
        g.setColor(main ? ink : card); g.setCornerRadius(14 * d);
        t.setBackground(g);
        t.setPadding(0, px(15), 0, px(15));
        t.setMinHeight(px(48));
        Look.states(t, main ? bg : ink, 14 * d, d);
        t.setOnClickListener(go);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1);
        lp.leftMargin = main ? px(10) : 0;
        row.addView(t, lp);
    }
}
