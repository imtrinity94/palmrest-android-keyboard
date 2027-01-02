package com.example.boxes;
import android.app.Activity; import android.os.Bundle; import android.text.*; import android.util.Log; import android.view.*; import android.view.inputmethod.EditorInfo; import android.widget.*;
/** One text box of the kind asked for. What is in it goes to the log. */
public class Box extends Activity {
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        String k0 = getIntent().getStringExtra("k"), k = k0 == null ? "SECOND-COPY" : k0, hint = k; int t = 1;
        EditText e = new EditText(this);
        if (k.startsWith("email")) t = 0x21;
        else if (k.equals("name")) { t = 0x2061; hint = "Full name"; }
        else if (k.equals("phone")) { t = 3; hint = "Phone number"; }
        else if (k.equals("password")) t = 0x81;
        else if (k.equals("code")) { t = 2; hint = "Verification code"; e.setAutofillHints("smsOTPCode"); }
        else if (k.equals("message")) hint = "Message";
        e.setInputType(t); e.setHint(hint); if (k.equals("email-private")) e.setImeOptions(EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING);
        e.setImportantForAutofill(k.equals("code") ? View.IMPORTANT_FOR_AUTOFILL_YES : View.IMPORTANT_FOR_AUTOFILL_NO);
        final String n = k;
        e.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int c, int d) { } public void onTextChanged(CharSequence s, int a, int c, int d) { }
            public void afterTextChanged(Editable s) { Log.i("BOX", n + "=[" + s + "]"); } });
        TextView h = new TextView(this); h.setText("Box: " + k); h.setTextSize(20);
        LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL); l.setFitsSystemWindows(true); l.setPadding(40, 40, 40, 0);
        l.addView(h); l.addView(e);
        TextView f = new TextView(this); f.setText("Bottom of the page"); f.setGravity(Gravity.BOTTOM); l.addView(f, new LinearLayout.LayoutParams(-1, 0, 1));
        if (k.equals("raw")) {          // like a remote desktop: no text box, only a picture that takes keys
            final StringBuilder got = new StringBuilder(); final TextView out = f;
            View v = new View(this) {
                @Override public boolean onCheckIsTextEditor() { return true; }
                @Override public android.view.inputmethod.InputConnection onCreateInputConnection(EditorInfo i) { i.inputType = 0; return new android.view.inputmethod.BaseInputConnection(this, false); }
                @Override public boolean onKeyDown(int c, KeyEvent ev) { got.append((char) ev.getUnicodeChar()); out.setText("Got: " + got); Log.i("BOX", "raw=[" + got + "]"); return true; }
                @Override public boolean onTouchEvent(MotionEvent ev) { if (ev.getAction() == 0) Log.i("BOX", "raw touched " + (int) ev.getRawX() + " " + (int) ev.getRawY()); return true; }
            };
            v.setFocusable(true); v.setFocusableInTouchMode(true); v.setBackgroundColor(0xff24507a);
            l.removeView(e); l.addView(v, 1, new LinearLayout.LayoutParams(-1, 0, 4)); setContentView(l); v.requestFocus(); return;
        }
        setContentView(l); e.requestFocus();
        final String cp = getIntent().getStringExtra("copy");
        if (cp != null) e.postDelayed(new Runnable() { public void run() { ((android.content.ClipboardManager) getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(android.content.ClipData.newPlainText("", cp)); } }, 5000);
    }
}
