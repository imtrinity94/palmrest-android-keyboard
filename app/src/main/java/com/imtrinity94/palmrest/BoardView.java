package com.imtrinity94.palmrest;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowInsets;

/** Draws the keyboard and trackpad, and sorts every finger to a key, the pad, its buttons or a handle. */
final class BoardView extends View {
    interface Host {
        void onText(String s);
        void onKey(int code);
        void onCursor(int arrow);   // one step of a slide from the space bar
        void onKeyboards();         // show the phone's list of keyboards
        void onEmoji(String s);
        void onWord(int n);         // a suggested word was tapped
        void onHit(String e);       // an emoji for the word being typed
        void onFact(int n);         // one of the user's own details was tapped
        void onGlide(Glide g);      // a finger drew a word
        java.util.List<String> recentEmoji();
        void onClip(Clip c);
        void onClipHeld(Clip c);
        boolean shifted();
        int shiftState();   // 0 off, 1 next letter, 2 locked
        boolean symbolsShifted();   // Shift is on, and not just Caps
        int ctrlState();
        int altState();
        int winState();
        boolean pointerReady();
        boolean isOwnTouch(float rawX, float rawY);
        void openSetup();
        void onPadMoved(int pos);
        void onRatio(boolean middle, float r);
        void onDragPad(int phase, float rawX, float rawY); // 0 start, 1 move, 2 end
        void onSizePad(int phase, float rawX, float rawY); // the same, and 3 when it was cut short
        void onBack();
        void onClose();
        void onKeys();
        int boardHeight(int width);
    }

    static final class Colors {
        int bg, key, fn, pressed, text, dim, pad, line;
        int accent, accentInk;    // Enter and keys that are switched on; 0 means plain black and white
        boolean soft;             // round Enter and ?123, and tools without key shapes
        int chip;                 // round tools in this colour; 0 means they look like other keys
        boolean lightBar;         // dark system icons under the keyboard
        static Colors dark() {
            Colors c = new Colors();
            c.bg = 0xFF000000; c.key = 0xFF3A3A3C; c.fn = 0xFF171719; c.pressed = 0xFF636366; c.text = 0xFFFFFFFF;
            c.dim = 0xFFB0B0B5; c.pad = 0xFF171719; c.line = 0xFF3A3A3C; c.chip = 0xFF2D2D2F;
            return c;
        }
        static Colors amoled() {
            Colors c = new Colors();
            c.bg = 0xFF000000; c.key = 0xFF1D1D1F; c.fn = 0xFF0F0F10; c.pressed = 0xFF48484C; c.text = 0xFFF5F5F5;
            c.dim = 0xFF8E8E93; c.pad = 0xFF0C0C0D; c.line = 0xFF2C2C2F;
            return c;
        }
        static Colors graphite() {
            Colors c = new Colors();
            c.bg = 0xFF1E1F21; c.key = 0xFF38393B; c.fn = 0xFF454746; c.pressed = 0xFF5E6062; c.text = 0xFFE3E3E3;
            c.dim = 0xFFB4B6B8; c.pad = 0xFF28292B; c.line = 0xFF404245;
            c.accent = 0xFFA8C8FB; c.accentInk = 0xFF062D6E; c.soft = true;
            return c;
        }
        static Colors light() {
            Colors c = new Colors();
            c.bg = 0xFFE4E5E9; c.key = 0xFFFFFFFF; c.fn = 0xFFD2D4DA; c.pressed = 0xFFB4B7BF; c.text = 0xFF111113;
            c.dim = 0xFF6A6C73; c.pad = 0xFFF1F2F5; c.line = 0xFFC3C6CE; c.lightBar = true;
            return c;
        }
    }

    private static final int FREE = 0, KEY = 1, PAD = 2, BUTTON = 3, GRIP = 4, DIVIDER = 5, SETUP = 6, BACK = 7, CLOSE = 8, KEYS = 9, STRIP = 10, EMO = 11, GLIDE = 12, SIZE = 13, BAR = 14;
    private static final int MAX = 12;

    final BoardLayout lay = new BoardLayout();
    private final Host host;
    private final PadGesture pad;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF box = new RectF();
    private Typeface normal = Typeface.create("sans-serif", Typeface.NORMAL);
    private Typeface medium = Typeface.create("sans-serif-medium", Typeface.NORMAL);
    private final float d;
    private Colors col = Colors.dark();
    private java.util.List<Clip> clips = new java.util.ArrayList<Clip>();
    private Clip fresh;
    private final Rect from = new Rect();
    private boolean haptic = true, sound, popup = true;
    boolean secret;            // a password box: do not show letters big
    final Bubble bubble;

    private final int[] target = new int[MAX];
    private final Key[] keys = new Key[MAX];
    private final boolean[] used = new boolean[MAX];   // the key already did its job
    private final float[] startX = new float[MAX], startY = new float[MAX];
    private final boolean[] slides = new boolean[MAX]; // the finger moves the cursor along the space bar
    private final Runnable[] timers = new Runnable[MAX];
    private float gripFrom, gripNow;
    private final int[] loc = new int[2];

    BoardView(Context c, Host h, PadGesture.Out out) {
        super(c);
        host = h;
        d = c.getResources().getDisplayMetrics().density;
        lay.density = d;
        pad = new PadGesture(d, out);
        emoji = new EmojiGrid(d);
        bubble = new Bubble(this, d);
    }

    /** Shows the character of this key above it. The number pad's keys are big enough already. */
    private void pop(Key k, String s) {
        if (popup && !secret && k.code == Key.TEXT && k.text.length() == 1 && lay.page != BoardLayout.NUMS) bubble.show(k, s, col);
        else bubble.hideNow();
    }

    void apply(Colors c, Prefs s) {
        col = c;
        haptic = s.haptic();
        sound = s.sound();
        if (sound) KeySound.ready(getContext());
        popup = s.popup();
        normal = Fonts.get(getContext(), s.font(), false);
        medium = Fonts.get(getContext(), s.font(), true);
        bubble.font = normal;
        pad.setSpeed(s.speed());
        lay.pos = s.padPos();
        lay.ratio = s.padRatio();
        lay.midRatio = s.midRatio();
        relayout();
    }

    /** The copied things, and the newest one if it should be offered above the keys. */
    void setClips(java.util.List<Clip> all, Clip offer) {
        clips = all;
        fresh = offer;
        lay.clipCount = all.size();
        if (lay.clipFrom >= lay.clipCount) lay.clipFrom = 0;
        boolean strip = offer != null;
        if (strip != lay.strip) { lay.strip = strip; requestLayout(); }
        relayout();
    }

    private java.util.List<String> words = new java.util.ArrayList<String>();

    /** The words to offer in place of the tools row, the best one first. None brings the tools back. */
    void setWords(java.util.List<String> w) {
        if (w.equals(words)) return;
        words = w;
        int n = Math.min(3, w.size());
        if (n != lay.wordCount) { lay.wordCount = n; relayout(); }
        invalidate();
    }

    // ---- emoji for the word being typed ----

    private String word = "";             // the word they go with
    private String asked = "";            // the word the emoji page was opened with
    private java.util.List<String> hits = new java.util.ArrayList<String>(), near = new java.util.ArrayList<String>();

    /** The emoji for this word, in the row with the suggested words or in place of the tools. */
    void setNear(String w, java.util.List<String> l) {
        word = w;
        if (l.equals(near)) return;
        near = l;
        int n = Math.min(BoardLayout.NEAR_MOST, l.size());
        if (n != lay.near) { lay.near = n; relayout(); }
        invalidate();
    }

    /** The emoji page, with the ones for this word first. */
    void openEmoji(String w, java.util.List<String> found) {
        lay.page = BoardLayout.EMOJI;
        asked = found.isEmpty() ? "" : w;
        hits = found;
        emoji.scrollTo(0);
        relayout();
    }

    /** The word the emoji page is showing matches for, or nothing. */
    String asked() { return asked; }

    String word() { return word; }

    private void drawHit(Canvas c, Key k, boolean down) {
        int n = k.code - Key.HIT;
        if (n >= near.size()) return;
        if (down) { p.setColor(col.pressed); round(c, k.l, k.t, k.r, k.b, 7 * d); }
        p.setTypeface(normal);
        p.setTextAlign(Paint.Align.CENTER);
        p.setTextSize(Math.min(23 * d, Math.min((k.b - k.t) * .72f, (k.r - k.l) * .74f)));
        p.setColor(col.text);
        c.drawText(near.get(n), (k.l + k.r) / 2, (k.t + k.b) / 2 - (p.ascent() + p.descent()) / 2, p);
    }

    private java.util.List<String> facts = new java.util.ArrayList<String>();
    private int factKind;

    /** The user's own details to offer in this box, the most used first. None brings the tools back. */
    void setFacts(int kind, java.util.List<String> l, boolean typing) {
        factKind = kind > Facts.NAME ? Facts.NAME : kind;
        if (l.equals(facts)) return;
        facts = l;
        int n = Math.min(3, l.size());
        if (n == 0 && typing && lay.page == BoardLayout.NUMS) n = lay.facts;    // the number keys must not move under the finger
        if (n != lay.facts) { lay.facts = n; relayout(); }
        invalidate();
    }

    private void drawFact(Canvas c, Key k, boolean down) {
        int n = k.code - Key.FACT;
        if (n >= facts.size()) return;
        p.setColor(down ? col.pressed : col.key);
        round(c, k.l, k.t, k.r, k.b, (k.b - k.t) / 2);
        String s = facts.get(n);
        p.setTypeface(normal);
        p.setTextAlign(Paint.Align.LEFT);
        p.setTextSize(14 * d);
        float icon = 22 * d, fit = k.r - k.l - 20 * d - icon, w = p.measureText(s);
        if (w > fit) { p.setTextSize(Math.max(11.5f * d, 14 * d * fit / w)); w = p.measureText(s); }
        if (w > fit) {
            int e = s.length();
            while (e > 1 && p.measureText(s.substring(0, e) + "\u2026") > fit) e--;
            s = s.substring(0, e) + "\u2026";
            w = p.measureText(s);
        }
        float x = (k.l + k.r - w - icon) / 2, y = (k.t + k.b) / 2;
        p.setColor(col.text);
        c.drawText(s, x + icon, y - (p.ascent() + p.descent()) / 2, p);
        p.setColor(col.dim);
        Icons.draw(c, p, Key.FACT + factKind, x + 8 * d, y, 7 * d, false);
    }

    /** Whether sliding over the letters writes. */
    void setTyping(boolean slide) { lay.glide = slide; }

    private void drawWord(Canvas c, Key k, boolean down) {
        int n = k.code - Key.WORD;
        if (n >= words.size()) return;
        if (down) { p.setColor(col.pressed); round(c, k.l, k.t, k.r, k.b, 7 * d); }
        if (lay.split ? n == 1 : n > 0) {             // a thin line between two words
            float x = n == 1 ? k.r + 2.5f * d : k.l - 2.5f * d;
            p.setColor(col.line);
            c.drawRect(x - .5f * d, k.t + 9 * d, x + .5f * d, k.b - 9 * d, p);
        }
        String s = words.get(n);
        p.setColor(col.text);
        p.setTypeface(n == 0 ? medium : normal);
        p.setTextAlign(Paint.Align.CENTER);
        p.setTextSize(16 * d);
        float fit = k.r - k.l - 10 * d, w = p.measureText(s);
        if (w > fit) p.setTextSize(Math.max(10 * d, 16 * d * fit / w));
        c.drawText(s, (k.l + k.r) / 2, (k.t + k.b) / 2 - (p.ascent() + p.descent()) / 2, p);
    }

    // ---- swipe typing ----

    private final Glide path = new Glide();
    private final android.graphics.Path trail = new android.graphics.Path();

    private boolean letter(Key k) {
        return lay.glide && lay.page == BoardLayout.LETTERS && k.code == Key.TEXT && k.text.length() == 1 && k.text.charAt(0) >= 'a' && k.text.charAt(0) <= 'z';
    }

    /** A finger landed on a letter: this may become a word. */
    private void glideFrom(float x, float y) {
        float l = Float.MAX_VALUE, r = 0, t = 0, b = 0;
        for (java.util.List<Key> row : lay.rows) for (Key k : row) if (letter(k)) {
            int c = k.text.charAt(0) - 'a';
            path.kx[c] = (k.l + k.r) / 2; path.ky[c] = (k.t + k.b) / 2;
            if (c == 'q' - 'a') { l = k.l; t = k.t; }
            if (c == 'w' - 'a') r = k.l;
            if (c == 'a' - 'a') b = k.t;
        }
        path.kw = Math.max(1, r - l); path.kh = Math.max(1, b - t);
        path.start();
        path.add(x, y);
    }

    private void glideMove(int id, MotionEvent e, int n) {
        for (int h = 0; h < e.getHistorySize(); h++) path.add(e.getHistoricalX(n, h), e.getHistoricalY(n, h));
        path.add(e.getX(n), e.getY(n));
        if (target[id] == KEY) {
            double far = Math.hypot(e.getX(n) - path.x(0), e.getY(n) - path.y(0));
            if (far > 10 * d) stop(id);                // no longer a held key
            if (far < path.kw * .85f) return;
            target[id] = GLIDE; keys[id] = null;
            bubble.hideNow();
        }
        invalidate();
    }

    private void glideEnd(int id) {
        target[id] = FREE;
        host.onGlide(path);
        invalidate();
    }

    private void drawTrail(Canvas c) {
        int n = path.size(), i = n - 1;
        float room = 5 * path.kw;                      // the tail fades out behind the finger
        trail.rewind();
        trail.moveTo(path.x(i), path.y(i));
        for (; i > 0 && room > 0; i--) {
            room -= (float) Math.hypot(path.x(i) - path.x(i - 1), path.y(i) - path.y(i - 1));
            trail.lineTo(path.x(i - 1), path.y(i - 1));
        }
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(5 * d);
        p.setStrokeCap(Paint.Cap.ROUND); p.setStrokeJoin(Paint.Join.ROUND);
        p.setColor((col.accent != 0 ? col.accent : col.text) & 0xFFFFFF | 0x99000000);
        c.drawPath(trail, p);
        p.setStyle(Paint.Style.FILL);
        p.setStrokeCap(Paint.Cap.BUTT); p.setStrokeJoin(Paint.Join.MITER);
    }

    private Clip clipOf(Key k) {
        if (k.code == Key.CHIP) return fresh;
        int n = lay.clipFrom + k.code - Key.CARD;
        return k.card() && n < clips.size() ? clips.get(n) : null;
    }

    /** A copied thing: a small picture, or as much of the text as fits. */
    private void drawCard(Canvas c, Key k, boolean down) {
        Clip q = clipOf(k);
        if (q == null) return;
        p.setColor(down ? col.pressed : col.key);
        round(c, k.l, k.t, k.r, k.b, 7 * d);
        float x = k.l + 10 * d, h = k.b - k.t, right = k.r - 10 * d;
        if (q.thumb != null) {
            float th = h - 10 * d, tw = Math.min(th * 1.5f, (k.r - k.l) * .5f);
            int bw = q.thumb.getWidth(), bh = q.thumb.getHeight();
            float s = Math.max(tw / bw, th / bh);
            int cw = Math.max(1, Math.min(bw, (int) (tw / s))), ch = Math.max(1, Math.min(bh, (int) (th / s)));
            from.set((bw - cw) / 2, (bh - ch) / 2, (bw - cw) / 2 + cw, (bh - ch) / 2 + ch);
            box.set(k.l + 5 * d, k.t + 5 * d, k.l + 5 * d + tw, k.b - 5 * d);
            p.setColor(0xFFFFFFFF);
            c.drawBitmap(q.thumb, from, box, p);
            x = k.l + 5 * d + tw + 10 * d;
        }
        p.setTypeface(normal);
        p.setTextAlign(Paint.Align.LEFT);
        p.setTextSize(13.5f * d);
        if (k.code == Key.CHIP) {
            p.setTypeface(medium);
            p.setColor(col.dim);
            c.drawText("Paste", x, (k.t + k.b) / 2 - (p.ascent() + p.descent()) / 2, p);
            x += p.measureText("Paste") + 10 * d;
            p.setTypeface(normal);
        }
        p.setColor(col.text);
        String s = q.label();
        if (s.length() > 300) s = s.substring(0, 300);
        float line = 18 * d;
        int lines = Math.max(1, (int) ((h - 6 * d) / line)), at = 0;
        java.util.List<String> out = new java.util.ArrayList<String>();
        while (at < s.length() && out.size() < lines) {
            int e = at;
            while (e < s.length() && p.measureText(s.substring(at, e + 1)) <= right - x) e++;
            if (e == at) break;
            if (e < s.length()) {
                if (out.size() == lines - 1) { out.add(s.substring(at, Math.max(at, e - 1)).trim() + "\u2026"); break; }
                int sp = s.lastIndexOf(' ', e);
                if (sp > at) e = sp + 1;
            }
            out.add(s.substring(at, e).trim());
            at = e;
        }
        float y = (k.t + k.b) / 2 - line * out.size() / 2 + line / 2 - (p.ascent() + p.descent()) / 2;
        for (String o : out) { c.drawText(o, x, y, p); y += line; }
    }

    private boolean useLow;
    private Runnable placed;

    /** Called after the keys moved, so the touch layer over the strip can follow. */
    void onPlaced(Runnable r) { placed = r; }

    @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
        if (roof != lay.roof) relayout();
        tell();
        super.onLayout(changed, l, t, r, b);
        if (placed != null) post(placed);
    }

    private float foot;        // empty room under the keys
    boolean keepFoot;

    /** Draw into the strip under the keys, where Android keeps its keyboard icons. */
    void useLowStrip(boolean on) {
        useLow = on;
        if (on && foot != 0) { foot = 0; requestLayout(); }
        if (!on && lay.low != 0) { lay.low = 0; requestLayout(); }
        requestApplyInsets();
    }

    @Override public WindowInsets onApplyWindowInsets(WindowInsets in) {
        float b = useLow ? Math.min(in.getSystemWindowInsetBottom(), 80 * d) : 0;
        // From Android 15 a keyboard reaches under the navigation bar, so leave that part empty.
        float f = keepFoot && !useLow ? in.getSystemWindowInsetBottom() : 0;
        if (b != lay.low || f != foot) { lay.low = b; foot = f; requestLayout(); relayout(); }
        return in;
    }

    @Override protected void onAttachedToWindow() { super.onAttachedToWindow(); requestApplyInsets(); }

    void setPage(int page) { if (lay.page != page) { asked = ""; lay.page = page; if (page == BoardLayout.EMOJI) emoji.scrollTo(0); relayout(); } }

    /** Terminal mode on or off. It needs more height, so the keyboard is measured again. */
    void setTerm(boolean on) {
        if (lay.term == on) return;
        lay.term = on; lay.extra = 0;
        if (lay.page != BoardLayout.LETTERS) lay.page = BoardLayout.LETTERS;
        requestLayout();
        relayout();
    }

    /** What a character key types right now. */
    private String typed(Key k) {
        if (lay.page != BoardLayout.LETTERS || k.text.length() > 1) return k.text;   // .com is never .COM
        if (lay.pc && k.hint != null) return host.symbolsShifted() ? k.hint : k.text;
        return host.shifted() ? k.text.toUpperCase(java.util.Locale.ENGLISH) : k.text;
    }

    void setPadOpen(boolean open) { lay.padOpen = open; relayout(); }

    private final Runnable teller = new Runnable() { public void run() {       // test only
        if (getWindowVisibility() != VISIBLE || lay.panel) return;
        int[] o = new int[2]; getLocationOnScreen(o); StringBuilder b = new StringBuilder();
        for (java.util.List<Key> r : lay.rows) for (Key k : r) b.append(' ').append(k.code == 0 ? k.text : "c" + k.code).append('=').append(Math.round(o[0] + (k.l + k.r) / 2)).append(',').append(Math.round(o[1] + (k.t + k.b) / 2));
        if (lay.hasPad) b.append(" pad=").append(Math.round(o[0] + (lay.padL + lay.padR) / 2)).append(',').append(Math.round(o[1] + lay.padT + (lay.padB - lay.padT) * .4f));
        android.util.Log.i("KEYS", b + " ");
    } };
    private void tell() { removeCallbacks(teller); postDelayed(teller, 250); }

    void relayout() {
        lay.width = getWidth(); lay.height = getHeight() - foot;
        lay.blocked = !lay.panel && !host.pointerReady();
        if (!lay.blocked) lay.notice = false;
        hover = null;
        roof = lay.roof;
        if (lay.width > 0) { lay.build(); buildEmoji(); }
        if (placed != null) post(placed);
        tell();
        invalidate();
    }

    @Override protected void onMeasure(int w, int h) {
        int width = MeasureSpec.getSize(w);
        room = MeasureSpec.getSize(h);
        setMeasuredDimension(width, host.boardHeight(width) + Math.round(foot));
    }

    int room;                  // the height there is, for a keyboard that fills its place
    private float roof;        // the one the keys were last placed for

    @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
        if (!has(SIZE)) cancelAll();      // the finger that resizes the pad must keep hold of it
        relayout();
    }

    @Override protected void onDetachedFromWindow() { cancelAll(); super.onDetachedFromWindow(); }

    @Override protected void onWindowVisibilityChanged(int v) { super.onWindowVisibilityChanged(v); if (v != VISIBLE) bubble.hideNow(); }

    // ---- emoji list ----

    private EmojiGrid emoji;
    private float emoX, emoY, emoLast, emoSpeed;
    private long emoAt;
    private String emoDown;
    private boolean emoDrag;
    private final Runnable glide = new Runnable() {
        public void run() {
            if (Math.abs(emoSpeed) < .04f * d || !emoji.scrollBy(emoSpeed * 16)) { emoSpeed = 0; invalidate(); return; }
            emoSpeed *= .95f;
            invalidate();
            postOnAnimation(this);
        }
    };

    private boolean emojiPage() { return lay.page == BoardLayout.EMOJI && !lay.covers; }

    void buildEmoji() {
        if (emojiPage()) { emoji.build(lay.emoL, lay.emoT, lay.emoR, lay.emoB, host.recentEmoji(), asked, hits); invalidate(); }
    }

    /** Scrolls the list if the pointer is over it. */
    boolean emojiScroll(float x, float y, float dy) {
        if (!emojiPage() || !emoji.inside(x, y)) return false;
        emoji.scrollBy(-dy);
        invalidate();
        return true;
    }

    private void emoPress(final int id, float x, float y, long t) {
        target[id] = EMO;
        removeCallbacks(glide);
        emoDrag = Math.abs(emoSpeed) > .1f * d;       // a touch that stops a moving list picks nothing
        emoSpeed = 0;
        emoX = x; emoY = emoLast = y; emoAt = t;
        emoDown = emoDrag || emoji.choosing() ? null : emoji.at(x, y);
        if (emoDown != null) timer(id, 380, new Runnable() { public void run() {
            if (emoDown != null && emoji.openTones(emoDown, emoX, emoY)) { used[id] = true; emoDown = null; buzz(); invalidate(); }
        } });
    }

    private void emoMove(int id, float y, long t) {
        if (used[id] || emoji.choosing()) return;
        if (!emoDrag && Math.abs(y - emoY) > 8 * d) { emoDrag = true; emoDown = null; stop(id); emoLast = y; emoAt = t; return; }
        if (!emoDrag) return;
        float v = (emoLast - y) / Math.max(4, t - emoAt);
        emoSpeed = emoSpeed * .4f + v * .6f;
        emoji.scrollBy(emoLast - y);
        emoLast = y; emoAt = t;
        invalidate();
    }

    private void emoUp(int id, float x, float y, long t, boolean held) {
        String e = emoDown;
        emoDown = null;
        if (held) return;                              // the finger that opened the skin tones
        if (emoji.choosing()) e = emoji.pickTone(x, y);
        else if (emoDrag) {
            if (t - emoAt < 60 && Math.abs(emoSpeed) > .15f * d) postOnAnimation(glide); else emoSpeed = 0;
            return;
        }
        if (e != null) { buzz(); host.onEmoji(e); }
    }

    // ---- drawing ----

    @Override protected void onDraw(Canvas c) {
        p.setStyle(Paint.Style.FILL);
        p.setColor(col.bg);
        c.drawRect(0, 0, getWidth(), getHeight(), p);
        for (java.util.List<Key> r : lay.rows) for (Key k : r) drawKey(c, k);
        if (emojiPage()) {
            if (emoji.ready()) emoji.draw(c, p, col, emoDown, emoX, emoY, normal);
            else {
                p.setTypeface(normal); p.setTextAlign(Paint.Align.CENTER); p.setTextSize(15 * d); p.setColor(col.dim);
                c.drawText("Loading emoji", (lay.emoL + lay.emoR) / 2, (lay.emoT + lay.emoB) / 2, p);
            }
        }
        if (lay.page == BoardLayout.CLIPS && lay.clipCount == 0 && !lay.covers) {
            p.setTypeface(normal); p.setTextAlign(Paint.Align.CENTER); p.setTextSize(15 * d); p.setColor(col.dim);
            c.drawText("What you copy will show up here", (lay.keysL + lay.keysR) / 2, getHeight() * .48f, p);
        }
        if (lay.wide && lay.hasPad) {
            p.setColor(has(DIVIDER) ? col.text : col.line);
            float x = (lay.divL + lay.divR) / 2, y = (lay.padT + lay.padB) / 2;
            round(c, x - 2 * d, y - 22 * d, x + 2 * d, y + 22 * d, 2 * d);
            if (lay.split) {
                x = (lay.div2L + lay.div2R) / 2;
                round(c, x - 2 * d, y - 22 * d, x + 2 * d, y + 22 * d, 2 * d);
            }
        }
        if (lay.hasPad) drawPad(c);
        if (lay.bar) drawBar(c);
        if (has(GLIDE)) drawTrail(c);
        if (sliding()) drawShade(c);
        bubble.drawInside(c);
    }

    /** Amber, dark enough to read on the light theme. */
    private int amber() { return col.lightBar ? 0xFF8A5200 : 0xFFF2B84B; }

    private void drawOff(Canvas c, float x, float y, float s, int behind) {
        p.setColor(amber());
        Icons.draw(c, p, Key.PAD, x, y, s, false);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setColor(behind); p.setStrokeWidth(s * .55f);
        c.drawLine(x - s * 1.1f, y + s * 1.1f, x + s * 1.1f, y - s * 1.1f, p);
        p.setColor(amber()); p.setStrokeWidth(s * .2f);
        c.drawLine(x - s * 1.1f, y + s * 1.1f, x + s * 1.1f, y - s * 1.1f, p);
        p.setStrokeCap(Paint.Cap.BUTT);
    }

    /** Stands where the pad would be while the pointer has no accessibility access. */
    private void drawBar(Canvas c) {
        float x = (lay.barL + lay.barR) / 2, y = (lay.barT + lay.barB) / 2;
        int back = has(BAR) ? col.pressed : col.pad;
        p.setColor(amber() & 0xFFFFFF | 0x99000000);
        round(c, lay.barL, lay.barT, lay.barR, lay.barB, 12 * d);
        p.setColor(0xFF000000 | back);
        round(c, lay.barL + d, lay.barT + d, lay.barR - d, lay.barB - d, 11 * d);
        p.setTypeface(medium); p.setTextAlign(Paint.Align.LEFT); p.setTextSize(13 * d);
        String s = "Trackpad off";
        float w = p.measureText(s), room = lay.barB - lay.barT - 46 * d;
        if (w > room) { p.setTextSize(13 * d * room / w); w = room; }
        float top = y - (w + 28 * d) / 2;
        drawOff(c, x, top + 9 * d, 8 * d, 0xFF000000 | back);
        p.setColor(amber());
        c.save();
        c.rotate(90, x, top + 28 * d);
        c.drawText(s, x, top + 28 * d - (p.ascent() + p.descent()) / 2, p);
        c.restore();
    }

    /** Says why the trackpad is off, in the top row, until the next key. */
    private void notice(boolean on) {
        if (lay.notice == on) return;
        lay.notice = on;
        relayout();
    }

    private void drawNotice(Canvas c, Key k, boolean down) {
        p.setTypeface(k.code == Key.TURN_ON ? medium : normal);
        float y = (k.t + k.b) / 2;
        if (k.code == Key.TURN_ON) {
            p.setColor(down ? col.pressed : amber());
            round(c, k.l, k.t, k.r, k.b, (k.b - k.t) / 2);
            p.setColor(down ? col.text : col.lightBar ? 0xFFFFFFFF : 0xFF16171A);
            p.setTextAlign(Paint.Align.CENTER); p.setTextSize(13 * d);
            c.drawText(k.text, (k.l + k.r) / 2, y - (p.ascent() + p.descent()) / 2, p);
            return;
        }
        p.setColor(col.fn);
        round(c, k.l, k.t, k.r, k.b, (k.b - k.t) / 2);
        drawOff(c, k.l + 20 * d, y, 7.5f * d, 0xFF000000 | col.fn);
        p.setColor(col.text);
        p.setTextAlign(Paint.Align.LEFT); p.setTextSize(14 * d);
        String s = "Trackpad is off. It needs accessibility access.";
        float w = p.measureText(s), fit = k.r - k.l - 52 * d;
        if (w > fit) p.setTextSize(14 * d * fit / w);
        c.drawText(s, k.l + 38 * d, y - (p.ascent() + p.descent()) / 2, p);
    }

    /** The strip at the right edge of the pad, which scrolls. */
    private void drawStrip(Canvas c, float off, float r) {
        float sl = lay.stripL + off, st = lay.gripB + 4 * d, sb = lay.buttonsT - 8 * d, sx = (sl + r) / 2;
        if (has(STRIP)) { p.setColor(col.fn == col.pad ? col.line : col.key); round(c, sl + 4 * d, st, r - 5 * d, sb, 9 * d); }
        else { p.setColor(col.line); c.drawRect(sl, st + 4 * d, sl + d, sb - 2 * d, p); }
        p.setColor(has(STRIP) ? col.text : col.dim);
        Icons.draw(c, p, Key.UP_SMALL, sx, st + 14 * d, 5 * d, false);
        Icons.draw(c, p, Key.HIDE, sx, sb - 14 * d, 5 * d, false);
    }

    /** While the space bar moves the cursor, the whole keyboard is in shadow. White on black reads well over every theme. */
    private void drawShade(Canvas c) {
        p.setStyle(Paint.Style.FILL);
        p.setColor(col.lightBar ? 0xB0000000 : 0xC4000000);
        c.drawRect(0, 0, getWidth(), getHeight(), p);
        float x = getWidth() / 2f, y = lay.height * .4f;
        p.setColor(0xF01A1A1C);                  // a plate under the words, so no letters show through
        round(c, x - 98 * d, y - 56 * d, x + 98 * d, y + 64 * d, 20 * d);
        p.setColor(0xFFFFFFFF);
        p.setTextAlign(Paint.Align.CENTER);
        p.setTypeface(medium); p.setTextSize(22 * d);
        c.drawText("Cursor", x, y, p);
        float side = p.measureText("Cursor") / 2 + 30 * d;
        Icons.draw(c, p, Key.LEFT, x - side, y - 8 * d, 9 * d, false);
        Icons.draw(c, p, Key.RIGHT, x + side, y - 8 * d, 9 * d, false);
        Icons.draw(c, p, Key.UP, x, y - 38 * d, 9 * d, false);
        Icons.draw(c, p, Key.DOWN, x, y + 47 * d, 9 * d, false);
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xFFD0D0D4);
        p.setTypeface(normal); p.setTextSize(15 * d);
        c.drawText("Swipe to move", x, y + 26 * d, p);
    }

    /** A finger is moving the cursor. */
    private boolean sliding() {
        for (int i = 0; i < MAX; i++) if (target[i] == KEY && slides[i]) return true;
        return false;
    }

    private void round(Canvas c, float l, float t, float r, float b, float rad) {
        box.set(l, t, r, b);
        c.drawRoundRect(box, rad, rad, p);
    }

    /** Halfway between two colours. */
    private static int mix(int a, int b) {
        return 0xFF000000 | ((a >> 16 & 255) + (b >> 16 & 255)) / 2 << 16 | ((a >> 8 & 255) + (b >> 8 & 255)) / 2 << 8 | ((a & 255) + (b & 255)) / 2;
    }

    private boolean has(int t) { for (int x : target) if (x == t) return true; return false; }

    private void drawKey(Canvas c, Key k) {
        boolean down = k == flash;
        for (Key x : keys) if (x == k) down = true;
        if (k.code == Key.GAP) return;
        if (k == hover) {
            p.setColor(col.text);
            round(c, k.l - 1.5f * d, k.t - 1.5f * d, k.r + 1.5f * d, k.b + 1.5f * d, 8.5f * d);
        }
        if (k.card()) { drawCard(c, k, down); return; }
        if (k.word()) { drawWord(c, k, down); return; }
        if (k.fact()) { drawFact(c, k, down); return; }
        if (k.hit()) { drawHit(c, k, down); return; }
        if (k.code == Key.OFF_TEXT || k.code == Key.TURN_ON) { drawNotice(c, k, down); return; }
        int state = k.code == Key.SHIFT ? host.shiftState() : k.code == Key.CAPS ? (host.shiftState() == 2 ? 2 : 0) : k.code == Key.CTRL ? host.ctrlState()
                : k.code == Key.ALT ? host.altState() : k.code == Key.WIN ? host.winState()
                : k.code == Key.PAD && lay.padOpen || k.code == Key.TERM && lay.term ? 1 : 0;
        boolean cat = k.category();
        if (cat && emoji.ready() && emoji.category() == k.code - Key.CAT) state = 1;
        // In the soft theme a single Shift only fills its arrow, so it does not flash at every new sentence.
        boolean on = state > 0 && !cat && !(col.soft && k.code == Key.SHIFT && state == 1);
        boolean blue = col.accent != 0 && (on || k.code == Key.ENTER);
        boolean punct = col.soft && k.code == Key.TEXT && k.hint == null && lay.page == BoardLayout.LETTERS
                && (k.text.equals(".") || k.text.equals("@") || k.text.equals(lay.commaKey));
        boolean bare = col.soft && k.tool && !down && !on;
        if (cat && !down) {              // the category you are in gets a quiet background
            if (state > 0) { p.setColor(col.key); round(c, k.l, k.t, k.r, k.b, 7 * d); }
        } else if (!bare) {
            p.setColor(down ? col.pressed : blue ? col.accent : on ? col.text : k.tool && col.chip != 0 ? col.chip : k.special() || punct ? col.fn : col.key);
            boolean pill = k.tool && col.chip != 0 || col.soft && (k.code == Key.ENTER || k.code == Key.SYMBOLS || k.code == Key.ABC || k.tool);
            round(c, k.l, k.t, k.r, k.b, pill ? Math.min(k.b - k.t, k.r - k.l) / 2 : 7 * d);
        }
        int ink = down ? col.text : blue ? col.accentInk : on ? col.bg : col.text;
        float x = (k.l + k.r) / 2, y = (k.t + k.b) / 2, h = k.b - k.t;
        p.setColor(ink);
        if (state == 2) round(c, x - 7 * d, k.b - 5 * d, x + 7 * d, k.b - 3 * d, d);
        if (k.code == Key.SPACE) return;
        if (k.text.isEmpty()) {
            // Unfolded, this key sits beside Android's own down arrow, so show what it really opens.
            Icons.draw(c, p, k.code == Key.HIDE && lay.wide ? Key.PAD : k.code, x, y, Math.min(8.5f * d, h * .27f), k.code == Key.SHIFT && state > 0);
            return;
        }
        String s = k.code == Key.TEXT ? typed(k) : k.text;
        boolean one = k.code == Key.TEXT && k.text.length() == 1;
        float size = one ? Math.min((lay.page == BoardLayout.NUMS ? 27 : lay.wide ? 22 : 23) * d, h * .52f) : cat ? Math.min(17 * d, h * .42f) : Math.min(13 * d, h * .44f);
        p.setTypeface(one ? normal : medium);
        p.setTextAlign(Paint.Align.CENTER);
        p.setTextSize(size);
        float fit = (k.r - k.l) * .92f, tw = p.measureText(s);
        if (tw > fit) p.setTextSize(size * fit / tw);
        c.drawText(s, x, y - (p.ascent() + p.descent()) / 2, p);
        if (k.hint != null && h > 30 * d) {
            p.setColor(lay.wide ? col.dim : mix(col.dim, col.text));
            p.setTextSize((lay.wide ? 9.5f : 12) * d);
            c.drawText(s.equals(k.hint) ? k.text : k.hint, k.r - 7 * d, k.t + (lay.wide ? 11 : 12.5f) * d, p);
        }
    }

    private void drawPad(Canvas c) {
        float off = has(GRIP) && !lay.panel ? gripNow - gripFrom : 0;
        float l = lay.padL + off, r = lay.padR + off, t = lay.padT, b = lay.padB, x = (l + r) / 2;
        p.setColor(has(GRIP) ? col.text : col.line);
        round(c, l, t, r, b, 14 * d);
        p.setColor(col.pad);
        round(c, l + d, t + d, r - d, b - d, 13 * d);
        p.setTextAlign(Paint.Align.CENTER);
        p.setTypeface(medium);
        if (lay.gripB > t) {
            p.setColor(has(GRIP) ? col.text : col.dim);
            float g = !lay.panel || !lay.mini ? x : lay.sizeRight ? (l + r - 88 * d) / 2 : x;
            round(c, g - 16 * d, t + 11 * d, g + 16 * d, t + 14 * d, 1.5f * d);
        }
        if (lay.panel) {
            p.setColor(col.dim);
            p.setStrokeWidth(1.6f * d);
            float cx = r - 20 * d, cy = t + 18 * d, a = 4.5f * d;
            c.drawLine(cx - a, cy - a, cx + a, cy + a, p);
            c.drawLine(cx - a, cy + a, cx + a, cy - a, p);
            // The resize corner: an arrow both ways, from corner to corner.
            p.setColor(has(SIZE) ? col.text : col.dim);
            float m = lay.sizeRight ? 1 : -1, q = 4.5f * d;
            cx = lay.sizeRight ? r - 62 * d : l + 21 * d; a = 5.5f * d;
            c.drawLine(cx + m * a, cy - a, cx - m * a, cy + a, p);
            c.drawLine(cx + m * a, cy - a, cx + m * (a - q), cy - a, p); c.drawLine(cx + m * a, cy - a, cx + m * a, cy - a + q, p);
            c.drawLine(cx - m * a, cy + a, cx - m * (a - q), cy + a, p); c.drawLine(cx - m * a, cy + a, cx - m * a, cy + a - q, p);
        }
        if (!host.pointerReady()) {
            p.setColor(col.text); p.setTextSize(15 * d);
            c.drawText("Turn on the pointer", x, (t + b) / 2 - 2 * d, p);
            p.setColor(col.dim); p.setTextSize(12.5f * d);
            c.drawText("Tap here to set it up", x, (t + b) / 2 + 18 * d, p);
            return;
        }
        if (!lay.panel || !lay.mini) drawStrip(c, off, r);
        String[] names = !lay.panel ? new String[]{"Click", "Hold"} : lay.mini ? new String[]{"Back", "Keys"} : new String[]{"Back", "Click", "Hold", "Keys"};
        float w = (r - l) / names.length, bt = lay.buttonsT;
        p.setColor(col.line);
        c.drawRect(l + d, bt, r - d, bt + d, p);
        for (int i = 0; i < names.length; i++) {
            float bl = l + i * w;
            int which = button(i);
            boolean down = which == 0 ? has(BACK) : which == 3 ? has(KEYS) : pad.button() == which;
            if (down) {
                p.setColor(col.pressed);
                round(c, bl + 4 * d, bt + 5 * d, bl + w - 4 * d, b - 4 * d, 9 * d);
            }
            if (i > 0) { p.setColor(col.line); c.drawRect(bl, bt + 10 * d, bl + d, b - 10 * d, p); }
            p.setColor(down ? col.text : col.dim);
            p.setTextSize(13 * d);
            c.drawText(names[i], bl + w / 2, (bt + b) / 2 - (p.ascent() + p.descent()) / 2, p);
        }
    }

    // ---- the mouse pointer on our own keys ----

    private Key hover, flash;
    private final Runnable unflash = new Runnable() { public void run() { bubble.release(flash); flash = null; invalidate(); } };

    private Key pointed(float x, float y) {
        if (x < 0 || y < 0 || x >= getWidth() || y >= getHeight() || lay.inPad(x, y) || lay.inDivider(x, y)) return null;
        Key k = lay.keyAt(x, y);
        if (k == null || k.code == Key.GAP) return null;
        // Beside the tools at the very bottom are Android's own icons, so be exact there.
        return y > getHeight() - lay.low && (x < k.l || x > k.r) ? null : k;
    }

    /** Lights up the key under the pointer. */
    void hoverAt(float x, float y) {
        Key k = pointed(x, y);
        if (k != hover) { hover = k; invalidate(); }
    }

    void hoverOff() { if (hover != null) { hover = null; invalidate(); } }

    void lowPressed(float x, float y) { removeCallbacks(unflash); flash = pointed(x, y); invalidate(); }

    void lowReleased() { unflash.run(); }

    /** The pointer clicked here. True if that was ours to handle, false if the phone should get the touch. */
    boolean pointerPress(float x, float y, boolean held) {
        if (x < 0 || y < 0 || x >= getWidth() || y >= getHeight()) return false;
        if (emojiPage() && emoji.inside(x, y)) {
            String e = emoji.choosing() ? emoji.pickTone(x, y) : emoji.at(x, y);
            if (e != null && !(held && emoji.openTones(e, x, y))) { buzz(); host.onEmoji(e); }
            invalidate();
            return true;
        }
        Key k = pointed(x, y);
        if (k == null) return y <= getHeight() - lay.low;   // the pad must never click itself
        flash = k;
        removeCallbacks(unflash);
        postDelayed(unflash, 130);
        buzz();
        pop(k, held && k.hint != null ? k.hint : typed(k));
        Clip q = clipOf(k);
        if (held && k.hint != null) host.onText(k.hint);
        else if (held && picks(k)) host.onKeyboards();
        else if (held && k.code == Key.SETTINGS) host.onKey(Key.TERM);
        else if (held && k.code == Key.PAD) host.onKey(Key.HIDE);
        else if (held && k.card() && k.code != Key.CHIP) { if (q != null) host.onClipHeld(q); }
        else fire(k);
        invalidate();
        return true;
    }

    // ---- touch ----

    @Override public boolean onTouchEvent(MotionEvent e) {
        int a = e.getActionMasked(), i = e.getActionIndex();
        long t = e.getEventTime();
        switch (a) {
            case MotionEvent.ACTION_DOWN:
                cancelAll();
                getLocationOnScreen(loc);
                if (host.isOwnTouch(loc[0] + e.getX(), loc[1] + e.getY())) return false; // our own click landed on us
                down(e.getPointerId(0), e.getX(0), e.getY(0), t);
                grab(e, 0);
                break;
            case MotionEvent.ACTION_POINTER_DOWN:
                down(e.getPointerId(i), e.getX(i), e.getY(i), t);
                grab(e, i);
                break;
            case MotionEvent.ACTION_MOVE:
                for (int n = 0; n < e.getPointerCount(); n++) {
                    int id = e.getPointerId(n);
                    if (id >= MAX) continue;
                    if (target[id] == EMO) emoMove(id, e.getY(n), t);
                    else if (target[id] == PAD || target[id] == STRIP) pad.move(id, e.getX(n), e.getY(n), t);
                    else if (target[id] == GRIP) {
                        if (lay.panel) host.onDragPad(1, rawX(e, n), rawY(e, n));
                        else { gripNow = e.getX(n); invalidate(); }
                    }
                    else if (target[id] == SIZE) host.onSizePad(1, rawX(e, n), rawY(e, n));
                    else if (target[id] == DIVIDER) divide(e.getX(n));
                    else if (target[id] == GLIDE || target[id] == KEY && !used[id] && letter(keys[id])) glideMove(id, e, n);
                    else if (target[id] == KEY && keys[id].code == Key.SPACE) slide(id, e.getX(n), e.getY(n));
                    else if (target[id] == KEY && !used[id] && keys[id].swipe && Math.abs(e.getX(n) - startX[id]) > 28 * d) {
                        used[id] = true; stop(id);
                        turn(e.getX(n) < startX[id] ? 1 : -1);
                    }
                }
                break;
            case MotionEvent.ACTION_POINTER_UP:
                up(e.getPointerId(i), e.getX(i), e.getY(i), t, false);
                break;
            case MotionEvent.ACTION_UP:
                up(e.getPointerId(0), e.getX(0), e.getY(0), t, true);
                break;
            case MotionEvent.ACTION_CANCEL:
                cancelAll();
                break;
        }
        return true;
    }

    /** Screen position of any finger. It stays right while the pad itself is moving under it. */
    private static float rawX(MotionEvent e, int n) { return e.getRawX() - e.getX(0) + e.getX(n); }
    private static float rawY(MotionEvent e, int n) { return e.getRawY() - e.getY(0) + e.getY(n); }

    private void grab(MotionEvent e, int n) {
        int id = e.getPointerId(n);
        if (lay.panel && id < MAX && target[id] == GRIP) host.onDragPad(0, rawX(e, n), rawY(e, n));
        if (id < MAX && target[id] == SIZE) host.onSizePad(0, rawX(e, n), rawY(e, n));
    }

    private void down(final int id, float x, float y, long t) {
        if (id >= MAX || sliding()) return;      // the keys are in shadow while the cursor moves
        used[id] = false;
        if (lay.inPad(x, y)) {
            if (y < lay.gripB) {
                if (lay.panel && x > lay.padR - 44 * d) target[id] = CLOSE;
                else if (lay.panel && (lay.sizeRight ? x > lay.padR - 88 * d : x < lay.padL + 44 * d)) { if (!has(SIZE) && !has(GRIP)) target[id] = SIZE; }
                else if (!has(GRIP) && !has(SIZE)) { target[id] = GRIP; gripFrom = gripNow = x; }
            } else if (!host.pointerReady()) target[id] = SETUP;
            else if (y >= lay.buttonsT) {
                int n = lay.panel && !lay.mini ? 4 : 2;
                int which = button(Math.min(n - 1, (int) ((x - lay.padL) * n / (lay.padR - lay.padL))));
                if (which == 0) target[id] = BACK;
                else if (which == 3) target[id] = KEYS;
                else { target[id] = BUTTON; pad.buttonDown(which, id); }
                buzz();
            } else if (x >= lay.stripL && !has(PAD) && !has(STRIP) && pad.button() == PadGesture.NONE) { target[id] = STRIP; pad.stripDown(id, x, y, t); }
            else { target[id] = PAD; pad.down(id, x, y, t); }
            invalidate();
            return;
        }
        if (emojiPage() && emoji.inside(x, y)) { if (!has(EMO)) emoPress(id, x, y, t); invalidate(); return; }
        if (lay.inBar(x, y)) { target[id] = BAR; buzz(); invalidate(); return; }
        if (lay.inDivider(x, y)) { if (!has(DIVIDER)) target[id] = DIVIDER; invalidate(); return; }
        final Key k = lay.keyAt(x, y);
        if (k == null) return;
        for (int n = 0; n < MAX; n++) if (target[n] == GLIDE) glideEnd(n);
        // Fast typing: the next key lands before the last one lifts, so finish the earlier one first.
        for (int n = 0; n < MAX; n++) if (target[n] == KEY && !used[n]) { fire(keys[n]); used[n] = true; stop(n); }
        // Firing can change the page, so look the key up again.
        final Key now = lay.keyAt(x, y);
        if (now == null || now.code == Key.GAP || now.code == Key.OFF_TEXT) return;
        target[id] = KEY; keys[id] = now; startX[id] = x; startY[id] = y; slides[id] = false;
        if (letter(now)) glideFrom(x, y);
        buzz();
        if (sound) KeySound.play(getContext(), now.code);
        pop(now, typed(now));
        if (now.repeats() && now.swipe) {      // wait, as this may become a swipe
            timer(id, 380, new Runnable() { public void run() { if (keys[id] == now) { used[id] = true; fire(now); timer(id, 45, this); } } });
        } else if (now.code == Key.SETTINGS || now.code == Key.PAD) {     // held: terminal mode, or just the small pad
            timer(id, 500, new Runnable() { public void run() { used[id] = true; buzz(); host.onKey(now.code == Key.PAD ? Key.HIDE : Key.TERM); } });
        } else if (now.repeats()) {
            fire(now); used[id] = true;
            timer(id, 380, new Runnable() { public void run() { if (keys[id] == now) { fire(now); timer(id, 45, this); } } });
        } else if (now.hint != null) {
            timer(id, 330, new Runnable() { public void run() { used[id] = true; buzz(); pop(now, now.hint); host.onText(now.hint); invalidate(); } });
        } else if (now.card()) {
            final Clip q = clipOf(now);
            if (now.code != Key.CHIP && q != null) timer(id, 500, new Runnable() { public void run() { used[id] = true; buzz(); host.onClipHeld(q); } });
        } else if (picks(now)) {
            timer(id, 500, new Runnable() { public void run() { used[id] = true; buzz(); host.onKeyboards(); } });
        }
        invalidate();
    }

    private void up(int id, float x, float y, long t, boolean last) {
        if (id < MAX) {
            int was = target[id];
            Key k = keys[id];
            boolean done = used[id];
            stop(id);
            if (was == GLIDE) path.add(x, y);
            target[id] = FREE; keys[id] = null;
            if (was == KEY) bubble.release(k);
            if (was == KEY && !done) fire(k);
            else if (was == GLIDE) glideEnd(id);
            else if (was == EMO) emoUp(id, x, y, t, done);
            else if (was == GRIP) dropGrip();
            else if (was == SIZE) host.onSizePad(2, 0, 0);
            else if (was == DIVIDER) host.onRatio(lay.split, lay.split ? lay.midRatio : lay.ratio);
            else if (was == SETUP) host.openSetup();
            else if (was == BAR) { if (lay.inBar(x, y)) notice(!lay.notice); }
            else if (was == CLOSE) host.onClose();
            else if (was == BACK) host.onBack();
            else if (was == KEYS) host.onKeys();
        }
        pad.up(id, t, last);
        invalidate();
    }

    /** What the pad's n-th button is: 0 Back, 1 Click, 2 Hold, 3 Keys. */
    private int button(int n) { return !lay.panel ? n + 1 : lay.mini ? n * 3 : n; }

    private void dropGrip() {
        if (lay.panel) { host.onDragPad(2, 0, 0); return; }
        float dx = gripNow - gripFrom;
        if (Math.abs(dx) < 10 * d) lay.pos = (lay.pos + 1) % 3;               // a tap goes left, middle, right
        else {
            float at = ((lay.padL + lay.padR) / 2 + dx) / getWidth();
            lay.pos = at < .36f ? BoardLayout.LEFT : at > .64f ? BoardLayout.RIGHT : BoardLayout.MIDDLE;
        }
        relayout();
        host.onPadMoved(lay.pos);
    }

    private void divide(float x) {
        if (lay.split) {
            float r = 2 * Math.abs(x - (lay.padL + lay.padR) / 2) / getWidth();
            lay.midRatio = Math.max(BoardLayout.MIN_MID, Math.min(BoardLayout.MAX_MID, r));
            relayout();
            return;
        }
        float r = (lay.pos == BoardLayout.LEFT ? x : getWidth() - x) / getWidth();
        lay.ratio = Math.max(BoardLayout.MIN_RATIO, Math.min(BoardLayout.MAX_RATIO, r));
        relayout();
    }

    private void fire(Key k) {
        if (k.code == Key.HIDE && lay.bar) { notice(true); return; }      // just the trackpad, please, but there is none
        notice(false);
        if (k.code == Key.MODE && !SplitActivity.WORKS) { host.onKey(Key.FLOAT); return; }      // nothing to choose from
        if (k.code == Key.MODE || lay.modes) { lay.modes = k.code == Key.MODE; relayout(); if (lay.modes) return; }
        if (k.code == Key.OFF_X) return;
        if (k.code == Key.TURN_ON) { host.openSetup(); return; }
        if (k.code == Key.TEXT) host.onText(typed(k));
        else if (k.code == Key.NEXT) turn(1);
        else if (k.category()) { removeCallbacks(glide); emoSpeed = 0; emoji.jump(k.code - Key.CAT); }
        else if (k.card()) { Clip q = clipOf(k); if (q != null) host.onClip(q); }
        else if (k.word()) host.onWord(k.code - Key.WORD);
        else if (k.fact()) host.onFact(k.code - Key.FACT);
        else if (k.hit()) { int n = k.code - Key.HIT; if (n < near.size()) host.onHit(near.get(n)); }
        else host.onKey(k.code);
    }

    /** Holding this key shows the phone's keyboards: the emoji key, and the hide key where a layout may have no emoji key. */
    private boolean picks(Key k) { return k.code == Key.EMOJI || k.code == Key.CLOSE && (lay.term || lay.page == BoardLayout.NUMS); }

    /**
     * A finger sliding from the space bar moves the cursor, one place for every 10 dp and one line for every 28 dp.
     * Each step starts the count for the other direction again, so a slanted slide along a line stays on that line.
     */
    private void slide(int id, float x, float y) {
        float place = 10 * d, line = 28 * d;
        if (!slides[id]) {
            boolean along = Math.abs(x - startX[id]) >= 18 * d;
            if (used[id] || !along && Math.abs(y - startY[id]) < line) return;
            slides[id] = used[id] = true;
            buzz();
            invalidate();
            stop(id);
            if (along) startX[id] += Math.signum(x - startX[id]) * 8 * d;      // so the first step comes at once
        }
        while (Math.abs(x - startX[id]) >= place) {
            boolean right = x > startX[id];
            startX[id] += right ? place : -place;
            startY[id] = y;
            host.onCursor(right ? Key.RIGHT : Key.LEFT);
            tick();
        }
        while (Math.abs(y - startY[id]) >= line) {
            boolean down = y > startY[id];
            startY[id] += down ? line : -line;
            startX[id] = x;
            host.onCursor(down ? Key.DOWN : Key.UP);
            tick();
        }
    }

    /** The next or previous set of extra keys. */
    private void turn(int by) { int n = lay.extras(); lay.extra = (lay.extra + by + n) % n; relayout(); }

    private void timer(int id, long ms, Runnable r) { timers[id] = r; postDelayed(r, ms); }

    private void stop(int id) { if (timers[id] != null) { removeCallbacks(timers[id]); timers[id] = null; } }

    private void cancelAll() {
        if (lay.panel && has(GRIP)) host.onDragPad(2, 0, 0);
        if (has(SIZE)) host.onSizePad(3, 0, 0);
        emoDown = null; emoDrag = false; emoSpeed = 0;
        for (int i = 0; i < MAX; i++) { stop(i); target[i] = FREE; keys[i] = null; }
        bubble.hideNow();
        pad.cancel();
        invalidate();
    }

    /** A lighter tap than a key, for each place the cursor moves. */
    private void tick() {
        if (haptic) performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
    }

    private void buzz() { if (haptic) performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP); }
}
