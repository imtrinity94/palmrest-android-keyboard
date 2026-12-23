package com.imtrinity94.palmrest;

/** One key: what it types or does, and where it sits. */
final class Key {
    static final int TEXT = 0, SHIFT = 1, BACKSPACE = 2, ENTER = 3, SPACE = 4, SYMBOLS = 5, MORE = 6, ABC = 7, EMOJI = 8,
            ESC = 10, TAB = 11, CTRL = 12, UNDO = 13, COPY = 14, PASTE = 15,
            LEFT = 16, UP = 17, DOWN = 18, RIGHT = 19, MIC = 20, PAD = 21, HIDE = 22,
            CLIPS = 23, CLEAR = 24, OLDER = 25, CAPS = 26, CUT = 27, SETTINGS = 28,
            CARD = 30, CHIP = 50, CHIP_X = 51, GAP = 52, UP_SMALL = 53,
            CAT = 60;       // CAT + n jumps to the n-th emoji category // CARD + n is the n-th copied thing on the page

    final int code;
    final String text;
    final String hint;
    final float weight;
    float l, t, r, b;
    boolean tool;   // in the tools row, which some themes draw without key shapes

    Key(int code, String text, String hint, float weight) {
        this.code = code; this.text = text; this.hint = hint; this.weight = weight;
    }

    boolean repeats() { return code == BACKSPACE || (code >= LEFT && code <= RIGHT); }
    boolean card() { return code == CHIP || (code >= CARD && code < CHIP); }
    boolean special() { return code != TEXT && code != SPACE && !card(); }
}
