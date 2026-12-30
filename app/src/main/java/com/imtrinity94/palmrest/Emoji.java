package com.imtrinity94.palmrest;

import android.content.Context;
import android.graphics.Paint;
import android.os.Handler;
import android.os.Looper;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Every emoji this phone can draw, by category. Read once, in the background. */
final class Emoji {
    static volatile List<List<String>> groups;   // null until loaded
    static volatile EmojiFind find;              // the words to search by, a moment later
    static Set<String> toned = new HashSet<String>();
    private static final Set<Integer> bases = new HashSet<Integer>();
    private static final Paint probe = new Paint(0);
    private static boolean started;

    static void load(final Context c, final Runnable done) {
        if (started) return;
        started = true;
        final Context app = c.getApplicationContext();
        new Thread(new Runnable() { public void run() {
            try { read(app.getAssets().open("emoji.txt")); } catch (IOException e) { started = false; return; }
            new Handler(Looper.getMainLooper()).post(done);
            Set<String> known = new HashSet<String>();
            for (List<String> g : groups) known.addAll(g);
            try { find = new EmojiFind(app.getAssets().open("emoji-words.txt"), known); } catch (IOException ignored) { }
        } }).start();
    }

    static void read(InputStream in) throws IOException {
        BufferedReader r = new BufferedReader(new InputStreamReader(in, "UTF-8"));
        List<List<String>> all = new ArrayList<List<String>>();
        Set<String> t = new HashSet<String>();
        try {
            for (String line; (line = r.readLine()) != null; ) {
                List<String> g = new ArrayList<String>();
                for (String s : line.split(" ")) {
                    boolean tone = s.endsWith("~");
                    if (tone) s = s.substring(0, s.length() - 1);
                    if (s.isEmpty() || !probe.hasGlyph(s)) continue;   // newer than this phone's font
                    g.add(s);
                    if (tone) {
                        t.add(s);
                        String bare = s.replace("\uFE0F", "");
                        if (bare.codePointCount(0, bare.length()) == 1) bases.add(bare.codePointAt(0));
                    }
                }
                if (!g.isEmpty()) all.add(g);
            }
        } finally { r.close(); }
        toned = t;
        groups = all;
    }

    /** The plain emoji and its skin tones. */
    static List<String> tones(String e) {
        List<String> out = new ArrayList<String>();
        out.add(e);
        if (!toned.contains(e)) return out;
        boolean joined = e.indexOf('\u200D') >= 0;
        for (int tone = 0x1F3FB; tone <= 0x1F3FF; tone++) {
            StringBuilder b = new StringBuilder();
            for (int i = 0; i < e.length(); ) {
                int cp = e.codePointAt(i);
                i += Character.charCount(cp);
                b.appendCodePoint(cp);
                if (bases.contains(cp) && !(joined && cp == 0x1F91D)) {  // between two people a handshake stays plain
                    b.appendCodePoint(tone);
                    if (i < e.length() && e.charAt(i) == '\uFE0F') i++;
                }
            }
            if (probe.hasGlyph(b.toString())) out.add(b.toString());
        }
        return out;
    }
}
