package com.imtrinity94.palmrest;

import android.content.Context;
import android.content.Intent;

/** What the keyboard and the stay-open pad have in common. */
class PadHost implements BoardView.Host {
    /** Sends pad movements to the pointer. */
    static final PadGesture.Out OUT = new PadGesture.Out() {
        private PointerService s() { return PointerService.instance; }
        public void move(float dx, float dy) { if (s() != null) s().move(dx, dy); }
        public void click() { if (s() != null) s().click(); }
        public void longPress() { if (s() != null) s().longPress(); }
        public void scrollPreview(float dx, float dy) { if (s() != null) s().scrollPreview(dx, dy); }
        public void scroll(float dx, float dy, long ms) { if (s() != null) s().scroll(dx, dy, ms); }
        public void dragStart() { if (s() != null) s().dragStart(); }
        public void dragEnd(boolean hold) { if (s() != null) s().dragEnd(hold); }
        public void dragCancel() { if (s() != null) s().dragCancel(); }
    };

    final Context ctx;

    PadHost(Context c) { ctx = c; }

    public void onText(String s) { }
    public void onKey(int code) { }
    public void onCursor(int arrow) { }
    public void onKeyboards() { }
    public void onEmoji(String s) { }
    public void onWord(int n) { }
    public void onHit(String e) { }
    public void onFact(int n) { }
    public void onGlide(Glide g) { }
    public java.util.List<String> recentEmoji() { return new Prefs(ctx).recentEmoji(); }
    public void onClip(Clip c) { }
    public void onClipHeld(Clip c) { }
    public boolean shifted() { return false; }
    public int shiftState() { return 0; }
    public boolean symbolsShifted() { return false; }
    public int ctrlState() { return 0; }
    public int altState() { return 0; }
    public int winState() { return 0; }
    public boolean pointerReady() { return PointerService.instance != null; }
    public boolean isOwnTouch(float x, float y) {
        return PointerService.instance != null && PointerService.instance.isOwnTouch(x, y);
    }
    public void openSetup() {
        if (PointerService.waiting != null) {
            ctx.startActivity(new Intent(ctx, ConsentActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            return;
        }
        ctx.startActivity(new Intent(ctx, SetupActivity.class).putExtra(SetupActivity.SETTINGS, pointerReady())
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP));
    }
    public void onPadMoved(int pos) { new Prefs(ctx).set(Prefs.POS, pos); }
    public void onRatio(boolean middle, float r) { new Prefs(ctx).set(middle ? Prefs.MID : Prefs.RATIO, r); }
    public void onDragPad(int phase, float x, float y) { }
    public void onSizePad(int phase, float x, float y) { }
    public void onBack() { }
    public void onClose() { }
    public void onKeys() { }
    public int boardHeight(int width) { return 0; }
}
