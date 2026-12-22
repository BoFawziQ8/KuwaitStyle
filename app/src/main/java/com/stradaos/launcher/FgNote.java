package com.stradaos.launcher;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.Context;

/** 2.49: notificación silenciosa para un servicio que Android 8+ obliga a poner en primer plano (solo API 26+). */
final class FgNote {
    private FgNote() { }
    private static final String CHANNEL = "pantalla";

    /**
     * Al arrancar: en Android 13+ con targetSdk 28, crear el canal es lo que hace aparecer una sola vez la pregunta
     * de «Notificaciones» al instalar (si no, Android la mostraba en medio de la conducción con el primer adhan).
     */
    static void ensureChannel(Context c) {
        if (android.os.Build.VERSION.SDK_INT < 26) return;
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null || nm.getNotificationChannel(CHANNEL) != null) return;
        NotificationChannel ch = new NotificationChannel(CHANNEL, I18n.t("Screen's audio"), NotificationManager.IMPORTANCE_MIN);
        ch.setShowBadge(false);
        nm.createNotificationChannel(ch);
    }

    static Notification build(Context c, String title, String text) {
        return build(c, title, text, null);
    }

    /** Con un botón (p. ej. «إيقاف الأذان»): el adhan se puede cortar desde la notificación. */
    static Notification build(Context c, String title, String text, android.app.PendingIntent action) {
        ensureChannel(c);
        Notification.Builder b = new Notification.Builder(c, CHANNEL).setSmallIcon(R.drawable.ic_launcher)
            .setContentTitle(title).setContentText(text).setOngoing(true);
        if (action != null) {
            try { b.addAction(R.drawable.ic_launcher, I18n.t("Stop the adhan"), action); } catch (Throwable ignored) { }
        }
        return b.build();
    }
}
