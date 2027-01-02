package com.imtrinity94.palmrest;

import android.content.Context;
import android.content.SharedPreferences;

/** Everything the user can change, kept on the phone only. */
final class Prefs {
    static final String LEFT = "padLeft", RATIO = "padRatio", SPEED = "speed", HEIGHT = "height", HEIGHT_WIDE = "heightWide",
            HAPTIC = "haptic", SOUND = "sound", THEME = "theme", KEEP = "keepPad", CLIPS = "clips", SHOTS = "shots",
            BUTTON = "button", OPENS = "opens", LOW = "low", POS = "padPos", MID = "midRatio", TERM = "termApps", AGREED = "pointerAgreed",
            SUGGEST = "suggest", GLIDE = "glide", EMOJI_WORD = "emojiWord", DETAILS = "details", POPUP = "popup", FONT = "font";
    private final SharedPreferences p;

    Prefs(Context c) { p = c.getSharedPreferences("palmrest", Context.MODE_PRIVATE); }

    /** Older versions only knew left or right. */
    int padPos() { return p.getInt(POS, p.getBoolean(LEFT, false) ? 0 : 2); }
    float midRatio() { return p.getFloat(MID, 0.30f); }
    float padRatio() { return p.getFloat(RATIO, 0.36f); }
    int speed() { return p.getInt(SPEED, 50); }        // 0..100
    /** 0 short, 1 normal, 2 tall, 3 extra short, 4 extra tall. Until set, the unfolded screen follows the narrow one. */
    int height(boolean wide) { int h = p.getInt(HEIGHT, 1); return wide ? p.getInt(HEIGHT_WIDE, h) : h; }
    boolean haptic() { return p.getBoolean(HAPTIC, true); }
    boolean sound() { return p.getBoolean(SOUND, true); }
    int theme() { return p.getInt(THEME, 0); }         // 0 system, 1 AMOLED dark, 2 light, 3 graphite, 4 dark
    int font() { return p.getInt(FONT, 0); }           // a place in Fonts.NAMES, 0 the phone's own
    boolean clips() { return p.getBoolean(CLIPS, true); }
    boolean emojiWord() { return p.getBoolean(EMOJI_WORD, true); }
    boolean suggest() { return p.getBoolean(SUGGEST, false); }
    boolean glide() { return p.getBoolean(GLIDE, false); }
    boolean details() { return p.getBoolean(DETAILS, false); }
    boolean popup() { return p.getBoolean(POPUP, true); }
    boolean shots() { return p.getBoolean(SHOTS, false); }
    boolean button() { return p.getBoolean(BUTTON, true); }
    int opens() { return p.getInt(OPENS, 0); }         // a tap on the button: 0 trackpad, 1 keyboard and trackpad
    float buttonX(boolean wide) { return p.getFloat(wide ? "wideBX" : "coverBX", 1f); }
    float buttonY(boolean wide) { return p.getFloat(wide ? "wideBY" : "coverBY", .55f); }
    void buttonAt(boolean wide, float x, float y) {
        p.edit().putFloat(wide ? "wideBX" : "coverBX", x).putFloat(wide ? "wideBY" : "coverBY", y).apply();
    }
    boolean low() { return p.getBoolean(LOW, true); }
    java.util.List<String> recentEmoji() {
        java.util.List<String> l = new java.util.ArrayList<String>();
        for (String s : p.getString("recentEmoji", "").split(" ")) if (s.length() > 0) l.add(s);
        return l;
    }
    void usedEmoji(String e) {
        java.util.List<String> l = recentEmoji();
        l.remove(e);
        l.add(0, e);
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < l.size() && i < 32; i++) b.append(l.get(i)).append(' ');
        p.edit().putString("recentEmoji", b.toString()).apply();
    }
    /** The apps that get terminal mode, by package name. */
    java.util.Set<String> termApps() { return new java.util.HashSet<String>(p.getStringSet(TERM, new java.util.HashSet<String>())); }
    void term(String app, boolean on) {
        java.util.Set<String> s = termApps();
        if (on) s.add(app); else s.remove(app);
        p.edit().putStringSet(TERM, s).apply();
    }
    /** The user has read what the pointer does and agreed. */
    boolean agreed() { return p.getBoolean(AGREED, false); }
    boolean keepPad() { return p.getBoolean(KEEP, true); }

    /** Where the small pad was left, 0..1 across and down. Kept apart for the cover and the big screen. */
    float padX(boolean wide) { return p.getFloat(wide ? "wideX" : "coverX", padPos() == 0 ? 0f : 1f); }
    float padY(boolean wide) { return p.getFloat(wide ? "wideY" : "coverY", 1f); }
    /** The small pad's own size in dp, 0 for the usual size, and whether it is shrunk to Back and Keys. */
    float padW(boolean wide) { return p.getFloat(wide ? "wideW" : "coverW", 0); }
    float padH(boolean wide) { return p.getFloat(wide ? "wideH" : "coverH", 0); }
    boolean padMini(boolean wide) { return p.getBoolean(wide ? "wideMini" : "coverMini", false); }
    void padSize(boolean wide, float w, float h, boolean mini) {
        p.edit().putFloat(wide ? "wideW" : "coverW", w).putFloat(wide ? "wideH" : "coverH", h).putBoolean(wide ? "wideMini" : "coverMini", mini).apply();
    }
    void padAt(boolean wide, float x, float y) {
        p.edit().putFloat(wide ? "wideX" : "coverX", x).putFloat(wide ? "wideY" : "coverY", y).apply();
    }

    /** The floating keyboard: whether it floats, its place as 0..1 of the free room, its size in dp (0 the usual one) and how see-through it is. */
    boolean floats(boolean wide) { return p.getBoolean(wide ? "wideFloat" : "coverFloat", false); }
    void floats(boolean wide, boolean on) { p.edit().putBoolean(wide ? "wideFloat" : "coverFloat", on).apply(); }
    float floatAt(boolean wide, String what, float usual) { return p.getFloat((wide ? "wideFloat" : "coverFloat") + what, usual); }
    void floatAt(boolean wide, float x, float y, float w, float h) {
        String k = wide ? "wideFloat" : "coverFloat";
        p.edit().putFloat(k + "X", x).putFloat(k + "Y", y).putFloat(k + "W", w).putFloat(k + "H", h).apply();
    }
    int clear() { return p.getInt("floatClear", 0); }

    void set(String k, boolean v) { p.edit().putBoolean(k, v).apply(); }
    void set(String k, int v) { p.edit().putInt(k, v).apply(); }
    void set(String k, float v) { p.edit().putFloat(k, v).apply(); }
}
