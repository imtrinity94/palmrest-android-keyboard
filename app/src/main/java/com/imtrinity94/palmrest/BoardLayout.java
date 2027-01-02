package com.imtrinity94.palmrest;

import java.util.ArrayList;
import java.util.List;

/** Works out where the keys and the trackpad go for a given size. No Android code in here. */
final class BoardLayout {
    static final int LETTERS = 0, SYMBOLS = 1, MORE = 2, EMOJI = 3, CLIPS = 4, NUMS = 5, CARDS = 6;
    static final int NUMBER = 1, PHONE = 2, DATE = 3;   // kinds of boxes that only take numbers
    static final int LEFT = 0, MIDDLE = 1, RIGHT = 2;
    static final float MIN_MID = 0.22f, MAX_MID = 0.40f, LEFT_UNITS = 5.75f, RIGHT_UNITS = 6, UNITS = 11;
    static final float LOW_MIN_DP = 36, LOW_SIDE_DP = 80, WIDE_DP = 560, STRIP_DP = 44, TOP_DP = 38, TOOL_DP = 72, BAR_DP = 40, NUM_DP = 104, MIN_RATIO = 0.24f, MAX_RATIO = 0.50f;

    private static final String DIGITS = "1234567890";
    private static final String[] ABC = {"qwertyuiop", "asdfghjkl", "zxcvbnm"};
    private static final String[] HINTS = {"%\\|=[]<>{}", "@#\u20B9_&-+()", "*\"':;!?"};
    private static final String[] SYM = {"@#\u20B9_&-+()/", "%^={}[]<>\\", "*\"':;!?"};
    private static final String[] SYM2 = {"~`|\u2022\u221A\u03C0\u00F7\u00D7\u00A7\u2206",
            "$\u20AC\u00A3\u00A5\u00A2\u00B0\u00A9\u00AE\u2122\u2713", "\u00AB\u00BB\u2026\u2014\u2013\u00B1\u2248"};
    // in
    float width, height, density = 1;
    int page = LETTERS;
    int numbers;              // what the box takes, if it only takes numbers: NUMBER, PHONE or DATE
    int pos = RIGHT;          // where the pad sits when unfolded
    boolean term;             // terminal mode: a PC layout when unfolded, two rows of extra keys on a narrow screen
    int extra;                // which set of extra keys shows on a narrow screen
    boolean mini;             // the small pad shrunk to just Back and Keys
    boolean sizeRight;        // its resize corner is beside the close button, as the pad stands on the left
    boolean padOpen, panel, floating; // floating: the whole keyboard shown without a text box
    float ratio = 0.36f, midRatio = 0.30f;
    boolean blocked;          // the pointer has no accessibility access, so an unfolded pad would be no use
    boolean fixed;            // this keyboard cannot float or split the screen, so there is no key for it
    boolean modes;            // the tools row asks where the keyboard should go
    float roof;               // narrow: a trackpad this high stands above the keys
    boolean notice;           // the top row says why the trackpad is off
    boolean strip;            // offer the newest copied thing above the keys
    int facts;                // the user's own details that fit this box, up to 3. They take the place of the tools row too
    int wordCount;            // suggested words right now, up to 3. While there are any, they take the place of the tools row
    int near;                 // emoji that go with the word being typed, up to 8. They sit beside the suggested words, or have the row to themselves
    boolean glide;            // a finger sliding over the letters writes a word
    int clipCount, clipFrom;
    float low;                // height of the system strip under the keys, if we may draw there
    String commaKey = ",";

    // out
    final List<List<Key>> rows = new ArrayList<List<Key>>();
    boolean wide, hasPad;
    boolean covers;                 // the pad is in the letters' place
    boolean bar;                    // a thin bar stands where the pad would be, and the keys have the rest
    float barL, barT, barR, barB;
    boolean pc;                     // the PC layout is showing, where Shift types the small character on a key
    private float leftUnits, rightUnits;
    private float gapX, gapY;       // half the room between keys
    /** Narrow screens: how the height is shared by the five rows, and how much of a row is room between keys. As on Gboard. */
    private static final float[] SHARE = {.93f, 1, 1, 1, 1.04f};
    private static final float ROOM = .163f, SIDE_DP = 1.9f, NARROW_GAP_DP = 2.7f;
    float padL, padT, padR, padB, gripB, buttonsT, stripL, divL, divR, div2L, div2R;
    boolean split;                  // the pad is in the middle and the keys are in two halves
    private float innerL, innerR;   // where the halves end
    float keysL, keysR;
    float emoL, emoT, emoR, emoB;   // the scrolling emoji list
    float lowL, lowT, lowR, lowB;   // where the tools in the strip are

    void build() {
        rows.clear();
        float d = density, pad = 5 * d;
        wide = !panel && width >= WIDE_DP * d;
        bar = wide && blocked;
        boolean roofed = roof > 0 && !wide && !panel;
        hasPad = panel || roofed || (wide ? !bar : padOpen);
        covers = hasPad && !wide && !roofed;
        pc = term && wide;
        if (pc && (page == SYMBOLS || page == MORE)) page = LETTERS;   // everything is on one page there
        leftUnits = pc ? 7 : LEFT_UNITS; rightUnits = pc ? 9 : RIGHT_UNITS;
        keysL = wide || panel ? pad : SIDE_DP * d; keysR = width - keysL;
        gapX = (wide || panel ? 2.5f : NARROW_GAP_DP) * d; gapY = 3 * d;
        divL = divR = div2L = div2R = -1;
        // Emoji, copied things and the number pad need one area, so there the pad waits on the right.
        split = hasPad && wide && pos == MIDDLE && page != EMOJI && page != CLIPS && page != NUMS;
        float top = 6 * d, bottom = height - (low > 0 ? low + 2 * d : 6 * d);
        boolean lowRow = hasLowRow();

        if (panel) {
            setPad(pad, top, width - pad, bottom, true);
            return;
        }
        if (roofed) { setPad(pad, top, width - pad, top + roof - 8 * d, false); top += roof; }
        if (bar) {
            boolean left = pos == LEFT;
            barT = top; barB = bottom;
            barL = left ? pad : width - pad - BAR_DP * d; barR = barL + BAR_DP * d;
            if (left) keysL = barR + 4 * d; else keysR = barL - 4 * d;
        } else if (wide) {
            float w = Math.max(MIN_RATIO, Math.min(MAX_RATIO, ratio)) * width, gap = 14 * d;
            if (split) {
                w = Math.max(MIN_MID, Math.min(MAX_MID, midRatio)) * width;
                float u = (keysR - keysL - w - 2 * gap) / (leftUnits + rightUnits);
                innerL = keysL + leftUnits * u; innerR = keysR - rightUnits * u;
                divL = innerL; divR = innerL + gap; div2L = innerR - gap; div2R = innerR;
                setPad(divR, top + (strip ? STRIP_DP * d : 0), div2L, bottom, true);
            } else if (pos == LEFT) {
                setPad(pad, top, w, bottom, true);
                divL = w; divR = w + gap; keysL = divR;
            } else {
                setPad(width - w, top, width - pad, bottom, true);
                divR = width - w; divL = divR - gap; keysR = divL;
            }
        }
        if (strip) {
            List<Key> s = new ArrayList<Key>();
            s.add(new Key(Key.CHIP, "", null, 8));
            s.add(new Key(Key.CHIP_X, "", null, 1));
            place(s, top, top + STRIP_DP * d, 0);
            top += STRIP_DP * d;
        }
        float lap = lowRow && wide ? 0 : Math.min(TOP_DP * d, (bottom - top) * 0.16f);
        if (term) lap = Math.min(TOP_DP * d, (bottom - top) * 0.13f);
        boolean over = page == NUMS && factsOn();      // the number pad has a row above it only for these
        if (over) lap = Math.min(TOP_DP * d, (bottom - top) * 0.16f);
        else if (page == NUMS && lowRow && !covers) lap = 0;   // just the numbers
        if (lap > 0 && !(pc && lowRow)) { addTopRow(top, top + lap); top += lap; }
        if (term) { if (pc) addFunctionRow(top, top + lap); else addExtraRow(top, top + lap); top += lap; }
        if (lowRow) addLowRow(height - low, height - 12 * d);
        float y = top;
        if (covers) {
            setPad(pad, y + 4 * d, width - pad, bottom, false);
            return;
        }
        if (page == NUMS) {
            List<List<Key>> pad4 = numberRows();
            if (!wide) gapY = 4.2f * d;
            float nh = (bottom - y) / 4f, units = Math.max(4, (keysR - keysL) / (NUM_DP * d));
            for (int i = 0; i < 4; i++) place(pad4.get(i), y + i * nh, y + (i + 1) * nh, units);
            return;
        }
        float h = (bottom - y) / 5f;
        if (page == CLIPS) {
            float ch = h * 4 / 3;
            for (int i = 0; i < CARDS && clipFrom + i < clipCount; i += 2) {
                List<Key> r = new ArrayList<Key>();
                for (int j = i; j < i + 2; j++)
                    r.add(new Key(clipFrom + j < clipCount ? Key.CARD + j : Key.GAP, "", null, 5));
                place(r, y + i / 2 * ch, y + (i / 2 + 1) * ch, 10);
            }
            List<Key> r = new ArrayList<Key>();
            r.add(new Key(Key.ABC, "ABC", null, 1.5f));
            r.add(new Key(Key.CLEAR, "Clear all", null, 2.5f));
            r.add(new Key(Key.OLDER, clipFrom > 0 ? "Newest" : "Older", null, 2.5f));
            r.add(new Key(Key.BACKSPACE, "", null, 1.75f));
            r.add(new Key(Key.ENTER, "", null, 1.75f));
            place(r, y + 4 * h, y + 5 * h, 10);
            return;
        }
        emoL = keysL; emoR = keysR; emoT = y + 2 * d; emoB = y + 4 * h - 2 * d;
        if (page == EMOJI) {
            List<Key> r = new ArrayList<Key>();
            r.add(new Key(Key.ABC, "ABC", null, 1.4f));
            for (int i = 0; i < EmojiGrid.CATS; i++) r.add(new Key(Key.CAT + i, EmojiGrid.ICONS[i], null, .8f));
            r.add(new Key(Key.BACKSPACE, "", null, 1.4f));
            if (wide) r.add(new Key(Key.ENTER, "", null, 1.4f));
            place(r, y + 4 * h, y + 5 * h, 0);
            return;
        }
        boolean laptop = wide;
        List<List<Key>> page5 = pc ? pcRows() : laptop ? laptopRows() : pageRows();
        if (split) {
            for (int i = 0; i < 5; i++) placeSplit(page5.get(i), pc ? PC_HALF[i] : HALF[i] + (page5.get(i).get(0).code == Key.TAB ? 1 : 0), y + i * h, y + (i + 1) * h);
            return;
        }
        if (wide) {
            for (int i = 0; i < 5; i++) place(page5.get(i), y + i * h, y + (i + 1) * h, pc ? PC_UNITS : UNITS);
            return;
        }
        float all = 0;
        for (float s : SHARE) all += s;
        float unit = (bottom - y) / all;
        gapY = unit * ROOM / 2;
        for (int i = 0; i < 5; i++) { place(page5.get(i), y, y + unit * SHARE[i], 10); y += unit * SHARE[i]; }
    }

    boolean hasLowRow() { return !panel && low >= LOW_MIN_DP * density; }

    /** Between Android's two icons and above its home bar. Unfolded: all the tools. Cover: the ones that did not fit on top. */
    private void addLowRow(float t, float b) {
        List<Key> r = new ArrayList<Key>();
        if (modes) modeKeys(r);
        else if (wide && nearOn()) nearKeys(r, NEAR_MOST);
        else if (factsOn() && wide && page != NUMS) factKeys(r);
        else if (wide) tools(r);
        else if (term) {
            r.add(new Key(Key.CLIPS, "", null, 1));
            r.add(new Key(Key.COPY, "Copy", null, 1));
            r.add(new Key(Key.PASTE, "Paste", null, 1));
            r.add(new Key(Key.MIC, "", null, 1));
            r.add(new Key(Key.SETTINGS, "", null, 1));
            r.add(new Key(Key.TERM, "", null, 1));
            addMode(r);
        } else {
            r.add(new Key(Key.CLIPS, "", null, 1));
            r.add(new Key(Key.COPY, "Copy", null, 1));
            r.add(new Key(Key.PASTE, "Paste", null, 1));
            r.add(new Key(page == NUMS && !hasPad ? Key.PAD : Key.SETTINGS, "", null, 1));   // the pad key is on top otherwise
            if (page == NUMS && !hasPad) r.add(new Key(Key.CLOSE, "", null, 1));
            else addMode(r);
        }
        float l = keysL, rt = keysR;
        float sum = 0;
        for (Key k : r) sum += k.weight;
        float side = Math.max(LOW_SIDE_DP * density, (width - sum * TOOL_DP * density) / 2);   // a few keys stay together in the middle
        keysL = side; keysR = width - side;
        for (Key k : r) k.tool = !k.hit();
        place(r, t, b, 0);
        lowL = r.get(0).l; lowR = r.get(r.size() - 1).r; lowT = t; lowB = b;
        keysL = l; keysR = rt;
    }

    private void addMode(List<Key> r) { if (!fixed) r.add(new Key(Key.MODE, "", null, 1)); }

    /** Where the keyboard should go, in place of the row that has the key for it. */
    private void modeKeys(List<Key> r) {
        r.add(new Key(Key.FLOAT, "Float", null, 1.6f));
        r.add(new Key(Key.BESIDE, "Split screen", null, 2.2f));
        r.add(new Key(Key.OFF_X, "", null, .8f));
    }

    private void tools(List<Key> r) {
        if (term) {
            r.add(new Key(Key.HOME, "Home", null, 1.1f));
            r.add(new Key(Key.END, "End", null, 1));
            r.add(new Key(Key.PAGE_UP, "PgUp", null, 1.1f));
            r.add(new Key(Key.PAGE_DOWN, "PgDn", null, 1.1f));
            r.add(new Key(Key.INSERT, "Ins", null, 1));
            r.add(new Key(Key.CLIPS, "", null, 1));
            r.add(new Key(Key.PASTE, "Paste", null, 1.1f));
            r.add(new Key(Key.MIC, "", null, 1));
            r.add(new Key(Key.SETTINGS, "", null, 1));
            r.add(new Key(Key.TERM, "", null, 1));
            addMode(r);
            r.add(new Key(Key.HIDE, "", null, 1));
            r.add(new Key(Key.CLOSE, "", null, 1));
            return;
        }
        r.add(new Key(Key.EMOJI, "", null, 1));
        r.add(new Key(Key.CLIPS, "", null, 1));
        r.add(new Key(Key.CUT, "Cut", null, .8f));
        r.add(new Key(Key.COPY, "Copy", null, .8f));
        r.add(new Key(Key.PASTE, "Paste", null, .8f));
        r.add(new Key(Key.MIC, "", null, 1));
        r.add(new Key(Key.SETTINGS, "", null, 1));
        addMode(r);
        r.add(new Key(Key.HIDE, "", null, 1));
        r.add(new Key(Key.CLOSE, "", null, 1));   // Android's own hide button is not always there
    }

    private static Key function(int n, float weight) { return new Key(Key.F + n, "F" + n, null, weight); }

    /** Terminal mode, unfolded: Esc, F1 to F12 and Delete across the top. */
    private void addFunctionRow(float t, float b) {
        List<Key> r = new ArrayList<Key>();
        r.add(new Key(Key.ESC, "Esc", null, 1.5f));
        for (int i = 1; i <= 12; i++) r.add(function(i, 1));
        r.add(new Key(Key.DELETE, "Del", null, 1.5f));
        if (split) halves(r, 6, t, b, true); else place(r, t, b, 0);
    }

    /** Terminal mode, narrow: the sets of extra keys that take turns in the second row. */
    int extras() { return hasLowRow() ? 4 : 5; }

    private void addExtraRow(float t, float b) {
        List<Key> r;
        int n = extras(), set = (extra % n + n) % n;
        if (set == 0) r = chars("-/|~`\\=_", null);
        else {
            r = new ArrayList<Key>();
            if (set == 1) {
                r.add(new Key(Key.HOME, "Home", null, 1));
                r.add(new Key(Key.END, "End", null, 1));
                r.add(new Key(Key.PAGE_UP, "PgUp", null, 1));
                r.add(new Key(Key.PAGE_DOWN, "PgDn", null, 1));
                r.add(new Key(Key.INSERT, "Ins", null, 1));
                r.add(new Key(Key.DELETE, "Del", null, 1));
                r.add(new Key(Key.WIN, "Win", null, 1));
            } else if (set < 4) for (int i = 1; i <= 6; i++) r.add(function((set - 2) * 6 + i, 1));
            else {
                r.add(new Key(Key.COPY, "Copy", null, 1));
                r.add(new Key(Key.PASTE, "Paste", null, 1));
                r.add(new Key(Key.MIC, "", null, 1));
                r.add(new Key(Key.SETTINGS, "", null, 1));
                r.add(new Key(Key.TERM, "", null, 1));
                addMode(r);
            }
        }
        r.add(new Key(Key.NEXT, (set + 1) + "/" + n, null, r.size() / 8f));
        for (Key k : r) k.swipe = true;
        place(r, t, b, 0);
    }

    private static final float PC_UNITS = 15;
    private static final int[] PC_HALF = {6, 6, 6, 6, 4};
    private static final String[] PC = {"`1234567890-=", "qwertyuiop[]\\", "asdfghjkl;'", "zxcvbnm,./"};
    private static final String[] PC_SHIFT = {"~!@#$%^&*()_+", "          {}|", "         :\"", "       <>?"};

    /** The arrangement of a PC keyboard, 15 units wide, with Up exactly over Down. */
    private List<List<Key>> pcRows() {
        List<List<Key>> out = new ArrayList<List<Key>>();
        for (int i = 0; i < PC.length; i++) {
            List<Key> r = new ArrayList<Key>();
            for (int j = 0; j < PC[i].length(); j++) {
                String up = PC_SHIFT[i].substring(j, j + 1);
                r.add(new Key(Key.TEXT, PC[i].substring(j, j + 1), up.equals(" ") ? null : up, i == 1 && j == 12 ? 1.5f : 1));
            }
            out.add(r);
        }
        out.get(0).add(new Key(Key.BACKSPACE, "", null, 2));
        out.get(1).add(0, new Key(Key.TAB, "Tab", null, 1.5f));
        out.get(2).add(0, new Key(Key.CAPS, "Caps", null, 1.75f));
        out.get(2).add(new Key(Key.ENTER, "", null, 2.25f));
        out.get(3).add(0, new Key(Key.SHIFT, "", null, 2));
        out.get(3).add(new Key(Key.UP, "", null, 1));
        out.get(3).add(new Key(Key.SHIFT, "", null, 2));
        List<Key> r = new ArrayList<Key>();
        r.add(new Key(Key.CTRL, "Ctrl", null, 1.5f));
        r.add(new Key(Key.WIN, "Win", null, 1.25f));
        r.add(new Key(Key.ALT, "Alt", null, 1.25f));
        r.add(new Key(Key.SPACE, " ", null, 7));
        r.add(new Key(Key.LEFT, "", null, 1));
        r.add(new Key(Key.DOWN, "", null, 1));
        r.add(new Key(Key.RIGHT, "", null, 1));
        r.add(new Key(Key.CTRL, "Ctrl", null, 1));
        out.add(r);
        return out;
    }

    private void setPad(float l, float t, float r, float b, boolean grip) {
        padL = l; padT = t; padR = r; padB = b;
        gripB = grip ? t + (panel ? 38 : 28) * density : t;
        buttonsT = panel && mini ? gripB : b - 44 * density;
        stripL = r - 36 * density; // one-finger scrolling, right of this line
    }

    /** Unfolded: the tools, if there is no room below. Cover: arrows and the pad key, or in terminal mode Esc, Tab, Ctrl and Alt too. */
    /** Suggested words use the tools row, so there are none when that row is under the keys, or while the pad covers the letters. */
    private boolean wordsOnTop() { return facts == 0 && wordCount > 0 && !term && (page == LETTERS || page == SYMBOLS || page == MORE) && !covers; }

    /** Details do go under the keys: they show before you type, so nothing changes under a moving finger. */
    private boolean factsOn() { return facts > 0 && !term && (page == LETTERS || page == SYMBOLS || page == MORE || page == NUMS) && !covers; }

    static final int NEAR_MOST = 8;

    /** Emoji for the word being typed or just finished. They go under the keys as well: a tap there never types a letter. */
    private boolean nearOn() { return facts == 0 && near > 0 && !term && (page == LETTERS || page == SYMBOLS || page == MORE) && !covers; }

    /** A row of only emoji, together in the middle. */
    private void nearKeys(List<Key> r, int max) {
        int n = Math.min(near, max);
        float side = (max - n) * .5f;
        r.add(new Key(Key.TOOLS, "", null, 1));
        if (side > 0) r.add(new Key(Key.GAP, "", null, side));
        for (int i = 0; i < n; i++) r.add(new Key(Key.HIT + i, "", null, 1));
        if (side > 0) r.add(new Key(Key.GAP, "", null, side));
        r.add(new Key(Key.GRID, "", null, 1));
    }

    private void factKeys(List<Key> r) {
        int n = Math.max(2, facts);
        for (int i = 0; i < n; i++) r.add(new Key(i < facts ? Key.FACT + i : Key.GAP, "", null, 4));
        r.add(new Key(Key.TOOLS, "", null, 1));        // back to the tools
    }

    private void addTopRow(float t, float b) {
        List<Key> r = new ArrayList<Key>();
        if (bar && notice) {
            r.add(new Key(Key.OFF_TEXT, "", null, 6));
            r.add(new Key(Key.TURN_ON, "Turn on", null, 1.3f));
            r.add(new Key(Key.OFF_X, "", null, .7f));
            r.get(2).tool = true;
            place(r, t, b, 0);
            return;
        }
        if (modes && !hasLowRow()) {
            modeKeys(r);
            for (Key k : r) k.tool = true;
            if (split) halves(r, 1, t, b, true); else place(r, t, b, 0);
            return;
        }
        if (factsOn()) {
            factKeys(r);
            for (Key k : r) k.tool = true;
            if (split) halves(r, 1, t, b, true); else place(r, t, b, 0);
            return;
        }
        if (nearOn() && wordCount == 0) {
            nearKeys(r, wide ? NEAR_MOST : 7);
            for (Key k : r) k.tool = !k.hit();
            if (split) halves(r, r.size() / 2, t, b, true); else place(r, t, b, 0);
            return;
        }
        if (wordsOnTop() && near > 0) {
            r.add(new Key(Key.TOOLS, "", null, .5f));
            for (int n = 0; n < 2; n++) r.add(new Key(n < wordCount ? Key.WORD + n : Key.GAP, "", null, 1.05f));
            for (int n = 0; n < 3; n++) r.add(new Key(n < near ? Key.HIT + n : Key.GAP, "", null, .48f));
            r.add(new Key(Key.GRID, "", null, .5f));
            r.get(0).tool = r.get(r.size() - 1).tool = true;
            if (split) halves(r, 3, t, b, true); else place(r, t, b, 0);
            return;
        }
        if (wordsOnTop()) {
            r.add(new Key(Key.TOOLS, "", null, split ? .3f : .45f));       // back to the tools without finishing the word
            r.get(0).tool = true;
            for (int n : split ? new int[]{0, 1, 2} : new int[]{1, 0, 2}) r.add(new Key(n < wordCount ? Key.WORD + n : Key.GAP, "", null, 1));
            if (split) halves(r, 2, t, b, true); else place(r, t, b, 0);
            return;
        }
        if (wide) tools(r);
        else if (term) {
            r.add(new Key(Key.ESC, "Esc", null, 1));
            r.add(new Key(Key.TAB, "Tab", null, 1));
            r.add(new Key(Key.CTRL, "Ctrl", null, 1));
            r.add(new Key(Key.ALT, "Alt", null, 1));
            r.add(new Key(Key.LEFT, "", null, 1));
            r.add(new Key(Key.UP, "", null, 1));
            r.add(new Key(Key.DOWN, "", null, 1));
            r.add(new Key(Key.RIGHT, "", null, 1));
            if (roof <= 0) r.add(new Key(Key.PAD, "", null, 1));
            r.add(new Key(Key.CLOSE, "", null, 1));
        } else {
            r.add(new Key(Key.LEFT, "", null, 1));
            r.add(new Key(Key.UP, "", null, 1));
            r.add(new Key(Key.DOWN, "", null, 1));
            r.add(new Key(Key.RIGHT, "", null, 1));
            if (!hasLowRow()) {
                r.add(new Key(Key.COPY, "Copy", null, 1));
                r.add(new Key(Key.PASTE, "Paste", null, 1));
                r.add(new Key(Key.SETTINGS, "", null, 1));
                addMode(r);
            }
            r.add(new Key(Key.MIC, "", null, 1));
            if (roof <= 0) r.add(new Key(Key.PAD, "", null, 1));
            r.add(new Key(Key.CLOSE, "", null, 1));
        }
        if (split) {
            for (Key k : r) k.tool = true;
            halves(r, term || wide ? 5 : 4, t, b, true);
            return;
        }
        for (Key k : r) k.tool = true;
        place(r, t, b, 0);
    }

    /**
     * The unfolded arrangement, 11 units wide: letters, digits, arrows, Tab and .com, with Up exactly over Down.
     * Esc, Ctrl and the rest of a laptop's keys are only in terminal mode.
     */
    private List<List<Key>> laptopRows() {
        boolean abc = page == LETTERS;
        String[] src = abc ? ABC : page == SYMBOLS ? SYM : SYM2;
        List<List<Key>> out = new ArrayList<List<Key>>();
        List<Key> r = chars(DIGITS, abc ? "!@#$%^&*()" : null);
        r.add(new Key(Key.TEXT, ".com", null, 1));
        out.add(r);
        r = chars(src[0], abc ? HINTS[0] : null);
        r.add(abc ? new Key(Key.TEXT, "-", "_", 1) : new Key(Key.TEXT, page == SYMBOLS ? "|" : "\u221E", null, 1));
        out.add(r);
        r = chars(src[1], abc ? HINTS[1] : null);
        if (abc) r.add(0, new Key(Key.TAB, "Tab", null, .65f));
        r.add(new Key(Key.ENTER, "", null, abc ? 1.5f : 1));
        out.add(r);
        r = chars(src[2], abc ? HINTS[2] : null);
        r.add(0, abc ? new Key(Key.SHIFT, "", null, 1) : page == SYMBOLS ? new Key(Key.MORE, "~\u20AC\u00B0", null, 1)
                : new Key(Key.SYMBOLS, "?123", null, 1));
        r.add(abc ? new Key(Key.TEXT, "/", "?", 1) : new Key(Key.TEXT, page == SYMBOLS ? "$" : "\u00B5", null, 1));
        r.add(new Key(Key.UP, "", null, 1));
        r.add(new Key(Key.BACKSPACE, "", null, 1));
        out.add(r);
        r = new ArrayList<Key>();
        r.add(abc ? new Key(Key.SYMBOLS, "?123", null, 1) : new Key(Key.ABC, "ABC", null, 1));
        r.add(new Key(Key.TEXT, commaKey, null, 1));
        r.add(new Key(Key.TEXT, "@", null, 1));
        r.add(new Key(Key.SPACE, " ", null, 4));
        r.add(new Key(Key.TEXT, ".", null, 1));
        r.add(new Key(Key.LEFT, "", null, 1));
        r.add(new Key(Key.DOWN, "", null, 1));
        r.add(new Key(Key.RIGHT, "", null, 1));
        out.add(r);
        return out;
    }

    /** A phone's number pad, 4 units wide, with the few signs that suit the box. */
    private List<List<Key>> numberRows() {
        List<List<Key>> out = new ArrayList<List<Key>>();
        List<Key> r = chars("123", null);
        r.add(new Key(Key.BACKSPACE, "", null, 1));
        out.add(r);
        r = chars("456", null);
        if (numbers == DATE) { r.add(new Key(Key.TEXT, "/", null, .5f)); r.add(new Key(Key.TEXT, "-", null, .5f)); }
        else r.add(new Key(Key.TEXT, numbers == PHONE ? "+" : "-", null, 1));
        out.add(r);
        r = chars("789", null);
        if (numbers == NUMBER) r.add(new Key(Key.TEXT, ",", null, 1));
        else {
            r.add(new Key(Key.TEXT, numbers == PHONE ? "*" : ":", null, .5f));
            r.add(new Key(Key.TEXT, numbers == PHONE ? "#" : ".", null, .5f));
        }
        out.add(r);
        r = new ArrayList<Key>();
        r.add(new Key(Key.ABC, "ABC", null, 1));
        r.add(new Key(Key.TEXT, "0", null, 1));
        r.add(numbers == NUMBER ? new Key(Key.TEXT, ".", null, 1) : new Key(Key.SPACE, " ", null, 1));
        r.add(new Key(Key.ENTER, "", null, 1));
        out.add(r);
        return out;
    }

    private List<List<Key>> pageRows() {
        List<List<Key>> out = new ArrayList<List<Key>>();
        String[] src = page == LETTERS ? ABC : page == SYMBOLS ? SYM : SYM2;
        out.add(chars(DIGITS, null));
        out.add(chars(src[0], page == LETTERS ? HINTS[0] : null));
        out.add(chars(src[1], page == LETTERS ? HINTS[1] : null));
        List<Key> r = chars(src[2], page == LETTERS ? HINTS[2] : null);
        r.add(0, page == LETTERS ? new Key(Key.SHIFT, "", null, 1.5f)
                : page == SYMBOLS ? new Key(Key.MORE, "~\u20AC\u00B0", null, 1.5f)
                : new Key(Key.SYMBOLS, "?123", null, 1.5f));
        r.add(new Key(Key.BACKSPACE, "", null, 1.5f));
        out.add(r);
        List<Key> last = new ArrayList<Key>();
        last.add(page == LETTERS ? new Key(Key.SYMBOLS, "?123", null, 1.25f) : new Key(Key.ABC, "ABC", null, 1.25f));
        last.add(new Key(Key.EMOJI, "", null, .9f));
        boolean moved = hasLowRow();         // the clipboard key is in the strip below, which leaves a longer space bar
        if (!moved) last.add(new Key(Key.CLIPS, "", null, .9f));
        last.add(new Key(Key.TEXT, commaKey, null, .9f));
        last.add(new Key(Key.TEXT, "@", null, .9f));
        last.add(new Key(Key.SPACE, " ", null, moved ? 3.9f : 3));
        last.add(new Key(Key.TEXT, ".", null, .9f));
        last.add(new Key(Key.ENTER, "", null, 1.25f));
        out.add(last);
        return out;
    }

    private static List<Key> chars(String s, String hints) {
        List<Key> r = new ArrayList<Key>();
        for (int i = 0; i < s.length(); i++)
            r.add(new Key(Key.TEXT, s.substring(i, i + 1), hints == null ? null : hints.substring(i, i + 1), 1));
        return r;
    }

    /** units = 10 keeps every letter the same width; a shorter row is centred. 0 fills the row. */
    private void place(List<Key> r, float t, float b, float units) {
        float sum = 0;
        for (Key k : r) sum += k.weight;
        float total = Math.max(units, sum), u = (keysR - keysL) / total;
        float x = keysL + (total - sum) * u / 2, gx = gapX, gy = gapY;
        for (Key k : r) {
            k.l = x + gx; k.r = x + k.weight * u - gx; k.t = t + gy; k.b = b - gy;
            x += k.weight * u;
        }
        rows.add(r);
    }

    /** How many keys of each row belong to the left hand. */
    private static final int[] HALF = {5, 5, 5, 5, 4};

    private void placeSplit(List<Key> r, int n, float t, float b) {
        for (int i = 0; i < r.size(); i++) if (r.get(i).code == Key.SPACE) {   // a space bar for each thumb
            r.set(i, new Key(Key.SPACE, " ", null, pc ? 3 : LEFT_UNITS - 3));
            r.add(i + 1, new Key(Key.SPACE, " ", null, pc ? 4 : 2));
            break;
        }
        halves(r, n, t, b, false);
    }

    /** The left half starts at the left edge, the right half ends at the right edge. */
    private void halves(List<Key> r, int n, float t, float b, boolean fill) {
        float gx = 2.5f * density, gy = 3 * density;
        for (int side = 0; side < 2; side++) {
            int from = side == 0 ? 0 : n, to = side == 0 ? n : r.size();
            float l = side == 0 ? keysL : innerR, rt = side == 0 ? innerL : keysR, sum = 0;
            for (int i = from; i < to; i++) sum += r.get(i).weight;
            float u = (rt - l) / (fill ? sum : side == 0 ? leftUnits : rightUnits), x = side == 0 ? l : rt - sum * u;
            for (int i = from; i < to; i++) {
                Key k = r.get(i);
                k.l = x + gx; k.r = x + k.weight * u - gx; k.t = t + gy; k.b = b - gy;
                x += k.weight * u;
            }
        }
        rows.add(r);
    }

    boolean inPad(float x, float y) { return hasPad && x >= padL && x <= padR && y >= padT && y <= padB; }

    boolean inBar(float x, float y) { return bar && y >= barT && y <= barB && (pos == LEFT ? x <= barR + 2 * density : x >= barL - 2 * density); }

    boolean inDivider(float x, float y) { return wide && hasPad && y <= padB && (x >= divL - 4 * density && x <= divR + 4 * density
            || split && x >= div2L - 4 * density && x <= div2R + 4 * density); }

    /** The nearest key, so there are no dead gaps between keys. */
    Key keyAt(float x, float y) {
        List<Key> row = null;
        float best = Float.MAX_VALUE;
        for (List<Key> r : rows) {
            Key k = r.get(0);
            float dy = y < k.t ? k.t - y : y > k.b ? y - k.b : 0;
            if (dy < best) { best = dy; row = r; }
        }
        if (row == null || best > 12 * density) return null;
        Key hit = null;
        best = Float.MAX_VALUE;
        for (Key k : row) {
            if (k.code == Key.GAP && page != CLIPS && near == 0) continue;   // empty room belongs to the key beside it
            float dx = x < k.l ? k.l - x : x > k.r ? x - k.r : 0;
            if (dx < best) { best = dx; hit = k; }
        }
        return hit;
    }
}
