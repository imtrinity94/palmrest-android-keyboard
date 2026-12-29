package com.imtrinity94.palmrest;

import android.app.Activity;
import android.content.res.Configuration;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;

/** Everything Palmrest remembers from boxes for names, email addresses and phone numbers, with a way to delete it. */
public final class DetailsActivity extends Activity {
    private Facts facts;
    private LinearLayout col;
    private float d;
    private int ink, dim, card;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        facts = new Facts(this);
        d = getResources().getDisplayMetrics().density;
        boolean night = (getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
        ink = night ? 0xFFF5F5F5 : 0xFF111113; dim = night ? 0xFF9A9AA0 : 0xFF5F6168; card = night ? 0xFF161618 : 0xFFF1F2F5;
        int bg = night ? 0xFF000000 : 0xFFFFFFFF;
        getWindow().setStatusBarColor(bg);
        getWindow().setNavigationBarColor(bg);
        ScrollView all = new ScrollView(this);
        all.setBackgroundColor(bg);
        all.setFitsSystemWindows(true);
        if (!night) all.setSystemUiVisibility(0x2010); // dark icons in the status and navigation bars
        int side = (int) Math.max(20 * d, (getResources().getDisplayMetrics().widthPixels - 560 * d) / 2);
        col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(side, px(24), side, px(48));
        all.addView(col);
        setContentView(all);
    }

    @Override protected void onResume() { super.onResume(); facts.load(); fill(); }

    @Override public boolean onKeyDown(int code, KeyEvent e) {
        if (code != KeyEvent.KEYCODE_ESCAPE) return super.onKeyDown(code, e);
        finish();
        return true;
    }

    private void fill() {
        col.removeAllViews();
        col.addView(words("My details", 26, ink), at(0));
        boolean on = new Prefs(this).details();
        ArrayList<Facts.Fact> list = new ArrayList<Facts.Fact>(facts.all());
        col.addView(words(list.isEmpty() ? (on ? "Nothing yet. What you type into boxes for a name, email address or phone number will show up here."
                : "Nothing here. Switch on \"Remember and suggest my details\" in the settings to start.")
                : "They are kept on this phone only. Palmrest offers a detail from the second time you use it." + (on ? "" : " This is switched off now, so none are offered."), 15, dim), at(6));
        for (final Facts.Fact f : list) {
            LinearLayout row = new LinearLayout(this);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(px(16), px(6), px(6), px(6));
            row.setBackground(shape());
            LinearLayout t = new LinearLayout(this);
            t.setOrientation(LinearLayout.VERTICAL);
            t.addView(words(Facts.LABEL[f.kind] + (f.count < Facts.OFTEN ? ", used once, not offered yet" : ""), 13, dim));
            t.addView(words(f.value, 16, ink));
            row.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
            row.addView(button("Delete", "Delete " + f.value, new Runnable() { public void run() { facts.remove(f); fill(); } }));
            col.addView(row, at(8));
        }
        if (list.isEmpty()) return;
        TextView c = button("Delete all", "Delete all", new Runnable() { public void run() { facts.clear(); fill(); } });
        LinearLayout.LayoutParams lp = at(16);
        lp.width = -2;
        col.addView(c, lp);
    }

    private TextView button(String s, String spoken, final Runnable go) {
        TextView t = words(s, 14, ink);
        t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        t.setPadding(px(14), 0, px(14), 0);
        t.setMinHeight(px(48)); t.setMinWidth(px(48)); t.setGravity(Gravity.CENTER);
        t.setContentDescription(spoken);
        Look.states(t, ink, 14 * d, d);
        t.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { go.run(); } });
        return t;
    }

    private TextView words(String s, float size, int color) {
        TextView t = new TextView(this);
        t.setText(s); t.setTextSize(size); t.setTextColor(color);
        return t;
    }

    private GradientDrawable shape() { GradientDrawable g = new GradientDrawable(); g.setColor(card); g.setCornerRadius(14 * d); return g; }
    private LinearLayout.LayoutParams at(int top) { LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2); lp.topMargin = px(top); return lp; }
    private int px(float v) { return (int) (v * d + .5f); }
}
