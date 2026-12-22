package android.accessibilityservice;
/** Compile-time stand-in for the API 26 class, never packed into the APK. */
public abstract class AccessibilityService extends android.app.Service {
    public static final int GLOBAL_ACTION_BACK = 1;
    public abstract static class GestureResultCallback {
        public void onCompleted(GestureDescription g) { }
        public void onCancelled(GestureDescription g) { }
    }
    public abstract void onAccessibilityEvent(android.view.accessibility.AccessibilityEvent e);
    public abstract void onInterrupt();
    protected void onServiceConnected() { }
    public final boolean performGlobalAction(int a) { return false; }
    public final boolean dispatchGesture(GestureDescription g, GestureResultCallback c, android.os.Handler h) { return false; }
    public final android.os.IBinder onBind(android.content.Intent i) { return null; }
}
