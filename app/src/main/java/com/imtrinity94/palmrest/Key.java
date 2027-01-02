package com.imtrinity94.palmrest;

/** One key: what it types or does, and where it sits. */
final class Key {
    static final int BESIDE = 9,         // the keyboard as the other half of a split screen
            MODE = 58, FLOAT = 59;       // where the keyboard goes: a row with the two choices, and the floating one
    static final int TEXT = 0, SHIFT = 1, BACKSPACE = 2, ENTER = 3, SPACE = 4, SYMBOLS = 5, MORE = 6, ABC = 7, EMOJI = 8,
            ESC = 10, TAB = 11, CTRL = 12, UNDO = 13, COPY = 14, PASTE = 15,
            LEFT = 16, UP = 17, DOWN = 18, RIGHT = 19, MIC = 20, PAD = 21, HIDE = 22,
            CLIPS = 23, CLEAR = 24, OLDER = 25, CAPS = 26, CUT = 27, SETTINGS = 28,
            CLOSE = 29,     // hides the keyboard altogether; HIDE leaves the small trackpad
            CARD = 30, CHIP = 50, CHIP_X = 51, GAP = 52, UP_SMALL = 53,
            OFF_TEXT = 54, TURN_ON = 55, OFF_X = 57,    // why the trackpad is off, and what to do about it
            GRID = 56,      // the emoji page, with the ones for this word first
            CAT = 60,       // CAT + n jumps to the n-th emoji category // CARD + n is the n-th copied thing on the page
            HIT = 80,       // HIT + n is the n-th emoji that goes with the word
            ALT = 100, WIN = 101, TERM = 102, NEXT = 103, HOME = 104, END = 105, PAGE_UP = 106, PAGE_DOWN = 107, INSERT = 108, DELETE = 109,
            F = 110,        // F + n is the n-th function key, 1 to 12
            FACT = 124,     // FACT + n is the n-th of the user's own details that fit this box
            TOOLS = 129,    // puts the tools back while words are suggested
            WORD = 130;     // WORD + n is the n-th suggested word, 0 being the best

    final int code;
    final String text;
    final String hint;
    final float weight;
    float l, t, r, b;
    boolean swipe;  // in the row that a sideways swipe turns to the next set
    boolean tool;   // in the tools row, which some themes draw without key shapes

    Key(int code, String text, String hint, float weight) {
        this.code = code; this.text = text; this.hint = hint; this.weight = weight;
    }

    boolean repeats() { return code == BACKSPACE || (code >= LEFT && code <= RIGHT) || code == DELETE || code == PAGE_UP || code == PAGE_DOWN; }
    boolean category() { return code >= CAT && code < HIT; }
    boolean card() { return code == CHIP || (code >= CARD && code < CHIP); }
    boolean hit() { return code >= HIT && code < ALT; }
    boolean fact() { return code >= FACT && code < TOOLS; }
    boolean word() { return code >= WORD; }
    boolean special() { return code != TEXT && code != SPACE && !card(); }
}
