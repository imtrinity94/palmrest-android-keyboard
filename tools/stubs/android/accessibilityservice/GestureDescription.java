package android.accessibilityservice;
/** Compile-time stand-in for the API 26 class, never packed into the APK. */
public final class GestureDescription {
    public static class StrokeDescription {
        public StrokeDescription(android.graphics.Path p, long start, long duration) { }
        public StrokeDescription(android.graphics.Path p, long start, long duration, boolean willContinue) { }
        public StrokeDescription continueStroke(android.graphics.Path p, long start, long duration, boolean willContinue) { return null; }
    }
    public static class Builder {
        public Builder addStroke(StrokeDescription s) { return this; }
        public GestureDescription build() { return null; }
    }
}
