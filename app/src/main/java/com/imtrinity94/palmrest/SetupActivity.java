package com.imtrinity94.palmrest;

import android.app.Activity;
import android.content.Intent;
import android.content.res.Configuration;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.InputMethodInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

/** Three setup steps, a box to try it in, and the settings. */
public final class SetupActivity extends Activity {
    static final String SETTINGS = "settings"; // open at the settings, past the setup steps
    private Prefs prefs;
    private static final int BOX = 1; // Android keeps the text of a view that has an id
    private ScrollView page, side;    // side: the settings beside the setup, when the window is wide enough
    private ScrollView last;          // the one that moved last
    private View settings;
    private LinearLayout col, left, right;
    private EditText box;
    private float d;
    private int ink, dim, card;
    private final TextView[] state = new TextView[3];

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        prefs = new Prefs(this);
        d = getResources().getDisplayMetrics().density;
        boolean night = (getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
        ink = night ? 0xFFF5F5F5 : 0xFF111113; dim = night ? 0xFF9A9AA0 : 0xFF5F6168; card = night ? 0xFF161618 : 0xFFF1F2F5;
        int bg = night ? 0xFF000000 : 0xFFFFFFFF;

        LinearLayout both = new LinearLayout(this);
        both.setBackgroundColor(bg);
        both.setFitsSystemWindows(true);   // from Android 15 the page reaches under the system bars
        getWindow().setStatusBarColor(bg);
        getWindow().setNavigationBarColor(bg);
        if (!night) both.setSystemUiVisibility(0x2010); // dark icons in the status and navigation bars
        int w = getResources().getConfiguration().screenWidthDp;
        boolean two = w >= 700;            // an unfolded phone or a tablet, not half of a split screen
        int edge = px(two ? Math.max(24, (w - 1160) / 2f) : Math.max(20, (w - 560) / 2f));
        page = new ScrollView(this);
        left = right = pane(page, edge, two ? px(16) : edge);
        both.addView(page, new LinearLayout.LayoutParams(0, -1, 1));
        if (two) {
            side = new ScrollView(this);
            right = pane(side, px(16), edge);
            right.setPadding(px(16), px(9), edge, px(48)); // puts Settings level with the title
            both.addView(side, new LinearLayout.LayoutParams(0, -1, 1));
        }
        last = page;
        setContentView(both);
        col = left;

        text("Palmrest", 30, ink, true);
        text("A keyboard with a trackpad beside the keys.", 16, dim, false);

        heading("Set up");
        step(0, "1. Turn on the keyboard", "Switch on Palmrest in the list. Android shows its usual warning for any keyboard. This one has no internet access.", new Runnable() {
            public void run() { open(new Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)); }
        });
        step(1, "2. Choose it", "Pick Palmrest as the keyboard to use.", new Runnable() {
            public void run() { ((InputMethodManager) getSystemService(INPUT_METHOD_SERVICE)).showInputMethodPicker(); }
        });
        step(2, "3. Turn on the pointer", "Needed for the trackpad. It can touch the screen for you, but cannot read it. First you see what it does, then Android's Accessibility settings open: choose Palmrest pointer there.", new Runnable() {
            public void run() {
                open(prefs.agreed() ? new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS) : new Intent(SetupActivity.this, ConsentActivity.class));
            }
        });
        if (!fromPlay()) step(-1, "Is Palmrest pointer grey in step 3?", "Tap the grey name once anyway, so Android shows its message. Only then come back and tap here, open the three dots at the top right, and choose Allow restricted settings. Then do step 3 again.", new Runnable() {
            public void run() { open(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName()))); }
        });

        heading("Try it");
        EditText e = new EditText(this);
        box = e;
        e.setId(BOX);
        e.setHint("Type here, then slide a finger on the pad");
        e.setTextColor(ink); e.setHintTextColor(dim);
        e.setMinLines(2);
        e.setInputType(0x1 | 0x4000 | 0x20000); // text, capitals at sentence starts, several lines
        e.setBackground(shape()); e.setPadding(px(16), px(14), px(16), px(14));
        col.addView(e, wide(0));

        heading("On the pad");
        text("One finger moves the pointer. A tap clicks.\n"
                + "Two fingers flicked up or down scroll, once you let go. A two-finger tap is a long press.\n"
                + "One finger on the strip at the right edge of the pad scrolls too, once you let go.\n"
                + "Keep Click pressed and move to swipe or drag. Keep Hold pressed and move to select text or move an icon.\n"
                + "Drag the small bar at the top of the pad to the left, middle or right. Drag the bar between pad and keys to resize.\n"
                + "On the cover screen, the trackpad key swaps the keys for the pad.\n"
                + "The key with a trackpad on it leaves just the small pad. On the cover screen, hold it for that. Drag it anywhere by the bar at its top. Its Keys button brings the keyboard back.\n"
                + "Drag the arrow in the corner of the small pad to resize it. Make it small enough and only Back and Keys are left. Tap the arrow to switch between the two.\n"
                + "If a click closes the keyboard, the small pad stays too. If you were using the small pad before the keyboard opened, it comes back when the keyboard closes.\n"
                + "On the emoji page, scroll or tap a category. Hold a hand or person for skin tones.\n"
                + "The clipboard key shows what you copied. Tap to paste, hold to remove.\n"
                + "The pointer can press the keyboard's own keys too. The key under it lights up.\n"
                + "The gear key opens these settings.\nTap Shift twice to keep capitals on.\n"
                + "Hold the gear key to turn terminal mode on or off for the app you are in. It adds Esc, Tab, Ctrl, Alt and more. There, tap Ctrl, Alt or Shift for one key, or twice to keep it on. Tap Win twice for the Windows key by itself.\n"
                + "Slide from the space bar to move the cursor left, right, up or down. The keyboard goes dark while you do, and your finger can go anywhere on it.\n"
                + "Hold the emoji key to change keyboards. In terminal mode and on the number pad, hold the hide key (the down arrow) instead.", 15, ink, false);

        col = right;
        settings = heading("Settings");
        step(-1, "Terminal mode", "Choose the apps that get a PC keyboard with Ctrl, Alt, F1 to F12 and symbols in their usual places, such as a terminal or remote desktop.", new Runnable() {
            public void run() { open(new Intent(SetupActivity.this, TermAppsActivity.class)); }
        });
        text("Pointer speed", 16, ink, false);
        SeekBar s = new SeekBar(this);
        s.setMax(100); s.setProgress(prefs.speed());
        s.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar x, int v, boolean user) { if (user) prefs.set(Prefs.SPEED, v); }
            public void onStartTrackingTouch(SeekBar x) { }
            public void onStopTrackingTouch(SeekBar x) { }
        });
        col.addView(s, new LinearLayout.LayoutParams(-1, px(48)));
        String[] sizes = {"Extra short", "Short", "Normal", "Tall", "Extra tall"};
        int[] stored = {3, 0, 1, 2, 4};
        choice("Keyboard height: cover screen or ordinary phone", Prefs.HEIGHT, prefs.height(false), sizes, stored);
        choice("Keyboard height: unfolded screen", Prefs.HEIGHT_WIDE, prefs.height(true), sizes, stored);
        text("Also used when an ordinary phone is held sideways.", 13, dim, false);
        text(SplitActivity.WORKS ? "Float or split the screen" : "Float", 16, ink, false);
        text("The key with two windows, next to the gear key, " + (SplitActivity.WORKS
                ? "moves the keyboard. Float makes it a small window you can drag, resize and see through. Split screen gives it its own half, so the app beside it gets smaller and nothing is covered."
                : "makes the keyboard a small window you can drag, resize and see through."), 13, dim, false);
        choice("Theme", Prefs.THEME, prefs.theme(), new String[]{"Auto", "Light", "Dark", "AMOLED dark", "Graphite"}, new int[]{0, 2, 4, 1, 3});
        text("Auto follows your phone: Light by day, Dark at night.", 13, dim, false);
        choice("Font on the keys", Prefs.FONT, prefs.font(), Fonts.NAMES);
        choice("Trackpad when unfolded", Prefs.POS, prefs.padPos(), new String[]{"Left", "Middle", "Right"});
        text("Middle splits the keys for your two thumbs.", 13, dim, false);
        now(toggle("Suggest words while I type", Prefs.SUGGEST, prefs.suggest()), Prefs.SUGGEST);
        text("Shows up to three English words in place of the arrows while you type a word. Unfolded, they need the strip below the keys switched off. Nothing changes unless you tap one.", 13, dim, false);
        now(toggle("Show emoji for the word I type", Prefs.EMOJI_WORD, prefs.emojiWord()), Prefs.EMOJI_WORD);
        text("They appear in place of the tools, or beside the suggested words, until your next word. Tap one to put it after the word. English words only, and nothing you type is remembered.", 13, dim, false);
        now(toggle("Swipe to type", Prefs.GLIDE, prefs.glide()), Prefs.GLIDE);
        text("Slide a finger from letter to letter and lift it to write an English word. Backspace right after removes the word.", 13, dim, false);
        text("Both use a word list inside the app and do not remember what you type.", 13, dim, false);
        now(toggle("Remember and suggest my details", Prefs.DETAILS, prefs.details()), Prefs.DETAILS);
        text("Names, email addresses and phone numbers you type into boxes for them, offered from the second time on. Never passwords, codes, messages or private browsing. They stay on this phone.", 13, dim, false);
        step(-1, "My details", "See what Palmrest remembers, and delete any of it.", new Runnable() {
            public void run() { open(new Intent(SetupActivity.this, DetailsActivity.class)); }
        });
        toggle("Use the strip below the keys", Prefs.LOW, prefs.low());
        toggle("Show the pressed letter bigger", Prefs.POPUP, prefs.popup());
        text("It pops up above your finger. It stays off in password boxes.", 13, dim, false);
        toggle("Vibrate on key press", Prefs.HAPTIC, prefs.haptic());
        toggle("Sound on key press", Prefs.SOUND, prefs.sound());
        text("A low, soft thump. It follows the phone's system volume and stays quiet on silent and vibrate.", 13, dim, false);
        toggle("Keep the pad open when a click closes the keyboard", Prefs.KEEP, prefs.keepPad());
        Switch fb = toggle("Floating button", Prefs.BUTTON, prefs.button());
        fb.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            public void onCheckedChanged(CompoundButton b, boolean v) {
                prefs.set(Prefs.BUTTON, v);
                if (PointerService.instance != null) PointerService.instance.updateButton();
            }
        });
        text("Drag it to either side of the screen. It hides while the keyboard or pad is open.", 13, dim, false);
        choice("A tap on the floating button opens", Prefs.OPENS, prefs.opens(), new String[]{"Trackpad", "Keyboard and trackpad"});
        text("Holding the button opens the other one.", 13, dim, false);
        toggle("Keep a list of what I copy", Prefs.CLIPS, prefs.clips());
        if (ClipStore.canAskForPhotos(this)) {
            shots = toggle("Offer new screenshots to paste", Prefs.SHOTS, prefs.shots() && ClipStore.mayReadPhotos(this));
            shots.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
                public void onCheckedChanged(CompoundButton b, boolean v) {
                    prefs.set(Prefs.SHOTS, v);
                    if (v && !ClipStore.mayReadPhotos(SetupActivity.this)) requestPermissions(ClipStore.photoPermissions(), 1);
                }
            });
            text("Needs Allow all for photos. It only looks for a screenshot from the last 3 minutes, when the keyboard opens.", 13, dim, false);
        }
        step(-1, "Privacy policy", "Palmrest collects nothing. This opens the full text in your browser.", new Runnable() {
            public void run() { open(new Intent(Intent.ACTION_VIEW, Uri.parse("https://palmrest-keyboard.vercel.app/privacy"))); }
        });
        String v = "";
        try { v = getPackageManager().getPackageInfo(getPackageName(), 0).versionName; } catch (Exception ignored) { }
        TextView t = text("Version " + v, 13, dim, false);
        t.setPadding(0, px(24), 0, 0);
        if (b == null) jump(getIntent());
        else if (side != null && b.containsKey("side")) { back(b.getFloatArray("page")); back(b.getFloatArray("side")); }
        else back(b.getFloatArray("last"));
    }

    private LinearLayout pane(final ScrollView sv, int from, int to) {
        sv.setOnScrollChangeListener(new View.OnScrollChangeListener() {
            public void onScrollChange(View v, int x, int y, int oldX, int oldY) { last = sv; }
        });
        sv.setFillViewport(true);
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setPadding(from, px(28), to, px(48));
        sv.addView(c);
        return c;
    }

    @Override protected void onSaveInstanceState(Bundle b) {
        super.onSaveInstanceState(b);
        // One page or two hold different things, so remember what was at the top, not how far down it was.
        b.putFloatArray("page", spot(page));
        if (side != null) b.putFloatArray("side", spot(side));
        b.putFloatArray("last", spot(last));
    }

    /** What is at the top of the page: which pane it belongs to, its place in there, and how much of it is past the edge. */
    private float[] spot(ScrollView sv) {
        LinearLayout c = (LinearLayout) sv.getChildAt(0);
        int first = c.indexOfChild(settings), y = sv.getScrollY();
        for (int i = 0; i < c.getChildCount(); i++) {
            View v = c.getChildAt(i);
            if (v.getBottom() <= y) continue;
            boolean set = first >= 0 && i >= first;
            return new float[]{set ? 1 : 0, set ? i - first : i, y < v.getTop() ? 0 : (y - v.getTop()) / (float) Math.max(1, v.getHeight()), y == 0 ? 1 : 0};
        }
        return null;
    }

    private void back(final float[] at) {
        if (at == null || at[3] == 1) return;
        page.post(new Runnable() { public void run() {
            LinearLayout c = at[0] == 1 ? right : left;
            View v = c.getChildAt((at[0] == 1 ? c.indexOfChild(settings) : 0) + (int) at[1]);
            // Unfolding can move what you were reading to the other pane.
            if (v != null) ((ScrollView) c.getParent()).scrollTo(0, v.getTop() + (int) (at[2] * v.getHeight()));
        } });
    }

    @Override public boolean onKeyDown(int code, KeyEvent e) {
        if (code != KeyEvent.KEYCODE_ESCAPE) return super.onKeyDown(code, e);
        if (box.hasFocus()) { box.clearFocus(); ((InputMethodManager) getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(box.getWindowToken(), 0); }
        return true;
    }

    @Override protected void onNewIntent(Intent i) { super.onNewIntent(i); setIntent(i); jump(i); }

    private void jump(Intent i) {
        if (i == null || !i.getBooleanExtra(SETTINGS, false)) return;
        final ScrollView sv = side == null ? page : side;
        sv.post(new Runnable() { public void run() { sv.scrollTo(0, settings.getTop() - px(16)); } });
    }

    /** Android only greys out the pointer for apps that did not come from a store. */
    private boolean fromPlay() { return "com.android.vending".equals(getPackageManager().getInstallerPackageName(getPackageName())); }

    private Switch shots;

    @Override public void onRequestPermissionsResult(int code, String[] names, int[] got) {
        if (ClipStore.mayReadPhotos(this)) return;
        shots.setChecked(false);
        Toast.makeText(this, "Screenshots need Allow all for photos", Toast.LENGTH_LONG).show();
    }

    @Override protected void onResume() { super.onResume(); check(); }

    @Override public void onWindowFocusChanged(boolean f) { super.onWindowFocusChanged(f); if (f) check(); }

    private void check() {
        boolean on = false;
        for (InputMethodInfo i : ((InputMethodManager) getSystemService(INPUT_METHOD_SERVICE)).getEnabledInputMethodList())
            if (i.getPackageName().equals(getPackageName())) on = true;
        String now = Settings.Secure.getString(getContentResolver(), Settings.Secure.DEFAULT_INPUT_METHOD);
        mark(0, on);
        mark(1, now != null && now.startsWith(getPackageName() + "/"));
        mark(2, PointerService.instance != null);
    }

    private void mark(int i, boolean done) {
        state[i].setText(done ? "Done" : "Open");
        state[i].setTextColor(done ? dim : ink);
    }

    private void open(Intent i) { try { startActivity(i); } catch (RuntimeException ignored) { } }

    private int px(float v) { return (int) (v * d + .5f); }

    private GradientDrawable shape() {
        GradientDrawable g = new GradientDrawable();
        g.setColor(card); g.setCornerRadius(14 * d);
        return g;
    }

    private LinearLayout.LayoutParams wide(int top) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = px(top);
        return lp;
    }

    private TextView make(String s, float size, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s); t.setTextSize(size); t.setTextColor(color); t.setLineSpacing(3 * d, 1);
        if (bold) t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        return t;
    }

    private TextView text(String s, float size, int color, boolean bold) {
        TextView t = make(s, size, color, bold);
        col.addView(t, wide(4));
        return t;
    }

    private View heading(String s) { View h = make(s, 18, ink, true); col.addView(h, wide(30)); View gap = new View(this); col.addView(gap, new LinearLayout.LayoutParams(-1, px(8))); return h; }

    private void step(int i, String title, String body, final Runnable go) {
        LinearLayout row = new LinearLayout(this);
        row.setBackground(shape());
        row.setPadding(px(16), px(14), px(16), px(14));
        LinearLayout words = new LinearLayout(this);
        words.setOrientation(LinearLayout.VERTICAL);
        words.addView(make(title, 16, ink, true));
        words.addView(make(body, 14, dim, false));
        row.addView(words, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        TextView st = make("Open", 14, ink, true);
        st.setPadding(px(14), 0, 0, 0);
        row.addView(st);
        if (i >= 0) state[i] = st;
        Look.states(row, ink, 14 * d, d);
        row.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { go.run(); } });
        col.addView(row, wide(8));
    }

    private Switch toggle(String label, final String key, boolean on) {
        Switch s = new Switch(this);
        s.setText(label); s.setTextSize(16); s.setTextColor(ink); s.setChecked(on);
        s.setPadding(0, px(12), 0, px(12));
        s.setMinHeight(px(48));
        Look.states(s, ink, 8 * d, d);
        s.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            public void onCheckedChanged(CompoundButton b, boolean v) { prefs.set(key, v); }
        });
        col.addView(s, wide(4));
        return s;
    }

    /** This one shows at once if the keyboard is open. */
    private void now(Switch s, final String key) {
        s.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            public void onCheckedChanged(CompoundButton b, boolean v) { prefs.set(key, v); PalmrestIme.restyle(); }
        });
    }

    private void choice(String label, String key, int now, String[] names) {
        int[] same = new int[names.length];
        for (int i = 0; i < same.length; i++) same[i] = i;
        choice(label, key, now, names, same);
    }

    /** values: what is stored for each name, so names can be reordered without changing anyone's choice. */
    private void choice(String label, final String key, int now, String[] names, final int[] values) {
        TextView l = text(label, 16, ink, false);
        l.setPadding(0, px(12), 0, 0);
        LinearLayout row = new LinearLayout(this);
        final TextView[] all = new TextView[names.length];
        for (int i = 0; i < names.length; i++) {
            final int n = i;
            if (i > 0 && i % 3 == 0) { col.addView(row, wide(8)); row = new LinearLayout(this); } // three to a line fits the cover screen
            TextView t = make(names[i], 14, ink, true);
            if (key.equals(Prefs.FONT)) t.setTypeface(Fonts.get(this, i, true));
            t.setPadding(px(14), px(10), px(14), px(10));
            t.setMinHeight(px(48)); t.setMinWidth(px(48)); t.setGravity(Gravity.CENTER);
            Look.states(t, ink, 14 * d, d);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
            lp.rightMargin = px(8);
            row.addView(t, lp);
            all[i] = t;
            t.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { 
                prefs.set(key, values[n]);
                pick(all, n);
                PalmrestIme.restyle();
                if (PointerService.instance != null) PointerService.instance.restyle();
            } });
        }
        int at = 0;
        for (int i = 0; i < values.length; i++) if (values[i] == now) at = i;
        pick(all, at);
        col.addView(row, wide(8));
    }

    private void pick(TextView[] all, int n) {
        for (int i = 0; i < all.length; i++) {
            GradientDrawable g = shape();
            if (i == n) g.setColor(ink);
            all[i].setBackground(g);
            all[i].setTextColor(i == n ? (card == 0xFF161618 ? 0xFF000000 : 0xFFFFFFFF) : ink);
        }
    }
}
