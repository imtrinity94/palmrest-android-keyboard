package com.imtrinity94.palmrest;

import android.content.Context;
import android.graphics.Typeface;

/** The fonts for the keys. A letter that a font does not have comes from the phone's own font. */
final class Fonts {
    static final String[] NAMES = {"Phone's own", "Inter", "Manrope", "Outfit", "Nunito", "Lexend", "JetBrains Mono", "Fira Code"};
    private static final String[] FILES = {null, "inter", "manrope", "outfit", "nunito", "lexend", "jetbrains", "firacode"};
    private static final Typeface[] KEPT = new Typeface[FILES.length * 2];

    private Fonts() { }

    static Typeface get(Context c, int font, boolean medium) {
        if (font < 0 || font >= FILES.length) font = 0;
        int at = font * 2 + (medium ? 1 : 0);
        if (KEPT[at] == null) KEPT[at] = load(c, FILES[font], medium);
        return KEPT[at];
    }

    private static Typeface load(Context c, String file, boolean medium) {
        if (file != null) try { return Typeface.createFromAsset(c.getAssets(), "fonts/" + file + (medium ? "_500.ttf" : "_400.ttf")); } catch (RuntimeException ignored) { }
        return Typeface.create(medium ? "sans-serif-medium" : "sans-serif", Typeface.NORMAL);
    }
}
