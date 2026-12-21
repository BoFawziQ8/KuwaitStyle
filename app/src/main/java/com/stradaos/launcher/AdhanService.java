package com.stradaos.launcher;

import android.app.PendingIntent;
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
    static final String ACTION_STOP = "com.stradaos.launcher.ADHAN_STOP";
    private static final int NOTE_ID = 0xAD4A;
    static volatile boolean playing;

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
        I18n.init(this, getSharedPreferences("launcher", 0));
        // 1.0.11: en Android 8+ el sistema exige startForeground() en los primeros segundos o cierra
        // toda la app (RemoteServiceException). El aviso va antes de cualquier salida temprana.
        if (Build.VERSION.SDK_INT >= 26) {
            try {
                android.content.Intent stop = new android.content.Intent(this, AdhanService.class).setAction(ACTION_STOP);
                int fl = PendingIntent.FLAG_UPDATE_CURRENT;
                if (Build.VERSION.SDK_INT >= 23) fl |= PendingIntent.FLAG_IMMUTABLE;
                PendingIntent pi = PendingIntent.getService(this, 0xAD4B, stop, fl);
                startForeground(NOTE_ID, FgNote.build(this, I18n.t("Adhan"),
                        I18n.t("It is prayer time"), pi));
            } catch (Throwable e) {
                Guard.log("AdhanService fg: " + e);
                try { startForeground(NOTE_ID, FgNote.build(this, I18n.t("Adhan"), I18n.t("It is prayer time"))); }
                catch (Throwable ignored) { }
            }
        }
        if (in != null && ACTION_STOP.equals(in.getAction())) {
            stopPlayback();
            return START_NOT_STICKY;
        }
        int prayer = in == null ? Prayer.DHUHR : in.getIntExtra("prayer", Prayer.DHUHR);
        if (prayer < Prayer.FAJR || prayer > Prayer.ISHA) prayer = Prayer.DHUHR;
        // 1.0.9: la alarma guardada cada mañana puede quedar con la hora vieja si el equipo corrige su reloj
        // (o si viene de una versión anterior con otro código). Si no es la hora de esa oración, no suena.
        long at = Adhan.at(this, 0, prayer);
        long off = Math.abs(System.currentTimeMillis() - at);
        if (at < 0 || off > 10 * 60000L) {
            Guard.log("Adhan ignorado fuera de hora: " + (off / 60000L) + " min");
            try { Adhan.schedule(this); } catch (Throwable ignored) { }
            stopPlayback();
            return START_NOT_STICKY;
        }
        // 1.0.30: con una llamada en curso el adhan no suena encima (los avisos de los días siguientes ya quedaron puestos)
        try {
            AudioManager am0 = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
            if (Main.callAudioOn || (am0 != null && (am0.getMode() == AudioManager.MODE_IN_CALL
                    || am0.getMode() == AudioManager.MODE_IN_COMMUNICATION))) {
                Guard.log("Adhan omitido durante una llamada");
                stopPlayback();
                return START_NOT_STICKY;
            }
        } catch (Throwable ignored) { }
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
            playing = true;
            sendBroadcast(new Intent(Adhan.ACTION_STATE).setPackage(getPackageName()).putExtra("playing", true)
                .putExtra("prayer", prayer));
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
        playing = false;
        stopAudio();
        try {
            sendBroadcast(new Intent(Adhan.ACTION_STATE).setPackage(getPackageName()).putExtra("playing", false));
        } catch (Throwable ignored) { }
        if (Build.VERSION.SDK_INT >= 26) {
            try { stopForeground(true); } catch (Throwable ignored) { }
        }
        stopSelf();
    }

    @Override
    public void onDestroy() {
        playing = false;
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
