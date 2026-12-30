package com.imtrinity94.palmrest;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;

import java.util.ArrayList;
import java.util.List;

/** The scrolling emoji page: recent ones first, then every category in one long list. */
final class EmojiGrid {
    static final int CATS = 10;     // recent + nine categories
    static final String[] ICONS = {"\uD83D\uDD52", "\uD83D\uDE42", "\uD83D\uDC4B", "\uD83D\uDC3B", "\uD83C\uDF54",
            "\u2708\uFE0F", "\u26BD", "\uD83D\uDCA1", "\u2764\uFE0F", "\uD83C\uDFC1"};
    private static final String[] NAMES = {"Recent", "Smileys", "People", "Animals and nature", "Food and drink",
            "Travel and places", "Activities", "Objects", "Symbols", "Flags"};

    private static final class Row { String head; List<String> list; int from, to; float y, h; }

    private final float d;
    private final List<Row> rows = new ArrayList<Row>();
    private final float[] start = new float[CATS];
    private float l, t, r, b, cell, content, scroll;
    private int cols;
    private boolean built;

    // skin tone choice, open over the grid
    private List<String> tones;
    private float tl, tt;

    EmojiGrid(float density) { d = density; }

    boolean ready() { return built; }

    /** found takes the place of the recent ones while there is something to look for. */
    void build(float l, float t, float r, float b, List<String> recent, String asked, List<String> found) {
        this.l = l; this.t = t; this.r = r; this.b = b;
        tones = null;
        rows.clear();
        built = Emoji.groups != null && r > l;
        if (!built) return;
        cols = Math.max(6, (int) ((r - l) / (44 * d)));
        cell = (r - l) / cols;
        float y = 0, h = Math.min(cell, 46 * d);
        for (int c = 0; c < CATS; c++) {
            start[c] = y;
            List<String> list = c == 0 ? asked.isEmpty() ? recent : found : c <= Emoji.groups.size() ? Emoji.groups.get(c - 1) : new ArrayList<String>();
            if (list.isEmpty() && (c > 0 || asked.isEmpty())) continue;
            Row head = new Row();
            head.head = c > 0 || asked.isEmpty() ? NAMES[c] : (list.isEmpty() ? "No emoji for \u201C" : "Matches for \u201C") + asked + "\u201D"; head.y = y; head.h = 24 * d;
            rows.add(head);
            y += head.h;
            for (int i = 0; i < list.size(); i += cols) {
                Row w = new Row();
                w.list = list; w.from = i; w.to = Math.min(list.size(), i + cols); w.y = y; w.h = h;
                rows.add(w);
                y += h;
            }
        }
        content = y + 6 * d;
        scrollTo(scroll);
    }

    boolean inside(float x, float y) { return built && x >= l && x <= r && y >= t && y <= b; }

    private float max() { return Math.max(0, content - (b - t)); }

    void scrollTo(float s) { scroll = Math.max(0, Math.min(max(), s)); }

    /** False once it reaches either end. */
    boolean scrollBy(float dy) { float was = scroll; scrollTo(scroll + dy); return scroll != was; }

    void jump(int cat) { tones = null; scrollTo(start[cat]); }

    int category() {
        int c = 0;
        for (int i = 0; i < CATS; i++) if (start[i] <= scroll + 30 * d) c = i;
        return scroll >= max() - 1 && max() > 0 ? CATS - 1 : c;
    }

    String at(float x, float y) {
        if (!inside(x, y)) return null;
        float cy = y - t + scroll;
        for (Row w : rows) if (w.list != null && cy >= w.y && cy < w.y + w.h) {
            int i = w.from + Math.min(cols - 1, (int) ((x - l) / cell));
            return i < w.to ? w.list.get(i) : null;
        }
        return null;
    }

    boolean choosing() { return tones != null; }

    /** Opens the skin tones above the finger. False if this emoji has none. */
    boolean openTones(String e, float x, float y) {
        List<String> all = Emoji.tones(e);
        if (all.size() < 2) return false;
        tones = all;
        float w = all.size() * cell;
        tl = Math.max(l, Math.min(r - w, x - w / 2));
        tt = y - 1.7f * cell;
        if (tt < t) tt = Math.min(b - cell, y + .7f * cell);
        return true;
    }

    /** What was picked from the skin tones, or null. Closes them either way. */
    String pickTone(float x, float y) {
        List<String> all = tones;
        tones = null;
        if (all == null || y < tt || y > tt + cell || x < tl || x >= tl + all.size() * cell) return null;
        return all.get((int) ((x - tl) / cell));
    }

    void draw(Canvas c, Paint p, BoardView.Colors col, String down, float downX, float downY, Typeface font) {
        c.save();
        c.clipRect(l, t, r, b);
        p.setTypeface(font);
        float size = Math.min(28 * d, cell * .66f);
        RectF box = new RectF();
        for (Row w : rows) {
            float y = t + w.y - scroll;
            if (y > b || y + w.h < t) continue;
            if (w.head != null) {
                p.setTextAlign(Paint.Align.LEFT);
                p.setTextSize(12 * d);
                p.setColor(col.dim);
                c.drawText(w.head, l + 6 * d, y + 16 * d, p);
                continue;
            }
            p.setTextAlign(Paint.Align.CENTER);
            p.setTextSize(size);
            float base = y + w.h / 2 - (p.ascent() + p.descent()) / 2;
            for (int i = w.from; i < w.to; i++) {
                float x = l + (i - w.from) * cell;
                if (down != null && downX >= x && downX < x + cell && downY >= y && downY < y + w.h) {
                    p.setColor(col.pressed);
                    box.set(x + d, y + d, x + cell - d, y + w.h - d);
                    c.drawRoundRect(box, 8 * d, 8 * d, p);
                }
                p.setColor(col.text);
                c.drawText(w.list.get(i), x + cell / 2, base, p);
            }
        }
        if (max() > 0) {          // where you are in the list
            float h = Math.max(24 * d, (b - t) * (b - t) / content), y = t + (b - t - h) * scroll / max();
            p.setColor(col.line);
            box.set(r - 2.5f * d, y, r, y + h);
            c.drawRoundRect(box, 1.25f * d, 1.25f * d, p);
        }
        if (tones != null) {
            box.set(tl - d, tt - d, tl + tones.size() * cell + d, tt + cell + d);
            p.setColor(col.dim);
            c.drawRoundRect(box, 11 * d, 11 * d, p);
            box.set(tl, tt, tl + tones.size() * cell, tt + cell);
            p.setColor(col.key);
            c.drawRoundRect(box, 10 * d, 10 * d, p);
            p.setTextAlign(Paint.Align.CENTER);
            p.setTextSize(size);
            p.setColor(col.text);
            for (int i = 0; i < tones.size(); i++)
                c.drawText(tones.get(i), tl + (i + .5f) * cell, tt + cell / 2 - (p.ascent() + p.descent()) / 2, p);
        }
        c.restore();
    }
}
