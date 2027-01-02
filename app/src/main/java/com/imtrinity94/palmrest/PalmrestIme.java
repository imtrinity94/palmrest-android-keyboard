package com.imtrinity94.palmrest;

import android.content.ClipData;
import android.content.ClipDescription;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.graphics.Point;
import android.inputmethodservice.InputMethodService;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.Looper;
import android.os.SystemClock;
import android.provider.Settings;
import android.text.InputType;
import android.text.TextUtils;
import android.view.KeyCharacterMap;
import android.view.InputDevice;
import android.view.KeyEvent;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputConnection;
import android.view.inputmethod.InputMethodInfo;
import android.view.inputmethod.InputMethodManager;
import android.view.inputmethod.InputMethodSubtype;
import android.widget.Toast;

import android.widget.FrameLayout;
import android.widget.LinearLayout;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/** The keyboard itself. */
public final class PalmrestIme extends InputMethodService {
    private static PalmrestIme live;

    private BoardView board;          // the one being typed on
    private BoardView mine;           // the one in the keyboard's own window
    private FloatRoom room;           // holds it, at the bottom or floating
    private SideActivity side;        // the other half of a split screen has the keys, and our own window stays away
    private Prefs prefs;
    private int shift, ctrl, alt, win;  // 0 off, 1 next key only, 2 locked
    private boolean term;             // the app you are typing in has terminal mode
    private boolean capsOnly;         // locked with Caps, which on a PC layout leaves the symbols alone
    private boolean shiftByHand, padOpen;
    private long shiftAt, ctrlAt, altAt, spaceAt;
    private int type;
    private ClipStore store;

    static void refresh() { if (live != null) live.redraw(); }

    /** A setting changed. Shows it at once if the keyboard is open. */
    static void restyle() {
        if (live == null || live.board == null) return;
        live.findMode();
        live.style();
        live.board.requestLayout();
    }

    /** Terminal mode follows the app that has the text box. */
    private void findMode() {
        EditorInfo e = getCurrentInputEditorInfo();
        term = e != null && e.packageName != null && prefs.termApps().contains(e.packageName);
        board.setTerm(term);
        if (!term) alt = win = 0;
        findTyping();
        findFact();
    }

    // ---- the user's own details, such as an email address ----

    private Facts facts;                // only while it is switched on
    private int fact;                   // what this box asks for, 0 for anything else
    private boolean learns, typedHere, hushed;
    private String draft = "";          // what is in the box now
    private List<String> own = new ArrayList<String>();

    private void findFact() {
        EditorInfo e = getCurrentInputEditorInfo();
        if (!prefs.details()) { facts = null; fact = 0; }
        else {
            if (facts == null) facts = new Facts(this); else facts.load();
            fact = term || password(type) ? 0 : Facts.kind(e, type);
            learns = e != null && (e.imeOptions & 0x1000000) == 0;       // private browsing asks keyboards not to learn
        }
        showFacts();
    }

    private void showFacts() {
        if (board == null) return;
        own = new ArrayList<String>();
        InputConnection ic = fact == 0 ? null : getCurrentInputConnection();
        if (ic != null) {
            CharSequence b = ic.getTextBeforeCursor(100, 0), a = ic.getTextAfterCursor(100, 0);
            if (b != null) {
                draft = b.toString() + (a == null ? "" : a);
                if (!hushed && TextUtils.isEmpty(a)) own = facts.find(fact, draft, board.lay.wide ? 3 : 2);
            }
        }
        board.setFacts(fact, own, !hushed && draft.length() > 0);
    }

    /** Leaving the box: what was typed by hand counts as used once. */
    private void keepFact() {
        if (fact != 0 && facts != null && typedHere && learns) facts.used(fact, draft);
        typedHere = false;
    }

    private void pickFact(int n) {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null || n >= own.size()) return;
        String s = own.get(n);
        ic.beginBatchEdit();
        ic.deleteSurroundingText(draft.length(), 0);
        ic.commitText(s, 1);
        ic.endBatchEdit();
        if (learns) facts.used(fact, s);
        typedHere = false;
        if (board.lay.page == BoardLayout.NUMS) hushed = true;       // done, so the number pad gets its room back
    }

    @Override public void onFinishInput() { keepFact(); fact = 0; clearInline(); super.onFinishInput(); }

    // ---- what the phone's autofill offers, such as a one-time code ----

    private List<android.view.inputmethod.InlineSuggestion> inline;

    /** Android asks this from version 11 on. */
    public android.view.inputmethod.InlineSuggestionsRequest onCreateInlineSuggestionsRequest(Bundle b) { return Inline.request(this, colors(this, prefs)); }

    public boolean onInlineSuggestionsResponse(android.view.inputmethod.InlineSuggestionsResponse r) {
        inline = r.getInlineSuggestions();
        showInline();
        return true;
    }

    private FrameLayout above;      // the row above the keys, part of the keyboard

    private void showInline() {
        if (above == null) return;
        above.removeAllViews();
        boolean any = inline != null && !inline.isEmpty();
        if (any) {
            BoardView.Colors c = colors(this, prefs);
            above.setBackgroundColor(c.bg);
            above.addView(Inline.row(this, inline, c));
            BoardLayout l = board == null ? null : board.lay;       // over the keys, not over the trackpad
            boolean part = l != null && board.getWidth() > 0 && l.wide && !l.split && l.keysR > l.keysL;
            above.setPadding(part ? (int) l.keysL : 0, 0, part ? (int) (board.getWidth() - l.keysR) : 0, 0);
        }
        above.setVisibility(any ? View.VISIBLE : View.GONE);
    }

    private void clearInline() { if (inline != null) { inline = null; showInline(); } }

    // ---- suggested words and swipe typing ----

    private Words words;                // the word list, only in memory while one of the two is switched on
    private HandlerThread thinker;
    private Handler think;
    private final Handler main = new Handler(Looper.getMainLooper());
    private boolean loading;            // it is being read
    private volatile int asked;                  // counts the questions, so that late answers are dropped
    private String done;                // the word just swiped or picked; the next one gets a space in front
    private boolean swiped;             // it was swiped, so Backspace removes all of it
    private List<String> others = new ArrayList<String>();   // what else the swipe could have meant
    private List<String> offers = new ArrayList<String>();

    /** A box that hides what is typed. */
    private static boolean password(int type) {
        int cls = type & InputType.TYPE_MASK_CLASS, v = type & InputType.TYPE_MASK_VARIATION;
        return cls == InputType.TYPE_CLASS_TEXT && (v == InputType.TYPE_TEXT_VARIATION_PASSWORD || v == InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD)
                || cls == InputType.TYPE_CLASS_NUMBER && v == InputType.TYPE_NUMBER_VARIATION_PASSWORD;
    }

    /** An ordinary text box, not one for a password or an address. */
    private boolean plainText() {
        int v = type & InputType.TYPE_MASK_VARIATION;
        return !term && (type & InputType.TYPE_MASK_CLASS) == InputType.TYPE_CLASS_TEXT
                && v != InputType.TYPE_TEXT_VARIATION_PASSWORD && v != InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
                && v != InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD && v != InputType.TYPE_TEXT_VARIATION_URI
                && v != InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS && v != InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS;
    }

    private boolean prose() { return plainText() && (type & InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS) == 0; }

    private boolean suggesting() { return prefs.suggest() && prose(); }

    /** Which of the two this text box gets. */
    private void findTyping() {
        boolean slide = prefs.glide() && plainText();
        board.setTyping(slide);
        boolean list = prefs.glide() || prefs.suggest();
        if (!list) words = null;
        if (!list && !prefs.emojiWord()) {
            if (thinker != null) thinker.quit();
            thinker = null; think = null; loading = false;
            return;
        }
        if (think == null) {
            thinker = new HandlerThread("words");
            thinker.start();
            think = new Handler(thinker.getLooper());
        }
        if (!list || words != null || loading) return;
        loading = true;
        think.post(new Runnable() { public void run() {
            Words w = null;
            try { w = new Words(getAssets().open("words.txt")); } catch (IOException ignored) { }
            final Words got = w;
            main.post(new Runnable() { public void run() { loading = false; if (prefs.glide() || prefs.suggest()) { words = got; suggest(); } } });
        } });
    }

    private void offer(List<String> w) { offer(w, "", new ArrayList<String>()); }

    private void offer(List<String> w, String typed, List<String> emoji) {
        offers = w;
        if (board != null) { board.setNear(typed, emoji); board.setWords(w); }
    }

    private static List<String> beside(String word, int max) {
        EmojiFind f = Emoji.find;
        return f == null ? new ArrayList<String>() : f.beside(word, max);
    }

    /** The word just finished with a space or a full stop, or nothing. */
    private static String finished(CharSequence b) {
        int e = b.length();
        if (e > 0 && b.charAt(e - 1) == ' ') e--;
        for (int i = 0; i < 3 && e > 0 && ".,!?".indexOf(b.charAt(e - 1)) >= 0; i++) e--;
        return e == b.length() ? "" : Words.unfinished(b.subSequence(0, e));
    }

    /** The emoji page, with emoji for the word before the cursor first. */
    private void openEmoji(BoardView v) {
        InputConnection ic = getCurrentInputConnection();
        CharSequence b = ic == null || !prefs.emojiWord() || !prose() ? null : ic.getTextBeforeCursor(40, 0);
        String w = b == null ? "" : Words.unfinished(b);
        if (b != null && w.isEmpty()) w = finished(b);
        v.openEmoji(w, w.isEmpty() ? new ArrayList<String>() : beside(w, 24));
    }

    /** True while the cursor is still right behind the word that was swiped or picked. */
    private boolean justDone(InputConnection ic) {
        if (done == null || ic == null) return false;
        CharSequence b = ic.getTextBeforeCursor(done.length(), 0);
        if (b != null && done.contentEquals(b)) return true;
        done = null;
        return false;
    }

    private long wordAt;                // when a letter was last typed, swiped or deleted
    private String quiet = "";           // the tools were put back at this word, so it gets nothing more

    /** The tools come back. */
    private void noWords() { asked++; offer(new ArrayList<String>()); }

    /** Looks at the word before the cursor and offers better ones, but only while it is being typed, not when the cursor just moves there. */
    private void suggest() {
        if (board == null) return;
        final int me = ++asked;
        final InputConnection ic = getCurrentInputConnection();
        boolean just = justDone(ic);
        if (!plainText() || SystemClock.uptimeMillis() - wordAt > 1000) { noWords(); return; }
        String cur = just ? done : "";
        boolean typing = false;
        if (!just && ic != null && prose() && TextUtils.isEmpty(ic.getSelectedText(0))) {
            CharSequence b = ic.getTextBeforeCursor(40, 0), a = ic.getTextAfterCursor(1, 0);
            if (b != null && (TextUtils.isEmpty(a) || !Character.isLetterOrDigit(a.charAt(0)))) {
                cur = Words.unfinished(b);
                typing = !cur.isEmpty();
                if (!typing) cur = finished(b);
            }
        }
        if (cur.isEmpty() || !quiet.isEmpty() && (cur.startsWith(quiet) || quiet.startsWith(cur))) { noWords(); return; }
        quiet = "";
        final List<String> ready = just ? others : new ArrayList<String>();
        if (think == null) { offer(ready, cur, new ArrayList<String>()); return; }
        final Words w = typing && suggesting() ? words : null;
        final boolean emoji = prefs.emojiWord() && prose();
        final String now = cur;
        think.post(new Runnable() { public void run() {
            if (me != asked) return;
            final List<String> found = w == null ? ready : w.guess(now, 3), near = emoji ? beside(now, BoardLayout.NEAR_MOST) : new ArrayList<String>();
            main.post(new Runnable() { public void run() { if (me == asked) offer(found, now, near); } });
        } });
    }

    /** A suggested word replaces the one being typed, or the one just swiped. */
    private void pick(int n) {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null || n >= offers.size()) return;
        String w = offers.get(n), old = "";
        if (justDone(ic)) old = done;
        else {
            CharSequence b = ic.getTextBeforeCursor(24, 0);
            if (b != null) old = Words.unfinished(b);
            swiped = false;
        }
        ic.beginBatchEdit();
        ic.deleteSurroundingText(old.length(), 0);
        ic.commitText(w, 1);
        ic.endBatchEdit();
        done = w; others = new ArrayList<String>();
        wordAt = SystemClock.uptimeMillis();
        noWords();                      // the word is finished, and only emoji can still go with it
    }

    private void write(Glide g) {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null || words == null) return;
        List<String> found = g.words(words, 4);
        if (found.isEmpty()) return;
        String like = shift == 2 ? "AA" : shift == 1 ? "A" : "";
        for (int i = 0; i < found.size(); i++) found.set(i, Words.dress(found.get(i), like));
        CharSequence b = ic.getTextBeforeCursor(1, 0);
        boolean gap = !TextUtils.isEmpty(b) && !Character.isWhitespace(b.charAt(0)) && "([{\"'/-@#_\u201C\u2018".indexOf(b.charAt(0)) < 0;
        done = found.remove(0);
        others = found;
        swiped = true; quiet = "";
        ic.commitText(gap ? " " + done : done, 1);
        afterKey();
    }

    private void toggleTerm(BoardView v) {
        EditorInfo e = getCurrentInputEditorInfo();
        if (e == null || e.packageName == null) return;
        prefs.term(e.packageName, !term);
        shift = ctrl = alt = win = 0; shiftByHand = capsOnly = false;
        if (board != null) findMode();
        if (v != board) v.setTerm(term);
        CharSequence name = e.packageName;
        try { name = getPackageManager().getApplicationLabel(getPackageManager().getApplicationInfo(e.packageName, 0)); } catch (Exception ignored) { }
        Toast.makeText(this, "Terminal mode is " + (term ? "on" : "off") + " for " + name, Toast.LENGTH_SHORT).show();
        autoCaps();
    }

    private void redraw() {
        if (board != null) board.invalidate();
        if (PointerService.instance != null) PointerService.instance.redrawPanel();
    }

    /** Asks Android to open this keyboard. False if Palmrest is not the keyboard in use. */
    static boolean showSelf() {
        if (live == null) return false;
        try { InputMethodService.class.getMethod("requestShowSelf", int.class).invoke(live, 0); return true; }
        catch (Exception e) { return false; }
    }

    private boolean shown;

    /** Android keeps finger touches in the strip under the keys, so the pointer service catches them for us. */
    static void placeLow() {
        PointerService s = PointerService.instance;
        if (s == null) return;
        BoardView b = live == null ? null : live.board;
        s.catchLow(b != null && live.shown && b.isAttachedToWindow() && b.lay.hasLowRow() ? b : null);
    }

    private final Runnable again = new Runnable() { public void run() { placeLow(); } };

    /** The window can still be moving when the keys are placed, so look once more when it has settled. */
    private void placeAgain() { main.removeCallbacks(again); main.postDelayed(again, 400); }

    static BoardView shownBoard() { return visible() ? live.board : null; }

    /** The keys for the other half of a split screen. From now on everything typed there goes to the app in the first half. */
    static BoardView beside(SideActivity a) {
        if (live == null) return null;
        Host h = live.new Host();
        h.act = a;
        BoardView v = new BoardView(a, h, PadHost.OUT);
        h.view = v;
        v.lay.fixed = true;
        live.side = a;
        live.board = v;
        EditorInfo e = live.getCurrentInputEditorInfo();
        if (e != null) live.begin(e, false); else live.style();
        live.updateInputViewShown();
        live.requestHideSelf(0);
        if (PointerService.instance != null) PointerService.instance.keyboardUp();
        return v;
    }

    static void besideGone() {
        if (live == null || live.side == null) return;
        live.side = null;
        live.board = live.mine;
        EditorInfo e = live.getCurrentInputEditorInfo();
        if (live.board != null && e != null) live.begin(e, false);
        live.updateInputViewShown();
        PointerService s = PointerService.instance;
        if (s != null && !visible()) { if (!s.panelOpen() && !s.padBack()) s.hidePointer(); s.imeShown(false); }
    }

    /** In split screen the keys have their own half. If Android thought its own keyboard was open too, it would dim them. */
    @Override public boolean onShowInputRequested(int flags, boolean configChange) { return side == null && super.onShowInputRequested(flags, configChange); }
    @Override public boolean onEvaluateInputViewShown() { boolean b = super.onEvaluateInputViewShown(); return b && side == null; }

    @Override public void onStartInput(EditorInfo info, boolean restarting) {
        super.onStartInput(info, restarting);
        if (side != null) begin(info, restarting);
    }

    private void splitScreen() {
        EditorInfo e = getCurrentInputEditorInfo();
        if (e == null || e.packageName == null) return;
        if (getPackageManager().getLaunchIntentForPackage(e.packageName) == null) {      // not an app that can be opened again in its half
            Toast.makeText(this, "This app could not share the screen", Toast.LENGTH_SHORT).show();
            return;
        }
        startActivity(new Intent(this, SplitActivity.class).putExtra(SplitActivity.APP, e.packageName)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK | Intent.FLAG_ACTIVITY_NO_ANIMATION));
    }

    private void setFloating(boolean on) {
        if (room == null) return;
        prefs.floats(room.big, on);
        room.set(on);
        style();
        mine.requestLayout();
        mine.relayout();
    }

    static boolean visible() { return live != null && (live.side != null || live.isInputViewShown()); }

    /** A second copy of the keyboard for the pointer service to show when there is no text box. */
    static BoardView floatingBoard(Context c) {
        if (live == null) return null;
        Host h = live.new Host();
        BoardView v = new BoardView(c, h, PadHost.OUT);
        h.view = v;
        v.lay.floating = v.lay.fixed = true;
        v.lay.padOpen = live.padOpen;
        v.lay.term = live.term;
        v.setClips(live.store.items, null);
        v.apply(colors(c, live.prefs), live.prefs);
        return v;
    }

    static BoardView.Colors colors(Context c, Prefs p) {
        boolean night = (c.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
        switch (p.theme()) {
            case 1: return BoardView.Colors.amoled();
            case 2: return BoardView.Colors.light();
            case 3: return BoardView.Colors.graphite();
            case 4: return BoardView.Colors.dark();
            default: return night ? BoardView.Colors.dark() : BoardView.Colors.light();
        }
    }

    @Override public void onCreate() { super.onCreate(); live = this; prefs = new Prefs(this);
        Emoji.load(this, new Runnable() { public void run() { if (board != null) board.buildEmoji(); } });
        store = new ClipStore(this, prefs, new Runnable() { public void run() { clipsChanged(); } });
    }

    /** While you are typing only the list changes. A new picture is offered at once, since it was just taken. */
    private void clipsChanged() {
        if (board == null) return;
        Clip f = store.fresh();
        boolean offer = f != null && (board.lay.strip || f.picture() || f.code());
        board.setClips(store.items, offer ? f : null);
    }

    @Override public void onDestroy() {
        shown = false;
        placeLow();
        SideActivity gone = side;
        side = null;
        if (gone != null) gone.finish();
        live = null; board = mine = null; if (thinker != null) thinker.quit(); if (store != null) store.close();
        // Switched to another keyboard: ours can no longer be on the screen.
        if (PointerService.instance != null) { PointerService.instance.padBack(); PointerService.instance.imeShown(false); }
        super.onDestroy(); }

    @Override public boolean onEvaluateFullscreenMode() { return false; }

    @Override public View onCreateInputView() {
        Host h = new Host();
        mine = new BoardView(this, h, PadHost.OUT);
        h.view = mine;
        if (side == null) board = mine;
        mine.onPlaced(new Runnable() { public void run() { placeLow(); placeAgain(); } });
        LinearLayout all = new LinearLayout(this);
        all.setOrientation(LinearLayout.VERTICAL);
        above = new FrameLayout(this);
        above.setVisibility(View.GONE);
        all.addView(above, new LinearLayout.LayoutParams(-1, -2));
        all.addView(mine, new LinearLayout.LayoutParams(-1, -2));
        room = new FloatRoom(this, prefs, all, new FloatBar.Host() {
            public void tap(int b) {
                if (b == FloatBar.DOCK) setFloating(false);
                else { closing = true; requestHideSelf(0); }
            }
            public void move(int phase, float x, float y) { }
            public void size(int phase, float x, float y) { }
        }, new Runnable() { public void run() { placeLow(); } });
        room.addView(mine.bubble.layer(), new FrameLayout.LayoutParams(-1, -1));
        style();
        showInline();
        return room;
    }

    private final int[] at = new int[2];

    /** The room around the keys belongs to the app: it may draw there, and gets the touches. Under a floating keyboard the app keeps the whole screen. */
    @Override public void onComputeInsets(Insets out) {
        super.onComputeInsets(out);
        if (mine == null || room == null || !isInputViewShown()) return;
        if (room.on) {
            View card = (View) mine.getParent();
            card.getLocationInWindow(at);
            Window w = getWindow() == null ? null : getWindow().getWindow();
            out.contentTopInsets = out.visibleTopInsets = w == null ? at[1] : w.getDecorView().getHeight();
            out.touchableInsets = Insets.TOUCHABLE_INSETS_REGION;
            out.touchableRegion.set(at[0], at[1], at[0] + card.getWidth(), at[1] + card.getHeight());
            return;
        }
        View keys = above != null && above.getVisibility() == View.VISIBLE ? above : mine;
        keys.getLocationInWindow(at);
        out.contentTopInsets = out.visibleTopInsets = at[1];
        out.touchableInsets = Insets.TOUCHABLE_INSETS_VISIBLE;
    }

    private void style() {
        BoardView.Colors c = colors(this, prefs);
        board.apply(c, prefs);
        board.setPadOpen(padOpen);
        if (side != null || mine == null) return;
        boolean floats = room != null && room.on;
        mine.lay.fixed = floats;
        if (room != null) room.colors(c);
        Window w = getWindow() == null ? null : getWindow().getWindow();
        if (w == null) return;
        boolean low = !floats && prefs.low() && PointerService.instance != null && Build.VERSION.SDK_INT >= 30 && gestures();
        try {
            if (Build.VERSION.SDK_INT >= 30) {
                Window.class.getMethod("setDecorFitsSystemWindows", boolean.class).invoke(w, !low && !floats);
                Window.class.getMethod("setNavigationBarContrastEnforced", boolean.class).invoke(w, !low && !floats && Build.VERSION.SDK_INT < 35);
            }
        } catch (Exception e) { low = false; }
        w.setNavigationBarColor(low || floats ? 0 : c.bg);
        mine.keepFoot = !floats && Build.VERSION.SDK_INT >= 35;
        mine.useLowStrip(low);
        View v = w.getDecorView();
        int light = 0x10; // View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
        v.setSystemUiVisibility(!c.lightBar ? v.getSystemUiVisibility() & ~light : v.getSystemUiVisibility() | light);
    }

    /** With swipe gestures the strip under a keyboard is mostly empty. With three buttons it is full. */
    private boolean gestures() {
        int mode = Settings.Secure.getInt(getContentResolver(), "navigation_mode", -1);
        int id = Resources.getSystem().getIdentifier("config_navBarInteractionMode", "integer", "android");
        return mode >= 2 || (id != 0 && getResources().getInteger(id) == 2);
    }

    /** The page a box starts on: the number pad where only numbers fit, but not in terminal mode, which has its own keys. */
    private static int home(BoardView v) {
        return v.lay.numbers == 0 ? BoardLayout.LETTERS : v.lay.term ? BoardLayout.SYMBOLS : BoardLayout.NUMS;
    }

    @Override public void onStartInputView(EditorInfo info, boolean restarting) {
        super.onStartInputView(info, restarting);
        if (side == null) begin(info, restarting);
    }

    /** Gets the keys ready for this text box. */
    private void begin(EditorInfo info, boolean restarting) {
        type = info.inputType;
        // Some boxes, such as names in Google Contacts, say what kind of text they hold but not that it is text.
        if (type != InputType.TYPE_NULL && (type & InputType.TYPE_MASK_CLASS) == 0) type |= InputType.TYPE_CLASS_TEXT;
        if (!restarting) {
            shift = ctrl = alt = win = 0; shiftByHand = capsOnly = false;
            done = null;
            keepFact();
            hushed = false; draft = "";
            findMode();
            int cls = type & InputType.TYPE_MASK_CLASS;
            board.lay.numbers = cls == InputType.TYPE_CLASS_NUMBER ? BoardLayout.NUMBER : cls == InputType.TYPE_CLASS_PHONE ? BoardLayout.PHONE
                    : cls == InputType.TYPE_CLASS_DATETIME ? BoardLayout.DATE : 0;
            board.lay.page = home(board);
        }
        int v = type & InputType.TYPE_MASK_VARIATION;
        boolean text = (type & InputType.TYPE_MASK_CLASS) == InputType.TYPE_CLASS_TEXT;
        board.lay.commaKey = !text ? "," : v == InputType.TYPE_TEXT_VARIATION_URI ? "/" : ",";
        if (!restarting) {
            board.setClips(store.items, store.fresh());
            store.lookForScreenshot();
        }
        board.secret = password(type);
        findTyping();
        style();
        autoCaps();
        suggest();
        if (restarting) showFacts();
        board.requestLayout();
    }

    private boolean closing;    // hidden with our own key, so no pad should stay behind

    @Override public void onWindowShown() {
        super.onWindowShown();
        closing = false;
        if (side != null) return;
        shown = true;
        placeLow();
        placeAgain();
        PointerService s = PointerService.instance;
        if (s != null) s.keyboardUp();
    }

    @Override public void onWindowHidden() {
        super.onWindowHidden();
        shown = false;
        if (side != null) { closing = false; placeLow(); return; }      // the keys only moved to the other half
        keepFact();
        placeLow();
        if (mine != null && mine.lay.modes) { mine.lay.modes = false; mine.relayout(); }
        PointerService s = PointerService.instance;
        boolean all = closing;
        closing = false;
        if (s == null) return;
        if ((all || !s.keysJustAsked()) && s.padBack()) { s.imeShown(false); return; }
        if (all) { s.hidePanel(); s.hidePointer(); return; }
        // The click opened something with no text box. Leave a pad behind, so the mouse is not lost.
        if (s.keysJustAsked()) s.showKeys();
        else if (prefs.keepPad() && s.justTouched()) s.showPanel();
        else if (!s.panelOpen()) s.hidePointer();
        s.imeShown(false);
    }

    @Override public void onUpdateSelection(int os, int oe, int ns, int ne, int cs, int ce) {
        super.onUpdateSelection(os, oe, ns, ne, cs, ce);
        autoCaps();
        suggest();
        if (fact != 0) showFacts();
    }

    private void autoCaps() {
        if (shift == 2 || shiftByHand || board == null) return;
        InputConnection ic = getCurrentInputConnection();
        EditorInfo e = getCurrentInputEditorInfo();
        int caps = ic == null || e == null || term || e.inputType == InputType.TYPE_NULL ? 0 : ic.getCursorCapsMode(e.inputType);
        shift = caps != 0 ? 1 : 0;
        redraw();
    }

    private boolean raw() { return type == InputType.TYPE_NULL; } // terminals want real key presses

    private void press(int code, int meta) {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        long t = SystemClock.uptimeMillis();
        for (int i = 0; i < MODS.length; i++) if ((meta & MODS[i]) != 0) one(ic, t, KeyEvent.ACTION_DOWN, MOD_KEYS[i], meta);
        one(ic, t, KeyEvent.ACTION_DOWN, code, meta);
        one(ic, t, KeyEvent.ACTION_UP, code, meta);
        for (int i = MODS.length - 1; i >= 0; i--) if ((meta & MODS[i]) != 0) one(ic, t, KeyEvent.ACTION_UP, MOD_KEYS[i], 0);
    }

    private static final int[] MODS = {KeyEvent.META_CTRL_ON, KeyEvent.META_ALT_ON, KeyEvent.META_META_ON, KeyEvent.META_SHIFT_ON},
            MOD_KEYS = {KeyEvent.KEYCODE_CTRL_LEFT, KeyEvent.KEYCODE_ALT_LEFT, KeyEvent.KEYCODE_META_LEFT, KeyEvent.KEYCODE_SHIFT_LEFT};

    /** Ctrl, Alt or the Windows key is on, so the next key is a shortcut and not text. */
    private boolean held() { return ctrl > 0 || alt > 0 || win > 0; }

    /** The next key was typed: let go of what was only on for that one. */
    private void letGo() {
        if (ctrl == 1) ctrl = 0;
        if (alt == 1) alt = 0;
        win = 0;
    }

    private void one(InputConnection ic, long t, int action, int code, int meta) {
        ic.sendKeyEvent(new KeyEvent(t, SystemClock.uptimeMillis(), action, code, 0, meta,
                KeyCharacterMap.VIRTUAL_KEYBOARD, term ? scan(code) : 0,
                term ? KeyEvent.FLAG_KEEP_TOUCH_MODE : KeyEvent.FLAG_SOFT_KEYBOARD | KeyEvent.FLAG_KEEP_TOUCH_MODE, InputDevice.SOURCE_KEYBOARD));
    }

    /**
     * Where the key sits on a PC keyboard (Linux key codes). Remote desktop apps can pass the position on to the PC,
     * which is what shortcuts need, but only when the key press carries one, as those of a plugged-in keyboard do.
     */
    static int scan(int code) {
        if (code >= KeyEvent.KEYCODE_A && code <= KeyEvent.KEYCODE_Z)
            return LETTER_SCAN[code - KeyEvent.KEYCODE_A];
        if (code >= KeyEvent.KEYCODE_1 && code <= KeyEvent.KEYCODE_9) return 2 + code - KeyEvent.KEYCODE_1;
        if (code >= KeyEvent.KEYCODE_F1 && code <= KeyEvent.KEYCODE_F10) return 59 + code - KeyEvent.KEYCODE_F1;
        switch (code) {
            case KeyEvent.KEYCODE_0: return 11;
            case KeyEvent.KEYCODE_F11: return 87;
            case KeyEvent.KEYCODE_F12: return 88;
            case KeyEvent.KEYCODE_ESCAPE: return 1;
            case KeyEvent.KEYCODE_MINUS: return 12;
            case KeyEvent.KEYCODE_EQUALS: return 13;
            case KeyEvent.KEYCODE_DEL: return 14;
            case KeyEvent.KEYCODE_TAB: return 15;
            case KeyEvent.KEYCODE_LEFT_BRACKET: return 26;
            case KeyEvent.KEYCODE_RIGHT_BRACKET: return 27;
            case KeyEvent.KEYCODE_ENTER: return 28;
            case KeyEvent.KEYCODE_CTRL_LEFT: return 29;
            case KeyEvent.KEYCODE_SEMICOLON: return 39;
            case KeyEvent.KEYCODE_APOSTROPHE: return 40;
            case KeyEvent.KEYCODE_GRAVE: return 41;
            case KeyEvent.KEYCODE_SHIFT_LEFT: return 42;
            case KeyEvent.KEYCODE_BACKSLASH: return 43;
            case KeyEvent.KEYCODE_COMMA: return 51;
            case KeyEvent.KEYCODE_PERIOD: return 52;
            case KeyEvent.KEYCODE_SLASH: return 53;
            case KeyEvent.KEYCODE_ALT_LEFT: return 56;
            case KeyEvent.KEYCODE_SPACE: return 57;
            case KeyEvent.KEYCODE_MOVE_HOME: return 102;
            case KeyEvent.KEYCODE_DPAD_UP: return 103;
            case KeyEvent.KEYCODE_PAGE_UP: return 104;
            case KeyEvent.KEYCODE_DPAD_LEFT: return 105;
            case KeyEvent.KEYCODE_DPAD_RIGHT: return 106;
            case KeyEvent.KEYCODE_MOVE_END: return 107;
            case KeyEvent.KEYCODE_DPAD_DOWN: return 108;
            case KeyEvent.KEYCODE_PAGE_DOWN: return 109;
            case KeyEvent.KEYCODE_INSERT: return 110;
            case KeyEvent.KEYCODE_FORWARD_DEL: return 111;
            case KeyEvent.KEYCODE_META_LEFT: return 125;
            default: return 0;
        }
    }

    private static final int[] LETTER_SCAN = {30, 48, 46, 32, 18, 33, 34, 35, 23, 36, 37, 38, 50, 49, 24, 25, 16, 19, 31, 20, 22, 47, 17, 45, 21, 44};

    private int meta() {
        return (ctrl > 0 ? KeyEvent.META_CTRL_ON | KeyEvent.META_CTRL_LEFT_ON : 0)
                | (alt > 0 ? KeyEvent.META_ALT_ON | KeyEvent.META_ALT_LEFT_ON : 0)
                | (win > 0 ? KeyEvent.META_META_ON | KeyEvent.META_META_LEFT_ON : 0)
                | (shift > 0 && (shiftByHand || shift == 2) && !(term && capsOnly) ? KeyEvent.META_SHIFT_ON | KeyEvent.META_SHIFT_LEFT_ON : 0);
    }

    private void menu(int id) {
        InputConnection ic = getCurrentInputConnection();
        if (ic != null) ic.performContextMenuAction(id);
    }

    private void shortcut(String s) {
        char ch = Character.toLowerCase(s.charAt(0));
        if (!raw() && !term) {
            switch (ch) {
                case 'a': menu(android.R.id.selectAll); return;
                case 'c': menu(android.R.id.copy); return;
                case 'x': menu(android.R.id.cut); return;
                case 'v': menu(android.R.id.paste); return;
                case 'z': menu(android.R.id.undo); return;
                case 'y': menu(android.R.id.redo); return;
            }
        }
        KeyEvent[] ev = KeyCharacterMap.load(KeyCharacterMap.VIRTUAL_KEYBOARD).getEvents(new char[]{ch});
        if (ev != null) for (KeyEvent e : ev)
            if (e.getAction() == KeyEvent.ACTION_DOWN && !KeyEvent.isModifierKey(e.getKeyCode())) { press(e.getKeyCode(), meta()); return; }
    }

    private void afterKey() {
        letGo();
        if (shift == 1) { shift = 0; shiftByHand = false; }
        autoCaps();
        redraw();
    }

    private void space() {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        long now = SystemClock.uptimeMillis();
        if (prose() && now - spaceAt < 600) {
            CharSequence b = ic.getTextBeforeCursor(2, 0);
            if (b != null && b.length() == 2 && b.charAt(1) == ' ' && Character.isLetterOrDigit(b.charAt(0))) {
                ic.beginBatchEdit();
                ic.deleteSurroundingText(1, 0);
                ic.commitText(". ", 1);
                ic.endBatchEdit();
                spaceAt = 0;
                return;
            }
        }
        spaceAt = now;
        ic.commitText(" ", 1);
    }

    private void enter() {
        InputConnection ic = getCurrentInputConnection();
        EditorInfo e = getCurrentInputEditorInfo();
        if (ic == null || e == null) return;
        if (fact != 0) { showFacts(); keepFact(); }
        int action = e.imeOptions & EditorInfo.IME_MASK_ACTION;
        boolean useAction = (e.imeOptions & EditorInfo.IME_FLAG_NO_ENTER_ACTION) == 0
                && action != EditorInfo.IME_ACTION_NONE && action != EditorInfo.IME_ACTION_UNSPECIFIED;
        if (meta() != 0 || raw()) press(KeyEvent.KEYCODE_ENTER, meta());
        else if (useAction) ic.performEditorAction(e.actionLabel != null && e.actionId != 0 ? e.actionId : action);
        else if ((type & InputType.TYPE_TEXT_FLAG_MULTI_LINE) != 0) ic.commitText("\n", 1);
        else press(KeyEvent.KEYCODE_ENTER, 0);
    }

    private void arrow(int code) {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        // At either end of the text an arrow would jump out of the box and close the keyboard.
        if (!raw() && !term && ctrl == 0 && TextUtils.isEmpty(ic.getSelectedText(0))) {
            if (code == KeyEvent.KEYCODE_DPAD_LEFT && TextUtils.isEmpty(ic.getTextBeforeCursor(1, 0))) return;
            if (code == KeyEvent.KEYCODE_DPAD_RIGHT && TextUtils.isEmpty(ic.getTextAfterCursor(1, 0))) return;
        }
        press(code, meta());
        letGo();
        redraw();
    }

    private void paste(Clip c) {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        if (!c.picture()) {
            ic.beginBatchEdit();
            for (int i = 0; i < c.text.length(); ) {             // very long text goes in pieces
                int e = Math.min(c.text.length(), i + 20000);
                if (e < c.text.length() && Character.isHighSurrogate(c.text.charAt(e - 1))) e--;
                ic.commitText(c.text.substring(i, e), 1);
                i = e;
            }
            ic.endBatchEdit();
            return;
        }
        Uri u = ImageProvider.uri(c.file);
        ClipDescription about = new ClipDescription("Picture", new String[]{c.mime});
        try {
            String[] takes = (String[]) EditorInfo.class.getField("contentMimeTypes").get(getCurrentInputEditorInfo());
            boolean ok = false;
            if (takes != null) for (String t : takes) if (ClipDescription.compareMimeTypes(c.mime, t)) ok = true;
            if (ok) {
                Class<?> info = Class.forName("android.view.inputmethod.InputContentInfo");
                Object o = info.getConstructor(Uri.class, ClipDescription.class).newInstance(u, about);
                // 1 = let that app read this one picture
                Object done = InputConnection.class.getMethod("commitContent", info, int.class, Bundle.class).invoke(ic, o, 1, null);
                if (Boolean.TRUE.equals(done)) return;
            }
        } catch (Exception ignored) { }
        // Not a box that takes pictures from keyboards. Put it on the clipboard and try an ordinary paste.
        ((ClipboardManager) getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(new ClipData(about, new ClipData.Item(u)));
        menu(android.R.id.paste);
        Toast.makeText(this, "This box may not accept pictures", Toast.LENGTH_SHORT).show();
    }

    /** Hands over to the phone's own voice typing, which comes back here when it is done. */
    private void voice() {
        InputMethodManager imm = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
        try {
            for (InputMethodInfo i : imm.getEnabledInputMethodList()) {
                if (i.getPackageName().equals(getPackageName())) continue;
                for (InputMethodSubtype s : imm.getEnabledInputMethodSubtypeList(i, true))
                    if ("voice".equals(s.getMode())) { switchInputMethod(i.getId()); return; }
            }
        } catch (RuntimeException ignored) { }
        Toast.makeText(this, "Turn on a voice keyboard in Settings, or pick one here", Toast.LENGTH_LONG).show();
        imm.showInputMethodPicker();
    }

    private final class Host extends PadHost {
        BoardView view;
        SideActivity act;         // these keys are the other half of a split screen
        private long told;
        private long typedAt = -9999;

        /** Right after typing, a touch on the gear key or the setup hint is a slip of the finger. */
        @Override public void openSetup() { if (SystemClock.uptimeMillis() - typedAt > 1500) super.openSetup(); }

        Host() { super(PalmrestIme.this); }

        /** With no text box selected there is nowhere to type. */
        private boolean nowhere() {
            if (getCurrentInputConnection() != null) return false;
            long now = SystemClock.uptimeMillis();
            if (now - told > 2500) { told = now; Toast.makeText(ctx, "Click a text box to type", Toast.LENGTH_SHORT).show(); }
            return true;
        }

        @Override public boolean shifted() { return shift > 0; }
        @Override public int shiftState() { return shift; }
        @Override public boolean symbolsShifted() { return shift > 0 && !capsOnly; }
        @Override public int ctrlState() { return ctrl; }
        @Override public int altState() { return alt; }
        @Override public int winState() { return win; }

        @Override public void onHit(String e) {
            if (nowhere()) return;
            CharSequence b = getCurrentInputConnection().getTextBeforeCursor(1, 0);
            onEmoji(TextUtils.isEmpty(b) || Character.isWhitespace(b.charAt(0)) ? e : " " + e);
            done = null;
            wordAt = 0;
            noWords();
        }

        @Override public void onText(String s) {
            typedAt = wordAt = SystemClock.uptimeMillis();
            if (nowhere()) return;
            typedHere = true;
            InputConnection ic = getCurrentInputConnection();
            if (held() && s.length() == 1) shortcut(s);
            else ic.commitText(Character.isLetterOrDigit(s.charAt(0)) && justDone(ic) ? " " + s : s, 1);
            afterKey();
        }

        @Override public void onKey(int code) {
            long now = SystemClock.uptimeMillis();
            if (code == Key.GRID || code == Key.EMOJI && view.lay.page != BoardLayout.EMOJI) { openEmoji(view); noWords(); return; }
            if (code == Key.TOOLS) {
                if (board != null && board.lay.facts > 0) { hushed = true; showFacts(); return; }
                quiet = board == null ? "" : board.word(); noWords(); return;
            }
            if (code == Key.BACKSPACE || code == Key.SPACE) wordAt = now;
            else if (code != Key.SHIFT && code != Key.CAPS && code != Key.SPACE && code != Key.SYMBOLS && code != Key.MORE && code != Key.ABC) {
                wordAt = 0;             // an arrow, for example, which must stay under the finger
                noWords();
            }
            boolean types = code == Key.BACKSPACE || code == Key.ENTER || code == Key.SPACE || code == Key.ESC || code == Key.TAB
                    || (code >= Key.UNDO && code <= Key.MIC) || code == Key.CUT
                    || code == Key.TERM || code >= Key.HOME;
            if (code == Key.SPACE || code == Key.BACKSPACE || code == Key.SHIFT) typedAt = now;
            if (types && nowhere()) return;
            if (act != null && (code == Key.CLOSE || code == Key.HIDE)) {
                act.finish();
                if (code == Key.HIDE && PointerService.instance != null) PointerService.instance.keysToPad();
                return;
            }
            if (code == Key.FLOAT) { setFloating(true); return; }
            if (code == Key.BESIDE) { splitScreen(); return; }
            if (code > Key.F) { press(KeyEvent.KEYCODE_F1 + code - Key.F - 1, meta()); afterKey(); return; }
            switch (code) {
                case Key.SHIFT:
                    if (shift == 2) shift = 0;
                    else if (shift == 1) shift = now - shiftAt < 400 ? 2 : 0;
                    else shift = 1;
                    // Double tap from an automatic capital: off, then lock.
                    if (shift == 1 && now - shiftAt < 400) shift = 2;
                    shiftAt = now;
                    shiftByHand = shift > 0;
                    capsOnly = false;
                    break;
                case Key.CTRL:
                    ctrl = ctrl == 0 ? 1 : ctrl == 1 && now - ctrlAt < 400 ? 2 : 0;
                    ctrlAt = now;
                    break;
                case Key.ALT:
                    alt = alt == 0 ? 1 : alt == 1 && now - altAt < 400 ? 2 : 0;
                    altAt = now;
                    break;
                case Key.WIN:             // with the next key, or by itself on a second tap, which opens the Start menu
                    if (win == 0) win = 1;
                    else { win = 0; if (!nowhere()) press(KeyEvent.KEYCODE_META_LEFT, 0); }
                    break;
                case Key.TERM: toggleTerm(view); break;
                case Key.HOME: arrow(KeyEvent.KEYCODE_MOVE_HOME); break;
                case Key.END: arrow(KeyEvent.KEYCODE_MOVE_END); break;
                case Key.PAGE_UP: arrow(KeyEvent.KEYCODE_PAGE_UP); break;
                case Key.PAGE_DOWN: arrow(KeyEvent.KEYCODE_PAGE_DOWN); break;
                case Key.INSERT: press(KeyEvent.KEYCODE_INSERT, meta()); afterKey(); break;
                case Key.DELETE: press(KeyEvent.KEYCODE_FORWARD_DEL, meta()); letGo(); break;
                case Key.BACKSPACE:
                    if (swiped && !held() && justDone(getCurrentInputConnection())) {
                        getCurrentInputConnection().deleteSurroundingText(done.length(), 0);
                        done = null;
                        break;
                    }
                    press(KeyEvent.KEYCODE_DEL, held() ? meta() : 0); letGo(); break;
                case Key.ENTER: enter(); afterKey(); break;
                case Key.SPACE:
                    if (held()) press(KeyEvent.KEYCODE_SPACE, meta()); else space();
                    afterKey();
                    if (view.lay.page == BoardLayout.SYMBOLS && (type & InputType.TYPE_MASK_CLASS) == InputType.TYPE_CLASS_TEXT)
                        view.setPage(BoardLayout.LETTERS);
                    break;
                case Key.SYMBOLS: view.setPage(view.lay.page == BoardLayout.LETTERS && view.lay.numbers != 0 ? home(view) : BoardLayout.SYMBOLS); break;
                case Key.MORE: view.setPage(BoardLayout.MORE); break;
                case Key.ABC:     // from emoji or copied things, back to the numbers if that is what the box takes
                    view.setPage(view.lay.page == BoardLayout.EMOJI || view.lay.page == BoardLayout.CLIPS ? home(view) : BoardLayout.LETTERS);
                    break;
                case Key.EMOJI: view.setPage(view.lay.page == BoardLayout.EMOJI ? BoardLayout.LETTERS : BoardLayout.EMOJI); break;
                case Key.ESC: press(KeyEvent.KEYCODE_ESCAPE, meta()); afterKey(); break;
                case Key.TAB: press(KeyEvent.KEYCODE_TAB, meta()); afterKey(); break;
                case Key.UNDO: if (raw()) press(KeyEvent.KEYCODE_Z, KeyEvent.META_CTRL_ON | KeyEvent.META_CTRL_LEFT_ON); else menu(android.R.id.undo); break;
                case Key.CAPS: shift = shift == 2 ? 0 : 2; shiftByHand = capsOnly = shift > 0; break;
                case Key.CUT: menu(android.R.id.cut); break;
                case Key.COPY: menu(android.R.id.copy); break;
                case Key.PASTE: menu(android.R.id.paste); break;
                case Key.LEFT: arrow(KeyEvent.KEYCODE_DPAD_LEFT); break;
                case Key.RIGHT: arrow(KeyEvent.KEYCODE_DPAD_RIGHT); break;
                case Key.UP: arrow(KeyEvent.KEYCODE_DPAD_UP); break;
                case Key.DOWN: arrow(KeyEvent.KEYCODE_DPAD_DOWN); break;
                case Key.MIC: voice(); break;
                case Key.CLIPS: view.lay.clipFrom = 0; view.setPage(BoardLayout.CLIPS); break;
                case Key.CLEAR: store.clear(); show(); break;
                case Key.OLDER:
                    view.lay.clipFrom = view.lay.clipFrom > 0 || store.items.size() <= BoardLayout.CARDS ? 0 : BoardLayout.CARDS;
                    view.relayout();
                    break;
                case Key.CHIP_X: store.dropFresh(); show(); break;
                case Key.SETTINGS:
                    openSetup();
                    if (view.lay.floating && PointerService.instance != null && !PointerService.instance.padBack()) PointerService.instance.hidePanel();
                    return;
                case Key.CLOSE: // nothing left on the screen
                    if (view.lay.floating) {
                        PointerService s = PointerService.instance;
                        if (s != null && !s.padBack()) { s.hidePanel(); s.hidePointer(); }
                    } else { closing = true; requestHideSelf(0); }
                    return;
                case Key.HIDE: // just the trackpad, please
                    if (PointerService.instance != null) PointerService.instance.keysToPad();
                    if (!view.lay.floating) requestHideSelf(0);
                    return;
                case Key.PAD: padOpen = !padOpen; view.setPadOpen(padOpen); break;
            }
            redraw();
        }

        @Override public void onEmoji(String s) {
            if (nowhere()) return;
            if (view.lay.page == BoardLayout.EMOJI && !view.asked().isEmpty()) {      // picked for the word right before it
                CharSequence b = getCurrentInputConnection().getTextBeforeCursor(1, 0);
                if (!TextUtils.isEmpty(b) && Character.isLetter(b.charAt(0))) s = " " + s;
            }
            getCurrentInputConnection().commitText(s, 1);
            prefs.usedEmoji(s.trim());          // the Recent row changes the next time the page opens, not under the finger
            afterKey();
        }

        @Override public void onWord(int n) { if (!nowhere()) { pick(n); afterKey(); } }
        @Override public void onGlide(Glide g) { typedAt = wordAt = SystemClock.uptimeMillis(); typedHere = true;
            if (!nowhere()) write(g); }
        @Override public void onFact(int n) { if (!nowhere()) { pickFact(n); afterKey(); } }

        private void show() { view.setClips(store.items, view.lay.strip ? store.fresh() : null); }

        @Override public void onClip(Clip c) {
            if (nowhere()) return;
            paste(c);
            if (store.fresh() == c) store.dropFresh();
            show();
            if (view.lay.page == BoardLayout.CLIPS) view.setPage(home(view));
            afterKey();
        }

        @Override public void onClipHeld(Clip c) {
            store.remove(c);
            show();
            Toast.makeText(ctx, "Removed", Toast.LENGTH_SHORT).show();
        }

        @Override public void onCursor(int arrow) {
            // Up from the very start or down from the very end would jump out of the box. arrow() sees to left and right.
            InputConnection ic = getCurrentInputConnection();
            if (ic != null && !raw() && !term && TextUtils.isEmpty(ic.getSelectedText(0))) {
                if (arrow == Key.UP && TextUtils.isEmpty(ic.getTextBeforeCursor(1, 0))) return;
                if (arrow == Key.DOWN && TextUtils.isEmpty(ic.getTextAfterCursor(1, 0))) return;
            }
            onKey(arrow);
        }
        @Override public void onKeyboards() {
            ((InputMethodManager) getSystemService(INPUT_METHOD_SERVICE)).showInputMethodPicker();
        }

        @Override public int boardHeight(int width) {
            float d = getResources().getDisplayMetrics().density;
            if (act != null) return fill(width, d);
            if (view == mine && room != null && room.on)
                return room.keysHeight() + Math.round((view.lay.strip ? BoardLayout.STRIP_DP * d : 0) + (view.lay.term ? BoardLayout.TOP_DP * d : 0));
            return usual(width);
        }

        /** Half a screen: wide keys fill it, and above narrow ones there is often room for a big trackpad. */
        private int fill(int width, float d) {
            int all = view.room, keys = Math.min(all, usual(width));
            boolean wide = width >= BoardLayout.WIDE_DP * d;
            view.lay.roof = !wide && all - keys >= 120 * d ? all - keys : 0;
            if (view.lay.roof > 0) return all;
            return Math.min(all, wide ? Math.max(keys, Math.round(430 * d)) : Math.round(keys * 1.25f));
        }

        private int usual(int width) {
            float d = getResources().getDisplayMetrics().density;
            Point s = new Point();
            ((WindowManager) getSystemService(WINDOW_SERVICE)).getDefaultDisplay().getRealSize(s);
            boolean wide = width >= BoardLayout.WIDE_DP * d;
            // On a narrow screen, Normal gives keys as high as Gboard's.
            float want = (wide ? new float[]{264, 296, 330, 232, 364} : new float[]{284, 313, 340, 254, 364})[prefs.height(wide)] * d;
            float strip = view != null && view.lay.strip ? BoardLayout.STRIP_DP * d : 0;
            float low = view != null ? view.lay.low : 0;
            if (view != null && view.lay.term) {      // one more row than usual, or two when unfolded with no room below
                boolean two = width < BoardLayout.WIDE_DP * d || !view.lay.hasLowRow();
                return (int) (Math.min(want + (two ? BoardLayout.TOP_DP * d : 0), s.y * .62f) + strip + low);
            }
            boolean moved = view != null && view.lay.hasLowRow() && width >= BoardLayout.WIDE_DP * d; // the tools row went down
            return (int) (Math.min(want, s.y * .56f) - (moved ? BoardLayout.TOP_DP * d : 0) + strip + low);
        }
    }
}
