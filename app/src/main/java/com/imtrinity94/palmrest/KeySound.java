package com.imtrinity94.palmrest;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.SoundPool;

import java.io.IOException;

/** The deep thud of a mechanical key on each key press. It follows the phone's system volume and is silent when the phone is on silent or vibrate. */
final class KeySound {
    private static final float LOUD = .5f;
    private static KeySound one;

    private final SoundPool pool;
    private final AudioManager audio;
    private final int[] key = new int[3];      // letters differ a little, as on a real keyboard
    private final int space, back, enter;
    private int turn;

    private KeySound(Context c) {
        audio = (AudioManager) c.getSystemService(Context.AUDIO_SERVICE);
        pool = new SoundPool.Builder().setMaxStreams(4).setAudioAttributes(new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()).build();
        for (int i = 0; i < key.length; i++) key[i] = load(c, "key" + (i + 1) + ".wav");
        space = load(c, "key_space.wav");
        back = load(c, "key_back.wav");
        enter = load(c, "key_enter.wav");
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
        int s = code == Key.SPACE ? one.space : code == Key.ENTER ? one.enter : code == Key.BACKSPACE ? one.back : one.key[one.turn++ % one.key.length];
        android.util.Log.i("SND", "sound " + s + " stream " + one.pool.play(s, LOUD, LOUD, 1, 0, 1));
    }
}
