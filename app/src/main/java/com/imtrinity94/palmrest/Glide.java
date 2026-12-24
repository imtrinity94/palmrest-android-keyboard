package com.imtrinity94.palmrest;

import java.util.ArrayList;
import java.util.List;

/**
 * Swipe typing: finds the words whose letters lie along the path of a finger. Every word is drawn as a line from key
 * to key, and the lines closest to the finger's win, with common words ahead of rare ones. No Android code in here.
 */
final class Glide {
    private static final int ROUGH = 16, FINE = 40, BAND = 5, KEEP = 160;

    /** Where the letters a to z are, and the size of a letter key. */
    final float[] kx = new float[26], ky = new float[26];
    float kw = 1, kh = 1;

    private float[] px = new float[256], py = new float[256];
    private int n;

    void start() { n = 0; }

    void add(float x, float y) {
        if (n > 0 && Math.hypot(x - px[n - 1], y - py[n - 1]) < kw * .06f) return;
        if (n == px.length) { px = java.util.Arrays.copyOf(px, n * 2); py = java.util.Arrays.copyOf(py, n * 2); }
        px[n] = x; py[n++] = y;
    }

    int size() { return n; }
    float x(int i) { return px[i]; }
    float y(int i) { return py[i]; }

    private final float[] wx = new float[24], wy = new float[24];

    /** The word as a line in key widths and heights; a doubled letter is one point. Returns the number of points. */
    private int line(String k) {
        int m = 0;
        for (int i = 0; i < k.length() && m < 24; i++) {
            if (i > 0 && k.charAt(i) == k.charAt(i - 1)) continue;
            int c = k.charAt(i) - 'a';
            wx[m] = kx[c] / kw; wy[m++] = ky[c] / kh;
        }
        return m;
    }

    private static float length(float[] x, float[] y, int m) {
        float s = 0;
        for (int i = 1; i < m; i++) s += (float) Math.hypot(x[i] - x[i - 1], y[i] - y[i - 1]);
        return s;
    }

    /** Puts count points at even distances along a line. */
    private static void even(float[] x, float[] y, int m, float len, int count, float[] ox, float[] oy) {
        float step = len / (count - 1), done = 0;
        int i = 1;
        ox[0] = x[0]; oy[0] = y[0];
        for (int c = 1; c < count - 1; c++) {
            float want = c * step;
            while (i < m) {
                float d = (float) Math.hypot(x[i] - x[i - 1], y[i] - y[i - 1]);
                if (done + d >= want) {
                    float t = d == 0 ? 0 : (want - done) / d;
                    ox[c] = x[i - 1] + (x[i] - x[i - 1]) * t; oy[c] = y[i - 1] + (y[i] - y[i - 1]) * t;
                    break;
                }
                done += d; i++;
            }
            if (i >= m) { ox[c] = x[m - 1]; oy[c] = y[m - 1]; }
        }
        ox[count - 1] = x[m - 1]; oy[count - 1] = y[m - 1];
    }

    /** Up to max words for the path so far, the likeliest first. */
    List<String> words(Words w, int max) {
        if (n < 2) return new ArrayList<String>();
        float[] ux = new float[n], uy = new float[n];
        for (int i = 0; i < n; i++) { ux[i] = px[i] / kw; uy[i] = py[i] / kh; }
        float len = length(ux, uy, n);
        float[] ax = new float[ROUGH], ay = new float[ROUGH], fx = new float[FINE], fy = new float[FINE];
        even(ux, uy, n, len, ROUGH, ax, ay);
        even(ux, uy, n, len, FINE, fx, fy);
        float[] bx = new float[FINE], by = new float[FINE];
        int[] keep = new int[KEEP];
        float[] cost = new float[KEEP];
        int kept = 0;
        for (int c = 0; c < 26; c++) {
            if (Math.hypot(kx[c] / kw - ux[0], ky[c] / kh - uy[0]) > 1.35) continue;
            for (int i = w.from(c), e = w.to(c); i < e; i++) {
                String k = w.key[i];
                if (k.length() < 2) continue;
                int z = k.charAt(k.length() - 1) - 'a';
                if (Math.hypot(kx[z] / kw - ux[n - 1], ky[z] / kh - uy[n - 1]) > 1.5) continue;
                int m = line(k);
                float l = length(wx, wy, m);
                if (m < 2 || Math.abs(l - len) > 1.6f + .3f * Math.max(l, len)) continue;
                even(wx, wy, m, l, ROUGH, bx, by);
                float s = 0;
                for (int j = 0; j < ROUGH; j++) s += (float) Math.hypot(ax[j] - bx[j], ay[j] - by[j]);
                s = s / ROUGH - w.often[i] * .0025f;
                if (kept == KEEP && s >= cost[KEEP - 1]) continue;
                int at = kept < KEEP ? kept++ : KEEP - 1;
                while (at > 0 && cost[at - 1] > s) { cost[at] = cost[at - 1]; keep[at] = keep[at - 1]; at--; }
                cost[at] = s; keep[at] = i;
            }
        }
        Words.Best best = new Words.Best(max);
        for (int q = 0; q < kept; q++) {
            int i = keep[q], m = line(w.key[i]);
            float l = length(wx, wy, m);
            even(wx, wy, m, l, FINE, bx, by);
            float off = warp(fx, fy, bx, by) + .35f * (float) Math.hypot(fx[0] - bx[0], fy[0] - by[0])
                    + .35f * (float) Math.hypot(fx[FINE - 1] - bx[FINE - 1], fy[FINE - 1] - by[FINE - 1]) + .05f * Math.abs(l - len);
            best.add(w.word[i], w.often[i] * PRIOR - off * 100);
        }
        return best.words("");
    }

    private static final float PRIOR = .16f;

    private final float[] now = new float[FINE + 1], last = new float[FINE + 1];

    /** The mean distance between two lines, where one may run a little ahead of the other. */
    private float warp(float[] ax, float[] ay, float[] bx, float[] by) {
        float[] p = last, q = now;
        java.util.Arrays.fill(p, 1e6f);
        p[0] = 0;
        for (int i = 1; i <= FINE; i++) {
            java.util.Arrays.fill(q, 1e6f);
            for (int j = Math.max(1, i - BAND), e = Math.min(FINE, i + BAND); j <= e; j++) {
                float dx = ax[i - 1] - bx[j - 1], dy = ay[i - 1] - by[j - 1];
                q[j] = (float) Math.sqrt(dx * dx + dy * dy) + Math.min(p[j - 1], Math.min(p[j], q[j - 1]) + .02f);
            }
            float[] t = p; p = q; q = t;
        }
        return p[FINE] / FINE;
    }
}
