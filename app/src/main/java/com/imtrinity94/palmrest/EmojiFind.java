package com.imtrinity94.palmrest;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Finds emoji by word, on the phone itself. No Android code in here. */
final class EmojiFind {
    private final List<String> emoji = new ArrayList<String>();
    private final List<String> name = new ArrayList<String>(), more = new ArrayList<String>(), loose = new ArrayList<String>();   // " birthday cake "
    private int top;                      // the first ones are the most used

    /** Everyday words that also name an emoji. While typing these offer nothing; the search still finds them. */
    private static final Set<String> PLAIN = new HashSet<String>(Arrays.asList(("the and i me my you your we us our he she him her they them this that these those there here what which who "
            + "when where why how not no yes be am are was were been do did does done have has had can could will would shall should may might must get got go goes going come say said "
            + "see look take make give let put set use need want like know think just only also very much many more most less some any all each every other another new old big small "
            + "one two three four five six seven eight nine ten first last next back up down left right top end off out over under from into about after before again then than but so if "
            + "as by because while until time day week month year now today thing things way part point side place person people man men woman women boy girl hand face number letter word sign symbol button mark "
            + "black white red blue green yellow brown orange purple open close high low long short good bad well really still even too both same own work please sure okay").split(" ")));

    /** Takes only the emoji in known, which this phone can draw. */
    EmojiFind(InputStream in, Set<String> known) throws IOException {
        BufferedReader r = new BufferedReader(new InputStreamReader(in, "UTF-8"));
        try {
            for (String s; (s = r.readLine()) != null; ) {
                if (s.isEmpty()) { top = emoji.size(); continue; }
                String[] p = s.split("\t", -1);
                if (p.length < 4 || known != null && !known.contains(p[0])) continue;
                emoji.add(p[0]); name.add(" " + p[1] + " "); more.add(" " + p[2] + " "); loose.add(" " + p[3] + " ");
            }
        } finally { r.close(); }
    }

    /** What was typed, as the list is written: small letters, digits and single spaces. */
    static String tidy(String s) {
        return s.toLowerCase(Locale.ENGLISH).replace("'", "").replace("\u2019", "").replaceAll("[^a-z0-9+]+", " ").trim();
    }

    /** The best matches first. Every word has to fit, at least with its beginning. */
    List<String> search(String typed, int max) {
        String q = tidy(typed);
        List<String> out = new ArrayList<String>();
        if (q.isEmpty()) return out;
        String[] words = q.split(" ");
        final int steps = 80;
        List<List<String>> by = new ArrayList<List<String>>();
        for (int i = 0; i < steps; i++) by.add(new ArrayList<String>());
        for (int i = 0; i < emoji.size(); i++) {
            int sum = 0;
            for (String w : words) {
                int s = score(i, w);
                if (s < 0) { sum = -1; break; }
                sum += s;
            }
            if (sum < 0) continue;
            sum = sum * 2 / words.length;
            if (i >= top) sum += 5;                                    // the well known ones first
            if (name.get(i).equals(" " + q + " ")) sum = 0;
            by.get(Math.min(steps - 1, sum)).add(emoji.get(i));
        }
        for (List<String> l : by) for (String e : l) { if (out.size() == max) return out; out.add(e); }
        return out;
    }

    private int score(int i, String w) {
        String n = name.get(i), m = more.get(i);
        if (n.contains(" " + w + " ")) return 0;
        if (m.contains(" " + w + " ")) return 1;
        if (n.contains(" " + w)) return 2;
        if (m.contains(" " + w)) return 3;
        if (loose.get(i).contains(" " + w + " ")) return 4;       // a wider guess
        return loose.get(i).contains(" " + w) ? 5 : -1;
    }

    /** A few to go with a word being typed. Stricter, so that they do not flicker at every letter. */
    List<String> beside(String word, int max) {
        String w = tidy(word);
        if (w.length() < 2 || w.indexOf(' ') >= 0 || PLAIN.contains(w)) return new ArrayList<String>();
        if (w.length() < 4) {
            boolean whole = false;
            for (int i = 0; i < emoji.size() && !whole; i++) whole = score(i, w) >= 0 && score(i, w) < 2;
            if (!whole) return new ArrayList<String>();
        }
        return search(w, max);
    }
}
