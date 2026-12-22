package com.imtrinity94.palmrest;

import android.graphics.Bitmap;

import java.io.File;

/** One copied thing: text, or a picture kept in the app's private cache. */
final class Clip {
    final String text;
    final File file;
    final String mime;
    final Bitmap thumb;
    final boolean screenshot;

    Clip(String text) { this.text = text; file = null; mime = null; thumb = null; screenshot = false; }

    Clip(File f, String mime, Bitmap thumb, boolean screenshot) {
        text = null; file = f; this.mime = mime; this.thumb = thumb; this.screenshot = screenshot;
    }

    boolean picture() { return file != null; }

    String label() { return picture() ? (screenshot ? "Screenshot" : "Picture") : text.trim().replaceAll("\\s+", " "); }
}
