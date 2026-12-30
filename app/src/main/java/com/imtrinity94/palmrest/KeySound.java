package com.imtrinity94.palmrest;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.SoundPool;

import java.io.IOException;

/** The soft sound of a key press. It follows the phone's system volume and is silent when the phone is on silent or vibrate. */
final class KeySound {
    private static final float LOUD = .35f;
    private static KeySound one;

    private final SoundPool pool;
    private final AudioManager audio;
    private final int key, low;

    private KeySound(Context c) {
        audio = (AudioManager) c.getSystemService(Context.AUDIO_SERVICE);
        pool = new SoundPool.Builder().setMaxStreams(4).setAudioAttributes(new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()).build();
        key = load(c, "key.wav");
        low = load(c, "key_low.wav");
    }

    private int load(Context c, String name) {
        try { return pool.load(c.getAssets().openFd(name), 1); } catch (IOException e) { return 0; }
    }

    /** Loads the sounds, so that the first key is not silent. */
    static void ready(Context c) { if (one == null) one = new KeySound(c.getApplicationContext()); }

    /** Space, Enter and backspace sound a little deeper. */
    static void play(Context c, int code) {
        ready(c);
        if (one.audio.getRingerMode() != AudioManager.RINGER_MODE_NORMAL) return;
        boolean deep = code == Key.SPACE || code == Key.ENTER || code == Key.BACKSPACE;
        one.pool.play(deep ? one.low : one.key, LOUD, LOUD, 1, 0, 1);
    }
}
