package com.imtrinity94.palmrest;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * The English word list, and the guesses made from it while you type or swipe. It only reads: nothing you type is
 * remembered. No Android code in here.
 */
final class Words {
    private static final String[] ROWS = {"qwertyuiop", "asdfghjkl", "zxcvbnm"};
    private static final float[] SHIFTED = {0, .5f, 1.5f};
    private static final float[] KX = new float[26], KY = new float[26];
    static {
        for (int r = 0; r < 3; r++) for (int i = 0; i < ROWS[r].length(); i++) {
            KX[ROWS[r].charAt(i) - 'a'] = i + SHIFTED[r]; KY[ROWS[r].charAt(i) - 'a'] = r;
        }
    }

    final String[] word, key;       // as written, and the letters alone in lower case; sorted by key
    final short[] often;            // how common, on a logarithmic scale up to 222
    private final int[] first = new int[27];

    Words(InputStream in) throws IOException {
        ArrayList<String> w = new ArrayList<String>(100000);
        BufferedReader r = new BufferedReader(new InputStreamReader(in, "UTF-8"), 1 << 16);
        try { for (String s; (s = r.readLine()) != null; ) if (s.length() > 2) w.add(s); } finally { r.close(); }
        int n = w.size();
        word = new String[n]; key = new String[n]; often = new short[n];
        for (int i = 0; i < n; i++) {
            String s = w.get(i);
            int sp = s.indexOf(' ');
            word[i] = s.substring(0, sp);
            String k = letters(word[i]);
            key[i] = k.equals(word[i]) ? word[i] : k;
            often[i] = Short.parseShort(s.substring(sp + 1));
        }
        for (int c = 0; c <= 26; c++) first[c] = c == 26 ? n : find(String.valueOf((char) ('a' + c)));
    }

    static String letters(String s) { return s.replace("'", "").toLowerCase(Locale.ENGLISH); }

    int from(int letter) { return first[letter]; }
    int to(int letter) { return first[letter + 1]; }

    /** The first word whose key is not before k. */
    private int find(String k) {
        int lo = 0, hi = key.length;
        while (lo < hi) { int m = (lo + hi) >>> 1; if (key[m].compareTo(k) < 0) lo = m + 1; else hi = m; }
        return lo;
    }

    /** The word at the end of this text that is still being typed, or an empty string. */
    static String unfinished(CharSequence s) {
        int e = s.length(), b = e;
        while (b > 0 && inWord(s.charAt(b - 1))) b--;
        if (b > 0 && (Character.isLetterOrDigit(s.charAt(b - 1)) || "@_/\\#".indexOf(s.charAt(b - 1)) >= 0)) return "";   // a code, a name or an address
        while (b < e && s.charAt(b) == '\'') b++;
        return s.subSequence(b, e).toString();
    }

    static boolean inWord(char c) { return c >= 'a' && c <= 'z' || c >= 'A' && c <= 'Z' || c == '\''; }

    /** Gives a word the capitals of what was typed. */
    static String dress(String w, String typed) {
        if (typed.isEmpty() || !Character.isUpperCase(typed.charAt(0))) return w;
        if (typed.length() > 1 && typed.equals(typed.toUpperCase(Locale.ENGLISH))) return w.toUpperCase(Locale.ENGLISH);
        return Character.toUpperCase(w.charAt(0)) + w.substring(1);
    }

    /** Up to max words that you may be typing, the likeliest first. The typed word itself is left out. */
    List<String> guess(String typed, int max) {
        Best best = new Best(max);
        String t = letters(typed);
        int n = t.length();
        if (n == 0 || n > 20) return best.words(typed);
        boolean known = false;
        for (int i = find(t); i < key.length && key[i].startsWith(t); i++) {
            int more = key[i].length() - n;
            if (more == 0) {
                if (word[i].equals(typed) || dress(word[i], typed).equals(typed)) { known |= often[i] > 60; continue; }
                best.add(word[i], often[i] + 70);         // dont and don't, delhi and Delhi
            } else best.add(word[i], often[i] - 2.5f * Math.min(more, 8) + 4 * n - (Character.isUpperCase(word[i].charAt(0)) ? 15 : 0));   // names less often
        }
        // Slips of the finger. The first letter may be off by one key.
        if (n > 1) for (int c = 0; c < 26; c++) {
            float start = slip(t.charAt(0) - 'a', c);
            boolean swapped = t.charAt(1) - 'a' == c;
            if (start > .8f && !swapped) continue;
            for (int i = from(c), e = to(c); i < e; i++) {
                int len = key[i].length();
                if (len < n - 1 || len > n + 2 || often[i] < 45) continue;
                float room = n < 4 ? 1.1f : n < 7 ? 1.7f : 2.2f;
                float off = distance(t, key[i], room);
                if (off > room || off == 0) continue;
                best.add(word[i], often[i] - 22 - 50 * off - (known ? 60 : 0));
            }
        }
        return best.words(typed);
    }

    /** How wrong it is to hit key a for key b: near keys are easily confused. */
    private static float slip(int a, int b) {
        if (a == b) return 0;
        float dx = KX[a] - KX[b], dy = KY[a] - KY[b], q = dx * dx + dy * dy;
        return q < 1.7f ? .65f : 1.15f;
    }

    private final float[][] row = new float[3][24];

    /** The cost of turning what was typed into this word. Gives up with a large number once it passes the limit. */
    private float distance(String a, String b, float limit) {
        int n = a.length(), m = b.length();
        float[] old = row[0], last = row[1], now = row[2];
        for (int j = 0; j <= m; j++) last[j] = j * .9f;
        for (int i = 1; i <= n; i++) {
            char x = a.charAt(i - 1);
            now[0] = i;
            float low = now[0];
            for (int j = 1; j <= m; j++) {
                char y = b.charAt(j - 1);
                float v = last[j - 1] + slip(x - 'a', y - 'a');
                v = Math.min(v, last[j] + (i > 1 && a.charAt(i - 2) == x ? .35f : 1));       // a letter too many
                v = Math.min(v, now[j - 1] + (j > 1 && b.charAt(j - 2) == y ? .2f : .9f));  // a letter too few
                if (i > 1 && j > 1 && x == b.charAt(j - 2) && y == a.charAt(i - 2)) v = Math.min(v, old[j - 2] + .7f);
                now[j] = v;
                if (v < low) low = v;
            }
            if (low > limit) return 99;
            float[] spare = old; old = last; last = now; now = spare;
        }
        return last[m];
    }

    /** Keeps the few best words, each only once. */
    static final class Best {
        private final String[] w; private final float[] s; private int n;
        Best(int max) { w = new String[max]; s = new float[max]; }
        void add(String x, float score) {
            if (n == w.length && score <= s[n - 1]) return;
            for (int i = 0; i < n; i++) if (w[i].equals(x)) { if (score <= s[i]) return; drop(i); break; }
            int at = n < w.length ? n++ : n - 1;
            while (at > 0 && s[at - 1] < score) { w[at] = w[at - 1]; s[at] = s[at - 1]; at--; }
            w[at] = x; s[at] = score;
        }
        private void drop(int i) { n--; for (; i < n; i++) { w[i] = w[i + 1]; s[i] = s[i + 1]; } }
        List<String> words(String like) {
            List<String> out = new ArrayList<String>();
            for (int i = 0; i < n; i++) { String x = dress(w[i], like); if (!out.contains(x)) out.add(x); }
            return out;
        }
    }
}
