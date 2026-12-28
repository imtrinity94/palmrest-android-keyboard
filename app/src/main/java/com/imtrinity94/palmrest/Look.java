package com.imtrinity94.palmrest;

import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.view.MotionEvent;
import android.view.View;

/** Shows which button a mouse is over, or a connected keyboard has reached with Tab or the arrows. */
final class Look {
    private Look() { }

    static void states(View v, int ink, float corner, float d) {
        int soft = ink & 0xFFFFFF;
        StateListDrawable s = new StateListDrawable();
        s.addState(new int[]{android.R.attr.state_pressed}, shape(soft | 0x33000000, corner));
        GradientDrawable ring = shape(soft | 0x1A000000, corner);
        ring.setStroke(Math.round(2.5f * d), 0xFF3D7BFF);
        s.addState(new int[]{android.R.attr.state_focused}, ring);
        s.addState(new int[]{android.R.attr.state_hovered}, shape(soft | 0x1F000000, corner));
        s.addState(new int[0], new ColorDrawable(0));
        v.setForeground(s);
    }

    /** Rows of a list are not buttons themselves, so Android does not mark them under a mouse. */
    static void hover(View v) {
        v.setOnHoverListener(new View.OnHoverListener() { public boolean onHover(View w, MotionEvent e) {
            if (e.getActionMasked() == MotionEvent.ACTION_HOVER_ENTER) w.setHovered(true);
            if (e.getActionMasked() == MotionEvent.ACTION_HOVER_EXIT) w.setHovered(false);
            return false;
        } });
    }

    private static GradientDrawable shape(int color, float corner) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color); g.setCornerRadius(corner);
        return g;
    }
}
