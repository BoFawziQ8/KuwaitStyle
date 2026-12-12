package com.stradaos.launcher;

import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.os.Build;
import android.os.IBinder;
import android.os.PowerManager;

/** Reproduce el adhan con la pantalla apagada; se detiene solo al terminar el audio. */
public class AdhanService extends Service {

    static final String ACTION_PLAY = "com.stradaos.launcher.ADHAN_PLAY";
    private static final int NOTE_ID = 0xAD4A;

    private MediaPlayer player;
    private PowerManager.WakeLock lock;
    private AudioManager audio;
    private boolean focused;

    private final AudioManager.OnAudioFocusChangeListener focus =
            new AudioManager.OnAudioFocusChangeListener() {
                public void onAudioFocusChange(int change) {
                    if (change == AudioManager.AUDIOFOCUS_LOSS
                            || change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) {
                        stopPlayback();
                    }
                }
            };

    @Override
    public int onStartCommand(Intent in, int flags, int startId) {
        int prayer = in == null ? Prayer.DHUHR : in.getIntExtra("prayer", Prayer.DHUHR);
        if (prayer < Prayer.FAJR || prayer > Prayer.ISHA) prayer = Prayer.DHUHR;
        I18n.init(this, getSharedPreferences("launcher", 0));
        if (Build.VERSION.SDK_INT >= 26) {
            try {
                startForeground(NOTE_ID, FgNote.build(this, I18n.t("Adhan"),
                        I18n.t("It is prayer time")));
            } catch (Throwable e) {
                Guard.log("AdhanService fg: " + e);
            }
        }
        stopAudio();
        PowerManager pm = (PowerManager) getSystemService(Context.POWER_SERVICE);
        if (pm != null) {
            try {
                lock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "kuwaitstyle:adhan");
                lock.setReferenceCounted(false);
                lock.acquire(10 * 60000L);
            } catch (Throwable ignored) { }
        }
        audio = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
        if (audio != null) {
            try {
                focused = audio.requestAudioFocus(focus, AudioManager.STREAM_MUSIC,
                        AudioManager.AUDIOFOCUS_GAIN_TRANSIENT) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED;
            } catch (Throwable ignored) { }
        }
        try {
            player = Adhan.create(this, prayer);
            player.setOnCompletionListener(new MediaPlayer.OnCompletionListener() {
                public void onCompletion(MediaPlayer p) { stopPlayback(); }
            });
            player.setOnErrorListener(new MediaPlayer.OnErrorListener() {
                public boolean onError(MediaPlayer p, int what, int extra) {
                    stopPlayback();
                    return true;
                }
            });
            player.start();
        } catch (Throwable e) {
            Guard.log("AdhanService: " + e);
            stopPlayback();
        }
        return START_NOT_STICKY;
    }

    private void stopAudio() {
        MediaPlayer p = player;
        player = null;
        if (p != null) {
            try { p.stop(); } catch (Throwable ignored) { }
            try { p.release(); } catch (Throwable ignored) { }
        }
        if (lock != null) {
            try { if (lock.isHeld()) lock.release(); } catch (Throwable ignored) { }
            lock = null;
        }
        if (focused && audio != null) {
            try { audio.abandonAudioFocus(focus); } catch (Throwable ignored) { }
            focused = false;
        }
    }

    private void stopPlayback() {
        stopAudio();
        if (Build.VERSION.SDK_INT >= 26) {
            try { stopForeground(true); } catch (Throwable ignored) { }
        }
        stopSelf();
    }

    @Override
    public void onDestroy() {
        MediaPlayer p = player;
        player = null;
        if (p != null) {
            try { p.release(); } catch (Throwable ignored) { }
        }
        if (lock != null) {
            try { if (lock.isHeld()) lock.release(); } catch (Throwable ignored) { }
            lock = null;
        }
        if (audio != null) {
            try { audio.abandonAudioFocus(focus); } catch (Throwable ignored) { }
        }
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) { return null; }
}
