package com.imtrinity94.palmrest;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Size;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.InlineSuggestion;
import android.view.inputmethod.InlineSuggestionsRequest;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.inline.InlineContentView;
import android.widget.inline.InlinePresentationSpec;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Executor;
import java.util.function.Consumer;

/**
 * The row above the keys with what the phone's own autofill offers, such as a one-time code. Android 11 and later.
 * Android draws what is in it. Palmrest cannot see it, and the text goes straight into the box.
 */
final class Inline {
    private static final int HIGH = 36, MAX = 5;
    private Inline() { }

    /** The look we ask for, in the format of the androidx.autofill library, which autofill services expect. */
    static InlineSuggestionsRequest request(Context c, BoardView.Colors col) {
        float d = c.getResources().getDisplayMetrics().density;
        int w = c.getResources().getDisplayMetrics().widthPixels;
        String v1 = "androidx.autofill.inline.ui.version:v1";
        Bundle chip = new Bundle();
        chip.putBoolean("view_style", true);
        chip.putInt("background_color", 0);
        chip.putIntArray("padding", new int[]{(int) (10 * d), 0, (int) (10 * d), 0});
        Bundle look = new Bundle();
        look.putBoolean("style_v1", true);
        look.putBundle("chip_style", chip);
        look.putBundle("title_style", text(col.text, 14));
        look.putBundle("subtitle_style", text(col.dim, 12));
        Bundle all = new Bundle();
        all.putStringArrayList("androidx.autofill.inline.ui.version:key", new ArrayList<String>(Collections.singletonList(v1)));
        all.putBundle(v1, look);
        int h = (int) (HIGH * d);
        InlinePresentationSpec spec = new InlinePresentationSpec.Builder(new Size((int) (40 * d), h), new Size(Math.min(w * 3 / 4, (int) (320 * d)), h)).setStyle(all).build();
        return new InlineSuggestionsRequest.Builder(Collections.singletonList(spec)).setMaxSuggestionCount(MAX).build();
    }

    private static Bundle text(int color, float size) {
        Bundle b = new Bundle();
        b.putBoolean("text_view_style", true);
        b.putInt("text_color", color);
        b.putFloat("text_size", size);
        return b;
    }

    static View row(Context c, List<InlineSuggestion> offers, BoardView.Colors col) {
        final float d = c.getResources().getDisplayMetrics().density;
        HorizontalScrollView all = new HorizontalScrollView(c);
        all.setHorizontalScrollBarEnabled(false);
        all.setBackgroundColor(col.bg);
        all.setFillViewport(true);
        LinearLayout row = new LinearLayout(c);
        row.setGravity(Gravity.CENTER);
        row.setPadding((int) (4 * d), (int) (6 * d), (int) (4 * d), 0);
        all.addView(row);
        final Handler main = new Handler(Looper.getMainLooper());
        Executor ex = new Executor() { public void execute(Runnable r) { main.post(r); } };
        for (int i = 0; i < offers.size() && i < MAX; i++) {
            final FrameLayout place = new FrameLayout(c);      // keeps the order, whichever is drawn first
            GradientDrawable g = new GradientDrawable();
            g.setColor(col.key); g.setCornerRadius(HIGH / 2f * d);
            place.setBackground(g);
            place.setVisibility(View.GONE);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, (int) (HIGH * d));
            lp.rightMargin = (int) (6 * d);
            row.addView(place, lp);
            offers.get(i).inflate(c, new Size(-2, (int) (HIGH * d)), ex, new Consumer<InlineContentView>() { public void accept(InlineContentView v) {
                if (v == null) return;
                place.addView(v);
                place.setVisibility(View.VISIBLE);
            } });
        }
        return all;
    }
}
