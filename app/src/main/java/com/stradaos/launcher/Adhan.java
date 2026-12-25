package com.stradaos.launcher;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.AssetFileDescriptor;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Build;

import java.util.Date;

/**
 * Aviso sonoro de la oración. Suena a la hora del adhan (no del iqama) y funciona con la pantalla apagada:
 * AlarmManager lanza AdhanReceiver y este un servicio en primer plano que reproduce el audio elegido.
 *
 * Sonidos incluidos: adhan completo (voz de Salah Al-Ruwaili Al-Anzi — صلاح الرويلي العنزي بوعيسى), adhan breve (CC0, Wikimedia
 * Commons), el adhan del Fajr (voz de Muhammad Sultan Al Zaabi) y la frase «حان وقت الصلاة» del usuario.
 * En el Fajr se puede elegir un archivo propio en lugar del incluido.
 */
public class Adhan {

    static final String PREF = "adhan_sound";          // off / full / short / phrase
    static final String PREF_FAJR_URI = "adhan_fajr_uri";
    static final String ACTION_ALARM = "com.stradaos.launcher.ADHAN";
    static final String ACTION_STATE = "com.stradaos.launcher.ADHAN_STATE";

    static final String FULL = "adhan_full.mp3";
    static final String SHORT = "adhan_short.mp3";
    static final String FAJR = "adhan_fajr.mp3";
    static final String VOICE = "adhan_voice.mp3";

    private static final int DAYS = 7;
    private static MediaPlayer preview;

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("launcher", 0);
    }

    static String mode(Context c) {
        String m = prefs(c).getString(PREF, "full");
        return "full".equals(m) || "short".equals(m) || "phrase".equals(m) ? m : "off";
    }

    static boolean enabled(Context c) { return !"off".equals(mode(c)); }

    /** Un momento al azar dentro de un minuto, para no sonar justo en el segundo 0 junto al reloj. */
    static void schedule(Context c) {
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        cancel(c);
        if (!enabled(c)) return;
        int tz = PrayerData.offset(c);
        long now = System.currentTimeMillis();
        long localNow = now + tz * 60000L;
        long dayStartLocal = localNow - (localNow % 86400000L);
        for (int d = 0; d < DAYS; d++) {
            long dayStart = dayStartLocal + d * 86400000L - tz * 60000L;
            double[] t = PrayerData.times(c, new Date(dayStart + 12 * 3600000L));
            if (t == null) continue;
            for (int p = 0; p < t.length; p++) {
                if (p == Prayer.SHURUQ || Double.isNaN(t[p])) continue;
                long at = dayStart + Math.round(t[p] * 60000.0);
                if (at <= now) continue;
                PendingIntent pi = pending(c, d, p, true);
                try {
                    if (Build.VERSION.SDK_INT >= 23) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi);
                    else if (Build.VERSION.SDK_INT >= 19) am.setExact(AlarmManager.RTC_WAKEUP, at, pi);
                    else am.set(AlarmManager.RTC_WAKEUP, at, pi);
                } catch (Throwable e) {
                    Guard.log("Adhan: " + e);
                }
            }
        }
    }

    static void cancel(Context c) {
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        for (int d = 0; d < DAYS; d++) {
            for (int p = 0; p < 6; p++) {
                PendingIntent pi = pending(c, d, p, false);
                if (pi != null) {
                    try { am.cancel(pi); } catch (Throwable ignored) { }
                    try { pi.cancel(); } catch (Throwable ignored) { }
                }
            }
        }
    }

    private static PendingIntent pending(Context c, int day, int prayer, boolean create) {
        Intent i = new Intent(c, AdhanReceiver.class).setAction(ACTION_ALARM)
                .putExtra("prayer", prayer).putExtra("day", day);
        int flags = create ? PendingIntent.FLAG_UPDATE_CURRENT : PendingIntent.FLAG_NO_CREATE;
        if (Build.VERSION.SDK_INT >= 23) flags |= PendingIntent.FLAG_IMMUTABLE;
        try { return PendingIntent.getBroadcast(c, 4200 + day * 10 + prayer, i, flags); }
        catch (Throwable e) { return null; }
    }

    /** Sonido incluido para esa oración: el del Fajr cuando se eligió el adhan completo. */
    static String assetFor(Context c, int prayer) {
        String m = mode(c);
        if ("phrase".equals(m)) return VOICE;
        if ("short".equals(m)) return SHORT;
        return prayer == Prayer.FAJR ? FAJR : FULL;
    }

    /** Reproductor listo para sonar (el servicio lo usa; la prueba de Ajustes también). */
    static MediaPlayer create(Context c, int prayer) throws Exception {
        String asset = assetFor(c, prayer);
        String uri = "";
        if (prayer == Prayer.FAJR) uri = prefs(c).getString(PREF_FAJR_URI, "");
        MediaPlayer mp = new MediaPlayer();
        if (uri.length() > 0) {
            try {
                mp.setDataSource(c, Uri.parse(uri));
                mp.setAudioStreamType(AudioManager.STREAM_MUSIC);
                mp.prepare();
                return mp;
            } catch (Throwable e) {
                // el archivo elegido ya no está disponible: suena el adhan incluido
                try { mp.release(); } catch (Throwable ignored) { }
                mp = new MediaPlayer();
            }
        }
        AssetFileDescriptor afd;
        try { afd = c.getAssets().openFd(asset); }
        catch (Throwable e) { afd = c.getAssets().openFd(FULL); }
        mp.setDataSource(afd.getFileDescriptor(), afd.getStartOffset(), afd.getLength());
        afd.close();
        mp.setAudioStreamType(AudioManager.STREAM_MUSIC);
        mp.prepare();
        return mp;
    }

    /** Prueba desde Ajustes; la segunda pulsación lo detiene. */
    static void preview(Context c) {
        if (preview != null) { stopPreview(); return; }
        try {
            final MediaPlayer mp = create(c, Prayer.DHUHR);
            preview = mp;
            mp.setOnCompletionListener(new MediaPlayer.OnCompletionListener() {
                public void onCompletion(MediaPlayer p) {
                    try { p.release(); } catch (Throwable ignored) { }
                    if (preview == p) preview = null;
                }
            });
            mp.start();
        } catch (Throwable e) {
            Guard.log("Adhan prueba: " + e);
        }
    }

    static void stopPreview() {
        MediaPlayer mp = preview;
        preview = null;
        if (mp != null) try { mp.stop(); mp.release(); } catch (Throwable ignored) { }
    }

    /** Hora (ms) del adhan para ese día de la programación (0 = hoy) y oración; -1 si no hay datos. */
    static long at(Context c, int day, int prayer) {
        if (day < 0 || day >= DAYS) return -1;
        int tz = PrayerData.offset(c);
        long localNow = System.currentTimeMillis() + tz * 60000L;
        long dayStartLocal = localNow - (localNow % 86400000L);
        long dayStart = dayStartLocal + day * 86400000L - tz * 60000L;
        double[] t = PrayerData.times(c, new Date(dayStart + 12 * 3600000L));
        if (t == null || prayer < 0 || prayer >= t.length || Double.isNaN(t[prayer])) return -1;
        return dayStart + Math.round(t[prayer] * 60000.0);
    }

    /** Hora local del adhan para ese índice, hoy o mañana, en milisegundos; -1 si no hay datos. */
    static long nextAt(Context c, int prayer) {
        int tz = PrayerData.offset(c);
        long now = System.currentTimeMillis();
        long localNow = now + tz * 60000L;
        long dayStartLocal = localNow - (localNow % 86400000L);
        for (int d = 0; d < 2; d++) {
            long dayStart = dayStartLocal + d * 86400000L - tz * 60000L;
            double[] t = PrayerData.times(c, new Date(dayStart + 12 * 3600000L));
            if (t == null || prayer < 0 || prayer >= t.length || Double.isNaN(t[prayer])) continue;
            long at = dayStart + Math.round(t[prayer] * 60000.0);
            if (at > now) return at;
        }
        return -1;
    }
}
