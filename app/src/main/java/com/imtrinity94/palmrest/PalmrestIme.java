package com.imtrinity94.palmrest;

import android.content.ClipData;
import android.content.ClipDescription;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.graphics.Point;
import android.inputmethodservice.InputMethodService;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.SystemClock;
import android.provider.Settings;
import android.text.InputType;
import android.text.TextUtils;
import android.view.KeyCharacterMap;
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

/** The keyboard itself. */
public final class PalmrestIme extends InputMethodService {
    private static PalmrestIme live;

    private BoardView board;
    private Prefs prefs;
    private int shift, ctrl;          // 0 off, 1 next key only, 2 locked
    private boolean shiftByHand, padOpen;
    private long shiftAt, ctrlAt, spaceAt;
    private int type;
    private ClipStore store;

    static void refresh() { if (live != null) live.redraw(); }

    /** A setting changed. Shows it at once if the keyboard is open. */
    static void restyle() {
        if (live == null || live.board == null) return;
        live.style();
        live.board.requestLayout();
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

    static BoardView shownBoard() { return visible() ? live.board : null; }

    static boolean visible() { return live != null && live.isInputViewShown(); }

    /** A second copy of the keyboard for the pointer service to show when there is no text box. */
    static BoardView floatingBoard(Context c) {
        if (live == null) return null;
        Host h = live.new Host();
        BoardView v = new BoardView(c, h, PadHost.OUT);
        h.view = v;
        v.lay.floating = true;
        v.lay.padOpen = live.padOpen;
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
        boolean offer = f != null && (board.lay.strip || f.picture());
        board.setClips(store.items, offer ? f : null);
    }

    @Override public void onDestroy() {
        shown = false;
        placeLow();
        live = null; board = null; if (store != null) store.close();
        // Switched to another keyboard: ours can no longer be on the screen.
        if (PointerService.instance != null) PointerService.instance.imeShown(false);
        super.onDestroy(); }

    @Override public boolean onEvaluateFullscreenMode() { return false; }

    @Override public View onCreateInputView() {
        Host h = new Host();
        board = new BoardView(this, h, PadHost.OUT);
        h.view = board;
        board.onPlaced(new Runnable() { public void run() { placeLow(); } });
        style();
        return board;
    }

    private void style() {
        BoardView.Colors c = colors(this, prefs);
        board.apply(c, prefs);
        board.setPadOpen(padOpen);
        Window w = getWindow() == null ? null : getWindow().getWindow();
        if (w == null) return;
        boolean low = prefs.low() && PointerService.instance != null && Build.VERSION.SDK_INT >= 30 && gestures();
        try {
            if (Build.VERSION.SDK_INT >= 30) {
                Window.class.getMethod("setDecorFitsSystemWindows", boolean.class).invoke(w, !low);
                Window.class.getMethod("setNavigationBarContrastEnforced", boolean.class).invoke(w, !low);
            }
        } catch (Exception e) { low = false; }
        w.setNavigationBarColor(low ? 0 : c.bg);
        board.useLowStrip(low);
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

    @Override public void onStartInputView(EditorInfo info, boolean restarting) {
        super.onStartInputView(info, restarting);
        type = info.inputType;
        if (!restarting) {
            shift = ctrl = 0; shiftByHand = false;
            int cls = type & InputType.TYPE_MASK_CLASS;
            boolean digits = cls == InputType.TYPE_CLASS_NUMBER || cls == InputType.TYPE_CLASS_PHONE || cls == InputType.TYPE_CLASS_DATETIME;
            board.lay.page = digits ? BoardLayout.SYMBOLS : BoardLayout.LETTERS;
        }
        int v = type & InputType.TYPE_MASK_VARIATION;
        boolean text = (type & InputType.TYPE_MASK_CLASS) == InputType.TYPE_CLASS_TEXT;
        board.lay.commaKey = !text ? "," : v == InputType.TYPE_TEXT_VARIATION_URI ? "/" : ",";
        if (!restarting) {
            board.setClips(store.items, store.fresh());
            store.lookForScreenshot();
        }
        style();
        autoCaps();
        board.requestLayout();
    }

    @Override public void onWindowShown() {
        super.onWindowShown();
        shown = true;
        placeLow();
        PointerService s = PointerService.instance;
        if (s != null) { s.imeShown(true); s.hidePanel(); }
    }

    @Override public void onWindowHidden() {
        super.onWindowHidden();
        shown = false;
        placeLow();
        PointerService s = PointerService.instance;
        if (s == null) return;
        // The click opened something with no text box. Leave a pad behind, so the mouse is not lost.
        if (s.keysJustAsked()) s.showKeys();
        else if (prefs.keepPad() && s.justTouched()) s.showPanel();
        else if (!s.panelOpen()) s.hidePointer();
        s.imeShown(false);
    }

    @Override public void onUpdateSelection(int os, int oe, int ns, int ne, int cs, int ce) {
        super.onUpdateSelection(os, oe, ns, ne, cs, ce);
        autoCaps();
    }

    private void autoCaps() {
        if (shift == 2 || shiftByHand || board == null) return;
        InputConnection ic = getCurrentInputConnection();
        EditorInfo e = getCurrentInputEditorInfo();
        int caps = ic == null || e == null || e.inputType == InputType.TYPE_NULL ? 0 : ic.getCursorCapsMode(e.inputType);
        shift = caps != 0 ? 1 : 0;
        redraw();
    }

    private boolean raw() { return type == InputType.TYPE_NULL; } // terminals want real key presses

    private void press(int code, int meta) {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        long t = SystemClock.uptimeMillis();
        boolean c = (meta & KeyEvent.META_CTRL_ON) != 0, s = (meta & KeyEvent.META_SHIFT_ON) != 0;
        if (c) one(ic, t, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_CTRL_LEFT, meta);
        if (s) one(ic, t, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_SHIFT_LEFT, meta);
        one(ic, t, KeyEvent.ACTION_DOWN, code, meta);
        one(ic, t, KeyEvent.ACTION_UP, code, meta);
        if (s) one(ic, t, KeyEvent.ACTION_UP, KeyEvent.KEYCODE_SHIFT_LEFT, 0);
        if (c) one(ic, t, KeyEvent.ACTION_UP, KeyEvent.KEYCODE_CTRL_LEFT, 0);
    }

    private static void one(InputConnection ic, long t, int action, int code, int meta) {
        ic.sendKeyEvent(new KeyEvent(t, SystemClock.uptimeMillis(), action, code, 0, meta,
                KeyCharacterMap.VIRTUAL_KEYBOARD, 0, KeyEvent.FLAG_SOFT_KEYBOARD | KeyEvent.FLAG_KEEP_TOUCH_MODE));
    }

    private int meta() {
        return (ctrl > 0 ? KeyEvent.META_CTRL_ON | KeyEvent.META_CTRL_LEFT_ON : 0)
                | (shift > 0 && (shiftByHand || shift == 2) ? KeyEvent.META_SHIFT_ON | KeyEvent.META_SHIFT_LEFT_ON : 0);
    }

    private void menu(int id) {
        InputConnection ic = getCurrentInputConnection();
        if (ic != null) ic.performContextMenuAction(id);
    }

    private void shortcut(String s) {
        char ch = Character.toLowerCase(s.charAt(0));
        if (!raw()) {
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
        if (ctrl == 1) ctrl = 0;
        if (shift == 1) { shift = 0; shiftByHand = false; }
        autoCaps();
        redraw();
    }

    private void space() {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        long now = SystemClock.uptimeMillis();
        int v = type & InputType.TYPE_MASK_VARIATION;
        boolean prose = (type & InputType.TYPE_MASK_CLASS) == InputType.TYPE_CLASS_TEXT
                && (type & InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS) == 0
                && v != InputType.TYPE_TEXT_VARIATION_PASSWORD && v != InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
                && v != InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD && v != InputType.TYPE_TEXT_VARIATION_URI
                && v != InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS && v != InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS;
        if (prose && now - spaceAt < 600) {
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
        if (!raw() && ctrl == 0 && TextUtils.isEmpty(ic.getSelectedText(0))) {
            if (code == KeyEvent.KEYCODE_DPAD_LEFT && TextUtils.isEmpty(ic.getTextBeforeCursor(1, 0))) return;
            if (code == KeyEvent.KEYCODE_DPAD_RIGHT && TextUtils.isEmpty(ic.getTextAfterCursor(1, 0))) return;
        }
        press(code, meta());
        if (ctrl == 1) { ctrl = 0; redraw(); }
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
        private long told;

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
        @Override public int ctrlState() { return ctrl; }

        @Override public void onText(String s) {
            if (nowhere()) return;
            InputConnection ic = getCurrentInputConnection();
            if (ctrl > 0 && s.length() == 1) shortcut(s);
            else ic.commitText(s, 1);
            afterKey();
        }

        @Override public void onKey(int code) {
            long now = SystemClock.uptimeMillis();
            boolean types = code == Key.BACKSPACE || code == Key.ENTER || code == Key.SPACE || code == Key.ESC || code == Key.TAB
                    || (code >= Key.UNDO && code <= Key.MIC) || code == Key.CUT;
            if (types && nowhere()) return;
            switch (code) {
                case Key.SHIFT:
                    if (shift == 2) shift = 0;
                    else if (shift == 1) shift = now - shiftAt < 400 ? 2 : 0;
                    else shift = 1;
                    // Double tap from an automatic capital: off, then lock.
                    if (shift == 1 && now - shiftAt < 400) shift = 2;
                    shiftAt = now;
                    shiftByHand = shift > 0;
                    break;
                case Key.CTRL:
                    ctrl = ctrl == 0 ? 1 : ctrl == 1 && now - ctrlAt < 400 ? 2 : 0;
                    ctrlAt = now;
                    break;
                case Key.BACKSPACE: press(KeyEvent.KEYCODE_DEL, ctrl > 0 ? meta() : 0); if (ctrl == 1) ctrl = 0; break;
                case Key.ENTER: enter(); afterKey(); break;
                case Key.SPACE:
                    if (ctrl > 0) press(KeyEvent.KEYCODE_SPACE, meta()); else space();
                    afterKey();
                    if (view.lay.page == BoardLayout.SYMBOLS && (type & InputType.TYPE_MASK_CLASS) == InputType.TYPE_CLASS_TEXT)
                        view.setPage(BoardLayout.LETTERS);
                    break;
                case Key.SYMBOLS: view.setPage(BoardLayout.SYMBOLS); break;
                case Key.MORE: view.setPage(BoardLayout.MORE); break;
                case Key.ABC: view.setPage(BoardLayout.LETTERS); break;
                case Key.EMOJI: view.setPage(view.lay.page == BoardLayout.EMOJI ? BoardLayout.LETTERS : BoardLayout.EMOJI); break;
                case Key.ESC: press(KeyEvent.KEYCODE_ESCAPE, meta()); afterKey(); break;
                case Key.TAB: press(KeyEvent.KEYCODE_TAB, meta()); afterKey(); break;
                case Key.UNDO: if (raw()) press(KeyEvent.KEYCODE_Z, KeyEvent.META_CTRL_ON | KeyEvent.META_CTRL_LEFT_ON); else menu(android.R.id.undo); break;
                case Key.CAPS: shift = shift == 2 ? 0 : 2; shiftByHand = shift > 0; break;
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
                    if (view.lay.floating && PointerService.instance != null) PointerService.instance.hidePanel();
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
            getCurrentInputConnection().commitText(s, 1);
            prefs.usedEmoji(s);          // the Recent row changes the next time the page opens, not under the finger
            afterKey();
        }

        private void show() { view.setClips(store.items, view.lay.strip ? store.fresh() : null); }

        @Override public void onClip(Clip c) {
            if (nowhere()) return;
            paste(c);
            if (store.fresh() == c) store.dropFresh();
            show();
            if (view.lay.page == BoardLayout.CLIPS) view.setPage(BoardLayout.LETTERS);
            afterKey();
        }

        @Override public void onClipHeld(Clip c) {
            store.remove(c);
            show();
            Toast.makeText(ctx, "Removed", Toast.LENGTH_SHORT).show();
        }

        @Override public void onSpaceHeld() {
            ((InputMethodManager) getSystemService(INPUT_METHOD_SERVICE)).showInputMethodPicker();
        }

        @Override public int boardHeight(int width) {
            float d = getResources().getDisplayMetrics().density;
            Point s = new Point();
            ((WindowManager) getSystemService(WINDOW_SERVICE)).getDefaultDisplay().getRealSize(s);
            float want = (new float[]{264, 296, 330, 232, 364})[prefs.height(width >= BoardLayout.WIDE_DP * d)] * d;
            float strip = view != null && view.lay.strip ? BoardLayout.STRIP_DP * d : 0;
            float low = view != null ? view.lay.low : 0;
            boolean moved = view != null && view.lay.hasLowRow() && width >= BoardLayout.WIDE_DP * d; // the tools row went down
            return (int) (Math.min(want, s.y * .56f) - (moved ? BoardLayout.TOP_DP * d : 0) + strip + low);
        }
    }
}
