package com.imtrinity94.palmrest;

import android.app.Activity;
import android.os.Bundle;
import android.view.Gravity;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.TextView;

/** Trial only: the keyboard as one half of a split screen. It never takes the focus, so the other app keeps its text box. */
public class SideActivity extends Activity {
    static boolean on;
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE);
    }
    @Override protected void onStart() {
        super.onStart(); on = true; PalmrestIme.side();
        FrameLayout f = new FrameLayout(this);
        f.setFitsSystemWindows(true);
        BoardView v = PalmrestIme.floatingBoard(this);
        if (v != null) f.addView(v, new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM));
        else { TextView t = new TextView(this); t.setText("No keyboard running"); f.addView(t); }
        setContentView(f);
    }
    @Override protected void onStop() { on = false; PalmrestIme.side(); super.onStop(); }
}
