package com.stradaos.launcher;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

/** Despierta al oyente de la alarma: arranca el servicio con el audio y repone los avisos de los días siguientes. */
public class AdhanReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context c, Intent in) {
        String act = in == null ? "" : in.getAction();
        // 1.0.9: si el reloj o la zona horaria cambian, las alarmas guardadas quedan a la hora vieja.
        if (Intent.ACTION_TIME_CHANGED.equals(act) || Intent.ACTION_TIMEZONE_CHANGED.equals(act)
                || Intent.ACTION_DATE_CHANGED.equals(act)) {
            try { Adhan.schedule(c); } catch (Throwable e) { Guard.log("AdhanReceiver hora: " + e); }
            return;
        }
        int prayer = in.getIntExtra("prayer", -1);
        if (prayer < 0 || prayer > Prayer.ISHA) return;
        if (!Adhan.enabled(c)) return;
        // 1.0.11: una alarma guardada puede quedar a la hora vieja (reloj corregido, reinicio…).
        // Si no es la hora de esa oración no se arranca el servicio en primer plano: Android 8+ cierra
        // la app entera cuando un servicio así no llega a llamar a startForeground().
        long at = Adhan.at(c, 0, prayer);
        long off = at < 0 ? Long.MAX_VALUE : Math.abs(System.currentTimeMillis() - at);
        if (off > 10 * 60000L) {
            Guard.log("Adhan ignorado fuera de hora: " + (off / 60000L) + " min");
            try { Adhan.schedule(c); } catch (Throwable ignored) { }
            return;
        }
        try {
            Adhan.schedule(c);
        } catch (Throwable e) {
            Guard.log("AdhanReceiver: " + e);
        }
        Intent svc = new Intent(c, AdhanService.class).setAction(AdhanService.ACTION_PLAY)
                .putExtra("prayer", prayer).putExtra("day", in.getIntExtra("day", 0));
        try {
            if (Build.VERSION.SDK_INT >= 26) c.startForegroundService(svc);
            else c.startService(svc);
        } catch (Throwable e) {
            Guard.log("AdhanReceiver servicio: " + e);
        }
    }
}
