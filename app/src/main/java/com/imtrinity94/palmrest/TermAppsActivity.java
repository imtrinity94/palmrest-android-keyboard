package com.imtrinity94.palmrest;

import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.content.res.Configuration;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.BaseAdapter;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** The list of apps, to choose which ones get terminal mode. Ones you picked and known terminals come first. */
public final class TermAppsActivity extends Activity {
    /** Terminal and remote desktop apps. Only put at the top of the list, never switched on by themselves. */
    private static final Set<String> KNOWN = new HashSet<String>(Arrays.asList(
            "com.termux", "com.android.virtualization.terminal", "com.server.auditor.ssh.client", "org.connectbot", "com.sonelli.juicessh",
            "com.microsoft.rdc.androidx", "com.microsoft.rdc.androidx.beta", "com.google.chromeremotedesktop", "com.realvnc.viewer.android",
            "com.anydesk.anydeskandroid", "com.teamviewer.teamviewer.market.mobile", "com.iiordanov.bVNC", "com.iiordanov.freebVNC",
            "com.iiordanov.aRDP", "com.iiordanov.freeaRDP"));

    private static final class App { String pkg, name; ResolveInfo info; Drawable icon; boolean first; }

    private final List<App> all = new ArrayList<App>(), shown = new ArrayList<App>();
    private Prefs prefs;
    private Set<String> on;
    private float d;
    private int ink, dim, card;
    private String find = "";
    private BaseAdapter list;
    private TextView note;
    private EditText box;
    private ListView rows;
    private String at;      // the app at the top of the list, before the screen changed
    private int past;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        prefs = new Prefs(this);
        on = prefs.termApps();
        d = getResources().getDisplayMetrics().density;
        boolean night = (getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
        ink = night ? 0xFFF5F5F5 : 0xFF111113; dim = night ? 0xFF9A9AA0 : 0xFF5F6168; card = night ? 0xFF161618 : 0xFFF1F2F5;
        int bg = night ? 0xFF000000 : 0xFFFFFFFF;
        getWindow().setStatusBarColor(bg);
        getWindow().setNavigationBarColor(bg);

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setBackgroundColor(bg);
        col.setFitsSystemWindows(true);
        if (!night) col.setSystemUiVisibility(0x2010); // dark icons in the status and navigation bars
        int side = (int) Math.max(20 * d, (getResources().getDisplayMetrics().widthPixels - 560 * d) / 2);
        col.addView(words("Terminal mode", 26, ink), at(side, 24, 0));
        note = words("Loading your apps", 15, dim);
        col.addView(note, at(side, 6, 0));
        EditText e = new EditText(this);
        box = e;
        e.setId(1);             // Android keeps the text of a view that has an id
        e.setMinHeight(px(48));
        e.setHint("Find an app");
        e.setSingleLine(true);
        e.setTextColor(ink); e.setHintTextColor(dim); e.setBackgroundColor(card);
        e.setPadding(px(16), px(12), px(16), px(12));
        e.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int n, int m) { }
            public void onTextChanged(CharSequence s, int a, int n, int m) { }
            public void afterTextChanged(Editable s) { find = s.toString().trim().toLowerCase(Locale.getDefault()); filter(); }
        });
        col.addView(e, at(side, 14, 8));
        ListView v = new ListView(this);
        rows = v;
        v.setDivider(null);
        v.setFastScrollEnabled(true);
        v.setPadding(side, 0, side, 0);
        v.setScrollBarStyle(View.SCROLLBARS_OUTSIDE_OVERLAY);
        list = new Rows();
        v.setAdapter(list);
        v.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            public void onItemClick(AdapterView<?> p, View row, int i, long id) {
                App a = shown.get(i);
                boolean now = !on.contains(a.pkg);
                if (now) on.add(a.pkg); else on.remove(a.pkg);
                prefs.term(a.pkg, now);
                list.notifyDataSetChanged();
                PalmrestIme.restyle();
            }
        });
        col.addView(v, new LinearLayout.LayoutParams(-1, 0, 1));
        setContentView(col);
        col.setFocusableInTouchMode(true);
        col.requestFocus();                 // do not open the keyboard straight away
        if (b != null) { at = b.getString("at"); past = b.getInt("past"); }
        load();
    }

    @Override protected void onSaveInstanceState(Bundle b) {
        super.onSaveInstanceState(b);
        int i = rows.getFirstVisiblePosition();
        if (i < shown.size() && rows.getChildCount() > 0) { at = shown.get(i).pkg; past = rows.getChildAt(0).getTop(); }
        b.putString("at", at); b.putInt("past", past);
    }

    /** Esc first clears the search, then closes the page. */
    @Override public boolean onKeyDown(int code, KeyEvent e) {
        if (code != KeyEvent.KEYCODE_ESCAPE) return super.onKeyDown(code, e);
        if (box.length() > 0) box.setText(""); else finish();
        return true;
    }

    @Override protected void onResume() {
        super.onResume();
        on = prefs.termApps();              // the key on the keyboard may have changed it
        list.notifyDataSetChanged();
    }

    /** Names and icons take a moment to read, so that happens in the background. */
    private void load() {
        new Thread() { public void run() {
            final PackageManager pm = getPackageManager();
            final List<App> got = new ArrayList<App>();
            Set<String> seen = new HashSet<String>();
            for (ResolveInfo r : pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)) {
                App a = new App();
                a.pkg = r.activityInfo.packageName;
                if (a.pkg.equals(getPackageName()) || !seen.add(a.pkg)) continue;
                a.name = String.valueOf(r.activityInfo.applicationInfo.loadLabel(pm));
                a.info = r;
                a.first = on.contains(a.pkg) || KNOWN.contains(a.pkg);
                got.add(a);
            }
            Collections.sort(got, new Comparator<App>() { public int compare(App x, App y) {
                return x.first != y.first ? (x.first ? -1 : 1) : x.name.compareToIgnoreCase(y.name);
            } });
            runOnUiThread(new Runnable() { public void run() {
                all.clear(); all.addAll(got);
                note.setText("Tick the apps that should get the PC keyboard. Everywhere else Palmrest stays as it is.");
                filter();
                for (int i = 0; at != null && i < shown.size(); i++) if (shown.get(i).pkg.equals(at)) { rows.setSelectionFromTop(i, past); break; }
                at = null;
            } });
        } }.start();
    }

    private void filter() {
        shown.clear();
        for (App a : all) if (find.isEmpty() || a.name.toLowerCase(Locale.getDefault()).contains(find)) shown.add(a);
        list.notifyDataSetChanged();
    }

    private final class Rows extends BaseAdapter {
        @Override public int getCount() { return shown.size(); }
        @Override public Object getItem(int i) { return shown.get(i); }
        @Override public long getItemId(int i) { return i; }
        @Override public View getView(int i, View old, ViewGroup parent) {
            LinearLayout row = (LinearLayout) old;
            if (row == null) {
                row = new LinearLayout(TermAppsActivity.this);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setPadding(0, px(9), 0, px(9));
                Look.states(row, ink, 14 * d, d); Look.hover(row);
                row.addView(new ImageView(TermAppsActivity.this), new LinearLayout.LayoutParams(px(38), px(38)));
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1);
                lp.leftMargin = px(14);
                row.addView(words("", 16, ink), lp);
                CheckBox c = new CheckBox(TermAppsActivity.this);
                c.setClickable(false); c.setFocusable(false);   // the whole row is the button
                row.addView(c);
            }
            App a = shown.get(i);
            if (a.icon == null) a.icon = a.info.loadIcon(getPackageManager());
            ((ImageView) row.getChildAt(0)).setImageDrawable(a.icon);
            ((TextView) row.getChildAt(1)).setText(a.name);
            ((CheckBox) row.getChildAt(2)).setChecked(on.contains(a.pkg));
            return row;
        }
    }

    private int px(float v) { return (int) (v * d + .5f); }

    private TextView words(String s, float size, int color) {
        TextView t = new TextView(this);
        t.setText(s); t.setTextSize(size); t.setTextColor(color);
        return t;
    }

    private LinearLayout.LayoutParams at(int side, int top, int bottom) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.setMargins(side, px(top), side, px(bottom));
        return lp;
    }
}
