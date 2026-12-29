package com.example.boxes;
import android.app.Activity; import android.os.Bundle; import android.text.*; import android.util.Log; import android.view.*; import android.view.inputmethod.EditorInfo; import android.widget.*;
/** One text box of the kind asked for. What is in it goes to the log. */
public class Box extends Activity {
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        String k = getIntent().getStringExtra("k"), hint = k; int t = 1;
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
        setContentView(l); e.requestFocus();
        final String cp = getIntent().getStringExtra("copy");
        if (cp != null) e.postDelayed(new Runnable() { public void run() { ((android.content.ClipboardManager) getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(android.content.ClipData.newPlainText("", cp)); } }, 5000);
    }
}
