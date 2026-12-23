package com.imtrinity94.palmrest;

import android.content.ClipData;
import android.content.ClipDescription;
import android.content.ClipboardManager;
import android.content.ContentUris;
import android.content.Context;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.provider.MediaStore;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

/** Remembers the last few copied things. Text stays in memory only and is gone when the keyboard restarts. */
final class ClipStore implements ClipboardManager.OnPrimaryClipChangedListener {
    private static final int KEEP = 12;
    private static final long FRESH_MS = 3 * 60 * 1000;

    final List<Clip> items = new ArrayList<Clip>();
    private Clip fresh;
    private long freshAt, pictureAt = -60000;
    private long lastShot = -1;

    private final Context ctx;
    private final Prefs prefs;
    private final ClipboardManager cm;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final Runnable changed;

    ClipStore(Context c, Prefs p, Runnable changed) {
        ctx = c; prefs = p; this.changed = changed;
        cm = (ClipboardManager) c.getSystemService(Context.CLIPBOARD_SERVICE);
        cm.addPrimaryClipChangedListener(this);
        File[] old = ImageProvider.dir(c).listFiles();
        if (old != null) for (File f : old) if (System.currentTimeMillis() - f.lastModified() > 86400000L) f.delete();
    }

    void close() { cm.removePrimaryClipChangedListener(this); }

    /** The thing to offer right above the keys, if it was copied in the last few minutes. */
    Clip fresh() { return fresh != null && SystemClock.uptimeMillis() - freshAt < FRESH_MS ? fresh : null; }

    void dropFresh() { fresh = null; }

    void remove(Clip c) { items.remove(c); if (fresh == c) fresh = null; if (c.file != null) c.file.delete(); }

    void clear() { for (Clip c : new ArrayList<Clip>(items)) remove(c); fresh = null; }

    private void add(Clip c) {
        if (!c.picture()) for (Clip o : new ArrayList<Clip>(items)) if (c.text.equals(o.text)) items.remove(o);
        items.add(0, c);
        while (items.size() > KEEP) remove(items.get(items.size() - 1));
        fresh = c;
        freshAt = SystemClock.uptimeMillis();
        if (c.picture()) pictureAt = freshAt;
        changed.run();
    }

    @Override public void onPrimaryClipChanged() {
        if (!prefs.clips()) return;
        try {
            ClipData d = cm.getPrimaryClip();
            if (d == null || d.getItemCount() == 0) return;
            ClipDescription about = d.getDescription();
            if (secret(about)) return;                      // password managers mark these
            ClipData.Item it = d.getItemAt(0);
            CharSequence t = it.getText();
            if (t != null && t.toString().trim().length() > 0) { add(new Clip(t.toString())); return; }
            Uri u = it.getUri();
            if (u == null || ImageProvider.AUTHORITY.equals(u.getAuthority())) return;
            String m = about.hasMimeType("image/*") ? firstImage(about) : ctx.getContentResolver().getType(u);
            if (m != null && m.startsWith("image/")) fetch(u, m, false);
        } catch (RuntimeException ignored) { }
    }

    private static String firstImage(ClipDescription a) {
        for (int i = 0; i < a.getMimeTypeCount(); i++) if (a.getMimeType(i).startsWith("image/")) return a.getMimeType(i);
        return null;
    }

    private static boolean secret(ClipDescription a) {
        try {
            android.os.PersistableBundle b = (android.os.PersistableBundle) ClipDescription.class.getMethod("getExtras").invoke(a);
            return b != null && b.getBoolean("android.content.extra.IS_SENSITIVE", false);
        } catch (Exception e) { return false; }
    }

    static String[] photoPermissions() {
        return Build.VERSION.SDK_INT >= 33 ? new String[]{"android.permission.READ_MEDIA_IMAGES"}
                : new String[]{"android.permission.READ_EXTERNAL_STORAGE"};
    }

    /** The version on Google Play cannot ask for photos at all. */
    static boolean canAskForPhotos(Context c) {
        try {
            String[] all = c.getPackageManager().getPackageInfo(c.getPackageName(), PackageManager.GET_PERMISSIONS).requestedPermissions;
            return all != null && java.util.Arrays.asList(all).contains(photoPermissions()[0]);
        } catch (PackageManager.NameNotFoundException e) { return false; }
    }

    static boolean mayReadPhotos(Context c) {
        return c.checkSelfPermission(photoPermissions()[0]) == PackageManager.PERMISSION_GRANTED;
    }

    /** Looks for a screenshot from the last few minutes. Only if the user switched this on. */
    void lookForScreenshot() {
        if (!prefs.shots() || !mayReadPhotos(ctx)) return;
        new Thread(new Runnable() { public void run() {
            Cursor c = null;
            try {
                long since = (System.currentTimeMillis() - FRESH_MS) / 1000;
                c = ctx.getContentResolver().query(MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                        new String[]{MediaStore.Images.Media._ID, MediaStore.Images.Media.MIME_TYPE},
                        "date_added > ? AND _data LIKE ?", new String[]{String.valueOf(since), "%creenshot%"}, "date_added DESC");
                if (c == null || !c.moveToFirst()) return;
                final long id = c.getLong(0);
                final String mime = c.getString(1);
                main.post(new Runnable() { public void run() {
                    if (id == lastShot) return;
                    lastShot = id;
                    if (SystemClock.uptimeMillis() - pictureAt < 20000) return; // the phone already copied it itself
                    fetch(ContentUris.withAppendedId(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, id), mime, true);
                } });
            } catch (RuntimeException ignored) {
            } finally { if (c != null) c.close(); }
        } }).start();
    }

    /** Copies the picture into our own cache, because permission to the original can end at any time. */
    private void fetch(final Uri u, final String mime, final boolean shot) {
        final String m = mime == null ? "image/jpeg" : mime;
        new Thread(new Runnable() { public void run() {
            String ext = m.endsWith("png") ? ".png" : m.endsWith("gif") ? ".gif" : m.endsWith("webp") ? ".webp" : ".jpg";
            final File f = new File(ImageProvider.dir(ctx), "c" + System.nanoTime() + ext);
            try {
                InputStream in = ctx.getContentResolver().openInputStream(u);
                if (in == null) return;
                FileOutputStream out = new FileOutputStream(f);
                try {
                    byte[] b = new byte[65536];
                    long sum = 0;
                    for (int n; (n = in.read(b)) > 0; ) {
                        sum += n;
                        if (sum > 40L << 20) throw new java.io.IOException("too big");
                        out.write(b, 0, n);
                    }
                } finally { in.close(); out.close(); }
                BitmapFactory.Options o = new BitmapFactory.Options();
                o.inJustDecodeBounds = true;
                BitmapFactory.decodeFile(f.getPath(), o);
                if (o.outWidth <= 0) { f.delete(); return; }
                int s = 1;
                while (Math.min(o.outWidth, o.outHeight) / s > 400) s *= 2;
                o = new BitmapFactory.Options();
                o.inSampleSize = s;
                final Bitmap t = BitmapFactory.decodeFile(f.getPath(), o);
                main.post(new Runnable() { public void run() { add(new Clip(f, m, t, shot)); } });
            } catch (Exception e) { f.delete(); }
        } }).start();
    }
}
