package com.imtrinity94.palmrest;

import java.util.ArrayList;
import java.util.List;

/** Works out where the keys and the trackpad go for a given size. No Android code in here. */
final class BoardLayout {
    static final int LETTERS = 0, SYMBOLS = 1, MORE = 2, EMOJI = 3, CLIPS = 4, CARDS = 6;
    static final float LOW_MIN_DP = 36, LOW_SIDE_DP = 80, WIDE_DP = 560, STRIP_DP = 44, TOP_DP = 38, MIN_RATIO = 0.24f, MAX_RATIO = 0.50f;

    private static final String DIGITS = "1234567890";
    private static final String[] ABC = {"qwertyuiop", "asdfghjkl", "zxcvbnm"};
    private static final String[] HINTS = {"%\\|=[]<>{}", "@#\u20B9_&-+()", "*\"':;!?"};
    private static final String[] SYM = {"@#\u20B9_&-+()/", "%^={}[]<>\\", "*\"':;!?"};
    private static final String[] SYM2 = {"~`|\u2022\u221A\u03C0\u00F7\u00D7\u00A7\u2206",
            "$\u20AC\u00A3\u00A5\u00A2\u00B0\u00A9\u00AE\u2122\u2713", "\u00AB\u00BB\u2026\u2014\u2013\u00B1\u2248"};
    private static final int[][] EMO = {
            {0x1F602, 0x1F923, 0x1F60A, 0x1F60D, 0x1F618, 0x1F60E, 0x1F914, 0x1F609, 0x1F605, 0x1F642},
            {0x1F62D, 0x1F622, 0x1F621, 0x1F631, 0x1F634, 0x1F644, 0x1F610, 0x1F62C, 0x1F973, 0x1F929},
            {0x1F44D, 0x1F44E, 0x1F64F, 0x1F44F, 0x1F4AA, 0x1F44C, 0x1F91D, 0x1F44B, 0x1F91E, 0x1F918},
            {0x2764, 0x1F494, 0x1F525, 0x1F389, 0x1F4AF, 0x2705, 0x1F680, 0x2B50, 0x1F381}};

    // in
    float width, height, density = 1;
    int page = LETTERS;
    boolean padLeft, padOpen, panel, floating; // floating: the whole keyboard shown without a text box
    float ratio = 0.36f;
    boolean strip;            // offer the newest copied thing above the keys
    int clipCount, clipFrom;
    float low;                // height of the system strip under the keys, if we may draw there
    String commaKey = ",";

    // out
    final List<List<Key>> rows = new ArrayList<List<Key>>();
    boolean wide, hasPad;
    float padL, padT, padR, padB, gripB, buttonsT, stripL, divL, divR;
    float keysL, keysR;
    float lowL, lowT, lowR, lowB;   // where the tools in the strip are

    void build() {
        rows.clear();
        float d = density, pad = 5 * d;
        wide = !panel && width >= WIDE_DP * d;
        hasPad = panel || wide || padOpen;
        keysL = pad; keysR = width - pad;
        divL = divR = -1;
        float top = 6 * d, bottom = height - (low > 0 ? low + 2 * d : 6 * d);
        boolean lowRow = hasLowRow();

        if (panel) {
            setPad(pad, top, width - pad, bottom, true);
            return;
        }
        if (wide) {
            float w = Math.max(MIN_RATIO, Math.min(MAX_RATIO, ratio)) * width, gap = 14 * d;
            if (padLeft) {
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
        if (lap > 0) addTopRow(top, top + lap);
        if (lowRow) addLowRow(height - low, height - 12 * d);
        float y = top + lap;
        if (hasPad && !wide) {
            setPad(pad, y + 4 * d, width - pad, bottom, false);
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
        boolean laptop = wide && page != EMOJI;
        List<List<Key>> page5 = laptop ? laptopRows() : pageRows();
        for (int i = 0; i < 5; i++) place(page5.get(i), y + i * h, y + (i + 1) * h, laptop ? 12 : 10);
    }

    boolean hasLowRow() { return !panel && low >= LOW_MIN_DP * density; }

    /** Between Android's two icons and above its home bar. Unfolded: all the tools. Cover: the ones that did not fit on top. */
    private void addLowRow(float t, float b) {
        List<Key> r = new ArrayList<Key>();
        if (wide) tools(r);
        else {
            r.add(new Key(Key.UNDO, "Undo", null, 1));
            r.add(new Key(Key.CUT, "Cut", null, 1));
            r.add(new Key(Key.COPY, "Copy", null, 1));
            r.add(new Key(Key.PASTE, "Paste", null, 1));
        }
        float l = keysL, rt = keysR;
        keysL = LOW_SIDE_DP * density; keysR = width - LOW_SIDE_DP * density;
        for (Key k : r) k.tool = true;
        place(r, t, b, 0);
        lowL = r.get(0).l; lowR = r.get(r.size() - 1).r; lowT = t; lowB = b;
        keysL = l; keysR = rt;
    }

    private void tools(List<Key> r) {
        r.add(new Key(Key.EMOJI, "", null, 1));
        r.add(new Key(Key.CLIPS, "", null, 1));
        r.add(new Key(Key.UNDO, "Undo", null, 1.2f));
        r.add(new Key(Key.CUT, "Cut", null, 1.2f));
        r.add(new Key(Key.COPY, "Copy", null, 1.2f));
        r.add(new Key(Key.PASTE, "Paste", null, 1.2f));
        r.add(new Key(Key.MIC, "", null, 1));
        r.add(new Key(Key.HIDE, "", null, 1));
    }

    private void setPad(float l, float t, float r, float b, boolean grip) {
        padL = l; padT = t; padR = r; padB = b;
        gripB = grip ? t + (panel ? 38 : 28) * density : t;
        buttonsT = b - 44 * density;
        stripL = r - 36 * density; // one-finger scrolling, right of this line
    }

    /** Unfolded: tools only, since the laptop keys sit around the letters. Cover: the laptop keys, as there is no room below. */
    private void addTopRow(float t, float b) {
        List<Key> r = new ArrayList<Key>();
        if (wide) tools(r);
        else {
            r.add(new Key(Key.ESC, "Esc", null, 1.1f));
            r.add(new Key(Key.TAB, "Tab", null, 1.1f));
            r.add(new Key(Key.CTRL, "Ctrl", null, 1.1f));
            r.add(new Key(Key.LEFT, "", null, 1));
            r.add(new Key(Key.UP, "", null, 1));
            r.add(new Key(Key.DOWN, "", null, 1));
            r.add(new Key(Key.RIGHT, "", null, 1));
            r.add(new Key(Key.MIC, "", null, 1));
            r.add(new Key(Key.PAD, "", null, 1.1f));
            r.add(new Key(Key.HIDE, "", null, 1));
        }
        for (Key k : r) k.tool = true;
        place(r, t, b, 0);
    }

    /**
     * The laptop arrangement, 12 units wide. Each letter row starts half a unit further in than the one above,
     * and Up sits exactly over Down.
     */
    private List<List<Key>> laptopRows() {
        boolean abc = page == LETTERS;
        String[] src = abc ? ABC : page == SYMBOLS ? SYM : SYM2;
        List<List<Key>> out = new ArrayList<List<Key>>();
        List<Key> r = chars(DIGITS, abc ? "!@#$%^&*()" : null);
        r.add(0, new Key(Key.ESC, "Esc", null, 1));
        r.add(new Key(Key.BACKSPACE, "", null, 1));
        out.add(r);
        r = chars(src[0], abc ? HINTS[0] : null);
        r.add(0, new Key(Key.TAB, "Tab", null, 1));
        r.add(abc ? new Key(Key.TEXT, "-", "_", 1) : new Key(Key.TEXT, page == SYMBOLS ? "|" : "\u221E", null, 1));
        out.add(r);
        r = chars(src[1], abc ? HINTS[1] : null);
        float side = (12 - r.size()) / 2f;
        r.add(0, new Key(Key.CAPS, "Caps", null, side));
        r.add(new Key(Key.ENTER, "", null, side));
        out.add(r);
        r = chars(src[2], abc ? HINTS[2] : null);
        r.add(0, abc ? new Key(Key.SHIFT, "", null, 2) : page == SYMBOLS ? new Key(Key.MORE, "~\u20AC\u00B0", null, 2)
                : new Key(Key.SYMBOLS, "?123", null, 2));
        r.add(abc ? new Key(Key.TEXT, "/", "?", 1) : new Key(Key.TEXT, page == SYMBOLS ? "$" : "\u00B5", null, 1));
        r.add(new Key(Key.UP, "", null, 1));
        r.add(new Key(Key.SHIFT, "", null, 1));
        out.add(r);
        r = new ArrayList<Key>();
        r.add(new Key(Key.CTRL, "Ctrl", null, 1));
        r.add(abc ? new Key(Key.SYMBOLS, "?123", null, 1.25f) : new Key(Key.ABC, "ABC", null, 1.25f));
        r.add(new Key(Key.TEXT, commaKey, null, 1));
        r.add(new Key(Key.SPACE, " ", null, 4.75f));
        r.add(new Key(Key.TEXT, ".", null, 1));
        r.add(new Key(Key.LEFT, "", null, 1));
        r.add(new Key(Key.DOWN, "", null, 1));
        r.add(new Key(Key.RIGHT, "", null, 1));
        out.add(r);
        return out;
    }

    private List<List<Key>> pageRows() {
        List<List<Key>> out = new ArrayList<List<Key>>();
        if (page == EMOJI) {
            for (int i = 0; i < 4; i++) {
                List<Key> r = new ArrayList<Key>();
                for (int cp : EMO[i]) {
                    String s = new String(Character.toChars(cp));
                    r.add(new Key(Key.TEXT, cp < 0x10000 ? s + "\uFE0F" : s, null, 1));
                }
                if (i == 3) r.add(new Key(Key.BACKSPACE, "", null, 1));
                out.add(r);
            }
        } else {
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
        }
        List<Key> last = new ArrayList<Key>();
        last.add(page == LETTERS ? new Key(Key.SYMBOLS, "?123", null, 1.5f) : new Key(Key.ABC, "ABC", null, 1.5f));
        last.add(new Key(Key.EMOJI, "", null, 1));
        last.add(new Key(Key.CLIPS, "", null, 1));
        last.add(new Key(Key.TEXT, commaKey, null, 1));
        last.add(new Key(Key.SPACE, " ", null, 3));
        last.add(new Key(Key.TEXT, ".", null, 1));
        last.add(new Key(Key.ENTER, "", null, 1.5f));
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
        float x = keysL + (total - sum) * u / 2, gx = 2.5f * density, gy = 3 * density;
        for (Key k : r) {
            k.l = x + gx; k.r = x + k.weight * u - gx; k.t = t + gy; k.b = b - gy;
            x += k.weight * u;
        }
        rows.add(r);
    }

    boolean inPad(float x, float y) { return hasPad && x >= padL && x <= padR && y >= padT && y <= padB; }

    boolean inDivider(float x, float y) { return wide && y <= padB && x >= divL - 4 * density && x <= divR + 4 * density; }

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
            float dx = x < k.l ? k.l - x : x > k.r ? x - k.r : 0;
            if (dx < best) { best = dx; hit = k; }
        }
        return hit;
    }
}
